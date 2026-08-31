package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.StudyApplication
import com.example.data.repository.StudyRepository
import com.example.service.AppBlockDetector
import com.example.service.StudyLockService
import com.example.ui.model.StudyUiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class StudyViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: StudyRepository = (application as StudyApplication).repository

    private val _uiState = MutableStateFlow(StudyUiState())
    val uiState: StateFlow<StudyUiState> = _uiState.asStateFlow()

    private var countdownJob: Job? = null

    init {
        observeData()
        loadInstalledApps()
        checkPermissions()
    }

    private fun observeData() {
        // Observe language
        viewModelScope.launch {
            repository.language.collectLatest { lang ->
                _uiState.update { it.copy(language = lang) }
            }
        }

        // Observe streak
        viewModelScope.launch {
            repository.streakDays.collectLatest { streak ->
                _uiState.update { it.copy(streakDays = streak) }
            }
        }

        // Observe completed count
        viewModelScope.launch {
            repository.completedSessionsCount.collectLatest { count ->
                _uiState.update { it.copy(completedSessionsCount = count) }
            }
        }

        // Observe today's focus minutes
        viewModelScope.launch {
            repository.getTodayFocusMinutes().collectLatest { minutes ->
                _uiState.update { it.copy(todayFocusMinutes = minutes ?: 0) }
            }
        }

        // Observe total focus minutes
        viewModelScope.launch {
            repository.totalFocusMinutes.collectLatest { minutes ->
                _uiState.update { it.copy(totalFocusMinutes = minutes ?: 0) }
            }
        }

        // Observe completed sessions list
        viewModelScope.launch {
            repository.completedSessions.collectLatest { sessions ->
                _uiState.update { it.copy(recentSessions = sessions) }
            }
        }

        // Observe blocked packages
        viewModelScope.launch {
            repository.blockedPackages.collectLatest { packages ->
                _uiState.update {
                    it.copy(
                        selectedPackages = packages,
                        blockedAppsCount = packages.size
                    )
                }
            }
        }

        // Observe strict lock active status and session times
        viewModelScope.launch {
            repository.isStrictActive.collectLatest { isActive ->
                _uiState.update { it.copy(isStrictLockActive = isActive) }
                if (isActive) {
                    startCountdownTicker()
                } else {
                    countdownJob?.cancel()
                }
            }
        }

        viewModelScope.launch {
            repository.sessionEndTime.collectLatest { endTime ->
                _uiState.update { it.copy(sessionEndTime = endTime) }
            }
        }

        viewModelScope.launch {
            repository.sessionStartTime.collectLatest { startTime ->
                _uiState.update { it.copy(sessionStartTime = startTime) }
            }
        }

        viewModelScope.launch {
            repository.targetDurationMinutes.collectLatest { durationMin ->
                _uiState.update { it.copy(totalDurationMillis = durationMin * 60 * 1000L) }
            }
        }

        val prefs = getApplication<StudyApplication>().preferences
        viewModelScope.launch {
            prefs.studyIntervalMinutesFlow.collectLatest { studyMin ->
                _uiState.update { it.copy(studyIntervalMinutes = studyMin) }
            }
        }

        viewModelScope.launch {
            prefs.breakIntervalMinutesFlow.collectLatest { breakMin ->
                _uiState.update { it.copy(breakIntervalMinutes = breakMin) }
            }
        }
    }

    fun loadInstalledApps() {
        viewModelScope.launch {
            val apps = repository.getInstalledAndSuggestedApps()
            val blockedPkgs = apps.filter { it.isBlocked }.map { it.packageName }.toSet()
            _uiState.update {
                it.copy(
                    installedApps = apps,
                    selectedPackages = if (it.selectedPackages.isEmpty()) blockedPkgs else it.selectedPackages,
                    blockedAppsCount = if (it.selectedPackages.isEmpty()) blockedPkgs.size else it.selectedPackages.size
                )
            }
        }
    }

    fun checkPermissions() {
        val context = getApplication<Application>().applicationContext
        _uiState.update {
            it.copy(
                hasUsagePermission = AppBlockDetector.hasUsageStatsPermission(context),
                hasOverlayPermission = AppBlockDetector.hasOverlayPermission(context),
                hasAccessibilityPermission = AppBlockDetector.isAccessibilityServiceEnabled(context)
            )
        }
    }

    private fun startCountdownTicker() {
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            val prefs = (getApplication() as StudyApplication).preferences
            while (isActive) {
                val now = System.currentTimeMillis()
                val endTime = _uiState.value.sessionEndTime
                val remaining = (endTime - now).coerceAtLeast(0L)
                val cycleState = prefs.getCurrentCycleState(now)

                _uiState.update {
                    it.copy(
                        remainingMillis = remaining,
                        currentPhase = cycleState.phase,
                        currentPhaseRemainingMillis = cycleState.phaseRemainingMillis,
                        currentPhaseTotalMillis = cycleState.phaseTotalMillis,
                        currentCycleNumber = cycleState.currentCycle,
                        totalCyclesCount = cycleState.totalCycles
                    )
                }

                if (remaining <= 0 && _uiState.value.isStrictLockActive) {
                    val durationMin = (_uiState.value.totalDurationMillis / (60 * 1000L)).toInt()
                    repository.completeActiveSession(0)
                    _uiState.update {
                        it.copy(
                            isStrictLockActive = false,
                            remainingMillis = 0L,
                            currentPhase = com.example.ui.model.SessionPhase.IDLE,
                            showCompletionCelebration = true,
                            completedSessionMinutes = durationMin
                        )
                    }
                    StudyLockService.stopService(getApplication())
                    break
                }
                delay(500)
            }
        }
    }

    fun startStrictSession(
        durationMinutes: Int,
        studyIntervalMin: Int = _uiState.value.studyIntervalMinutes,
        breakIntervalMin: Int = _uiState.value.breakIntervalMinutes
    ) {
        viewModelScope.launch {
            val packagesToBlock = if (_uiState.value.selectedPackages.isEmpty()) {
                _uiState.value.installedApps.map { it.packageName }.toSet()
            } else {
                _uiState.value.selectedPackages
            }

            repository.startStrictStudySession(
                durationMinutes = durationMinutes,
                studyIntervalMin = studyIntervalMin,
                breakIntervalMin = breakIntervalMin,
                selectedApps = packagesToBlock
            )
            StudyLockService.startService(getApplication())
            checkPermissions()
        }
    }

    fun setCycleIntervals(studyMin: Int, breakMin: Int) {
        viewModelScope.launch {
            (getApplication() as StudyApplication).preferences.setCycleIntervals(studyMin, breakMin)
        }
    }

    fun toggleAppBlocked(packageName: String) {
        // Prevent changing blocked apps when strict session is active
        if (_uiState.value.isStrictLockActive) return

        val current = _uiState.value.selectedPackages.toMutableSet()
        if (current.contains(packageName)) {
            current.remove(packageName)
        } else {
            current.add(packageName)
        }
        viewModelScope.launch {
            repository.updateBlockedApps(current)
            _uiState.update {
                it.copy(
                    selectedPackages = current,
                    blockedAppsCount = current.size
                )
            }
        }
    }

    fun selectAllApps(select: Boolean) {
        if (_uiState.value.isStrictLockActive) return

        val newSet = if (select) {
            _uiState.value.installedApps.map { it.packageName }.toSet()
        } else {
            emptySet()
        }
        viewModelScope.launch {
            repository.updateBlockedApps(newSet)
            _uiState.update {
                it.copy(
                    selectedPackages = newSet,
                    blockedAppsCount = newSet.size
                )
            }
        }
    }

    fun toggleLanguage() {
        val current = _uiState.value.language
        val next = if (current == "hi") "en" else "hi"
        viewModelScope.launch {
            repository.setLanguage(next)
        }
    }

    fun dismissCompletionCelebration() {
        _uiState.update { it.copy(showCompletionCelebration = false) }
    }
}

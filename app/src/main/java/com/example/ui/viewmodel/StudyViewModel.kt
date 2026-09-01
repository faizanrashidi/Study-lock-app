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

        // Observe active session state atomically from DataStore
        viewModelScope.launch {
            repository.activeSessionState.collectLatest { sessionState ->
                _uiState.update { current ->
                    current.copy(
                        isStrictLockActive = sessionState.isActive,
                        sessionStartTime = sessionState.startTime,
                        sessionEndTime = sessionState.endTime,
                        totalDurationMillis = sessionState.targetDurationMinutes * 60 * 1000L,
                        studyIntervalMinutes = sessionState.studyIntervalMinutes,
                        breakIntervalMinutes = sessionState.breakIntervalMinutes,
                        selectedPackages = if (sessionState.blockedPackages.isNotEmpty()) sessionState.blockedPackages else current.selectedPackages,
                        blockedAppsCount = if (sessionState.blockedPackages.isNotEmpty()) sessionState.blockedPackages.size else current.blockedAppsCount
                    )
                }

                if (sessionState.isActive && sessionState.endTime > System.currentTimeMillis()) {
                    startCountdownTicker(sessionState.endTime, sessionState.startTime)
                } else if (!sessionState.isActive) {
                    countdownJob?.cancel()
                    _uiState.update { current ->
                        current.copy(
                            isStrictLockActive = false,
                            remainingMillis = 0L,
                            currentPhase = com.example.ui.model.SessionPhase.IDLE,
                            currentPhaseRemainingMillis = 0L
                        )
                    }
                }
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

    private fun startCountdownTicker(targetEndTime: Long = 0L, targetStartTime: Long = 0L) {
        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            val prefs = (getApplication() as StudyApplication).preferences
            while (isActive) {
                val now = System.currentTimeMillis()
                val activeEndTime = if (_uiState.value.sessionEndTime > 0L) _uiState.value.sessionEndTime else targetEndTime

                if (activeEndTime <= 0L) {
                    delay(300)
                    continue
                }

                val remaining = (activeEndTime - now).coerceAtLeast(0L)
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

                // Complete session only when the target time has actually elapsed
                if (activeEndTime > 0L && now >= activeEndTime && _uiState.value.isStrictLockActive) {
                    val durationMin = (_uiState.value.totalDurationMillis / (60 * 1000L)).toInt().coerceAtLeast(1)
                    repository.completeActiveSession()
                    _uiState.update {
                        it.copy(
                            isStrictLockActive = false,
                            remainingMillis = 0L,
                            currentPhase = com.example.ui.model.SessionPhase.IDLE,
                            currentPhaseRemainingMillis = 0L,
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

            val startTime = System.currentTimeMillis()
            val endTime = startTime + (durationMinutes * 60 * 1000L)
            val durationMillis = durationMinutes * 60 * 1000L
            val studyMillis = studyIntervalMin * 60 * 1000L
            val cyclePeriod = (studyIntervalMin + breakIntervalMin)
            val totalCycles = ((durationMinutes + cyclePeriod - 1) / cyclePeriod).coerceAtLeast(1)

            // Eagerly update UI state immediately so the timer displays instantly
            _uiState.update {
                it.copy(
                    isStrictLockActive = true,
                    sessionStartTime = startTime,
                    sessionEndTime = endTime,
                    totalDurationMillis = durationMillis,
                    remainingMillis = durationMillis,
                    studyIntervalMinutes = studyIntervalMin,
                    breakIntervalMinutes = breakIntervalMin,
                    currentPhase = com.example.ui.model.SessionPhase.STUDY,
                    currentPhaseRemainingMillis = studyMillis.coerceAtMost(durationMillis),
                    currentPhaseTotalMillis = studyMillis,
                    currentCycleNumber = 1,
                    totalCyclesCount = totalCycles,
                    selectedPackages = packagesToBlock,
                    blockedAppsCount = packagesToBlock.size
                )
            }

            startCountdownTicker(endTime, startTime)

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

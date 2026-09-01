package com.example.data.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.model.SessionPhase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "study_lock_prefs")

data class SessionCycleState(
    val phase: SessionPhase,
    val phaseRemainingMillis: Long,
    val phaseTotalMillis: Long,
    val currentCycle: Int,
    val totalCycles: Int,
    val isAppBlockingActive: Boolean
)

data class ActiveSessionState(
    val isActive: Boolean = false,
    val sessionId: Long = 0L,
    val startTime: Long = 0L,
    val endTime: Long = 0L,
    val targetDurationMinutes: Int = 60,
    val studyIntervalMinutes: Int = 30,
    val breakIntervalMinutes: Int = 10,
    val blockedPackages: Set<String> = emptySet()
)

class StudyPreferences(private val context: Context) {

    companion object {
        val KEY_IS_STRICT_ACTIVE = booleanPreferencesKey("is_strict_active")
        val KEY_SESSION_START_TIME = longPreferencesKey("session_start_time")
        val KEY_SESSION_END_TIME = longPreferencesKey("session_end_time")
        val KEY_TARGET_DURATION_MIN = intPreferencesKey("target_duration_min")
        val KEY_STUDY_INTERVAL_MIN = intPreferencesKey("study_interval_min")
        val KEY_BREAK_INTERVAL_MIN = intPreferencesKey("break_interval_min")
        val KEY_ACTIVE_SESSION_ID = longPreferencesKey("active_session_id")
        val KEY_BLOCKED_PACKAGES = stringSetPreferencesKey("blocked_packages")
        val KEY_LANGUAGE = stringPreferencesKey("app_language")
        val KEY_STREAK_DAYS = intPreferencesKey("streak_days")
        val KEY_LAST_STUDY_DATE = stringPreferencesKey("last_study_date")
        val KEY_ALLOW_EMERGENCY_CALLS = booleanPreferencesKey("allow_emergency_calls")
    }

    val isStrictActiveFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        val active = prefs[KEY_IS_STRICT_ACTIVE] ?: false
        val endTime = prefs[KEY_SESSION_END_TIME] ?: 0L
        val now = System.currentTimeMillis()
        active && endTime > now
    }

    val activeSessionStateFlow: Flow<ActiveSessionState> = context.dataStore.data.map { prefs ->
        val active = prefs[KEY_IS_STRICT_ACTIVE] ?: false
        val startTime = prefs[KEY_SESSION_START_TIME] ?: 0L
        val endTime = prefs[KEY_SESSION_END_TIME] ?: 0L
        val targetDuration = prefs[KEY_TARGET_DURATION_MIN] ?: 60
        val studyInterval = prefs[KEY_STUDY_INTERVAL_MIN] ?: 30
        val breakInterval = prefs[KEY_BREAK_INTERVAL_MIN] ?: 10
        val blocked = prefs[KEY_BLOCKED_PACKAGES] ?: emptySet()
        val sessionId = prefs[KEY_ACTIVE_SESSION_ID] ?: 0L
        val now = System.currentTimeMillis()

        val isValidActive = active && endTime > now

        ActiveSessionState(
            isActive = isValidActive,
            sessionId = sessionId,
            startTime = startTime,
            endTime = endTime,
            targetDurationMinutes = targetDuration,
            studyIntervalMinutes = studyInterval,
            breakIntervalMinutes = breakInterval,
            blockedPackages = blocked
        )
    }

    val sessionEndTimeFlow: Flow<Long> = context.dataStore.data.map { prefs ->
        prefs[KEY_SESSION_END_TIME] ?: 0L
    }

    val sessionStartTimeFlow: Flow<Long> = context.dataStore.data.map { prefs ->
        prefs[KEY_SESSION_START_TIME] ?: 0L
    }

    val targetDurationMinutesFlow: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[KEY_TARGET_DURATION_MIN] ?: 60
    }

    val studyIntervalMinutesFlow: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[KEY_STUDY_INTERVAL_MIN] ?: 30
    }

    val breakIntervalMinutesFlow: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[KEY_BREAK_INTERVAL_MIN] ?: 10
    }

    val activeSessionIdFlow: Flow<Long> = context.dataStore.data.map { prefs ->
        prefs[KEY_ACTIVE_SESSION_ID] ?: 0L
    }

    val blockedPackagesFlow: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        prefs[KEY_BLOCKED_PACKAGES] ?: emptySet()
    }

    val languageFlow: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_LANGUAGE] ?: "hi" // Default to Hindi + English support with Hindi option
    }

    val streakDaysFlow: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[KEY_STREAK_DAYS] ?: 0
    }

    suspend fun startStrictSession(
        sessionId: Long,
        startTimeMillis: Long,
        endTimeMillis: Long,
        durationMinutes: Int,
        studyIntervalMin: Int,
        breakIntervalMin: Int,
        blockedPackages: Set<String>
    ) {
        context.dataStore.edit { prefs ->
            prefs[KEY_IS_STRICT_ACTIVE] = true
            prefs[KEY_ACTIVE_SESSION_ID] = sessionId
            prefs[KEY_SESSION_START_TIME] = startTimeMillis
            prefs[KEY_SESSION_END_TIME] = endTimeMillis
            prefs[KEY_TARGET_DURATION_MIN] = durationMinutes
            prefs[KEY_STUDY_INTERVAL_MIN] = studyIntervalMin
            prefs[KEY_BREAK_INTERVAL_MIN] = breakIntervalMin
            prefs[KEY_BLOCKED_PACKAGES] = blockedPackages
        }
    }

    suspend fun setCycleIntervals(studyMin: Int, breakMin: Int) {
        context.dataStore.edit { prefs ->
            prefs[KEY_STUDY_INTERVAL_MIN] = studyMin
            prefs[KEY_BREAK_INTERVAL_MIN] = breakMin
        }
    }

    suspend fun completeStrictSession() {
        context.dataStore.edit { prefs ->
            prefs[KEY_IS_STRICT_ACTIVE] = false
            prefs[KEY_SESSION_START_TIME] = 0L
            prefs[KEY_SESSION_END_TIME] = 0L
            prefs[KEY_ACTIVE_SESSION_ID] = 0L
        }
    }

    suspend fun setBlockedPackages(packages: Set<String>) {
        context.dataStore.edit { prefs ->
            prefs[KEY_BLOCKED_PACKAGES] = packages
        }
    }

    suspend fun setLanguage(lang: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_LANGUAGE] = lang
        }
    }

    suspend fun updateStreak(todayDate: String) {
        context.dataStore.edit { prefs ->
            val lastDate = prefs[KEY_LAST_STUDY_DATE] ?: ""
            val currentStreak = prefs[KEY_STREAK_DAYS] ?: 0
            if (lastDate != todayDate) {
                // If consecutive or first time
                prefs[KEY_STREAK_DAYS] = currentStreak + 1
                prefs[KEY_LAST_STUDY_DATE] = todayDate
            }
        }
    }

    suspend fun getActiveEndTime(): Long {
        return context.dataStore.data.map { it[KEY_SESSION_END_TIME] ?: 0L }.first()
    }

    suspend fun getActiveSessionId(): Long {
        return context.dataStore.data.map { it[KEY_ACTIVE_SESSION_ID] ?: 0L }.first()
    }

    suspend fun isStrictSessionActiveNow(): Boolean {
        val prefs = context.dataStore.data.first()
        val active = prefs[KEY_IS_STRICT_ACTIVE] ?: false
        val endTime = prefs[KEY_SESSION_END_TIME] ?: 0L
        return active && endTime > 0L && (System.currentTimeMillis() < endTime)
    }

    suspend fun isCurrentlyInStudyInterval(): Boolean {
        val prefs = context.dataStore.data.first()
        val active = prefs[KEY_IS_STRICT_ACTIVE] ?: false
        val startTime = prefs[KEY_SESSION_START_TIME] ?: 0L
        val endTime = prefs[KEY_SESSION_END_TIME] ?: 0L
        val now = System.currentTimeMillis()

        if (!active || now >= endTime || now < startTime) return false

        val studyMin = prefs[KEY_STUDY_INTERVAL_MIN] ?: 30
        val breakMin = prefs[KEY_BREAK_INTERVAL_MIN] ?: 10

        val studyMillis = studyMin * 60 * 1000L
        val breakMillis = breakMin * 60 * 1000L
        val cyclePeriod = (studyMillis + breakMillis).coerceAtLeast(60000L)

        val elapsed = now - startTime
        val posInCycle = elapsed % cyclePeriod

        // During the study portion of the cycle, blocking is active.
        // During the break portion (posInCycle >= studyMillis), blocking is lifted!
        return posInCycle < studyMillis
    }

    suspend fun getCurrentCycleState(now: Long = System.currentTimeMillis()): SessionCycleState {
        val prefs = context.dataStore.data.first()
        val active = prefs[KEY_IS_STRICT_ACTIVE] ?: false
        val startTime = prefs[KEY_SESSION_START_TIME] ?: 0L
        val endTime = prefs[KEY_SESSION_END_TIME] ?: 0L

        if (!active || now >= endTime || now < startTime) {
            return SessionCycleState(
                phase = SessionPhase.IDLE,
                phaseRemainingMillis = 0L,
                phaseTotalMillis = 0L,
                currentCycle = 1,
                totalCycles = 1,
                isAppBlockingActive = false
            )
        }

        val totalDurationMillis = (endTime - startTime).coerceAtLeast(1000L)
        val studyMin = prefs[KEY_STUDY_INTERVAL_MIN] ?: 30
        val breakMin = prefs[KEY_BREAK_INTERVAL_MIN] ?: 10

        val studyMillis = studyMin * 60 * 1000L
        val breakMillis = breakMin * 60 * 1000L
        val cyclePeriod = (studyMillis + breakMillis).coerceAtLeast(60000L)

        val elapsed = (now - startTime).coerceAtLeast(0L)
        val cycleIndex = (elapsed / cyclePeriod).toInt() + 1
        val totalCycles = ((totalDurationMillis + cyclePeriod - 1) / cyclePeriod).toInt().coerceAtLeast(1)

        val posInCycle = elapsed % cyclePeriod

        return if (posInCycle < studyMillis) {
            val remainingInStudy = (studyMillis - posInCycle).coerceAtMost(endTime - now)
            SessionCycleState(
                phase = SessionPhase.STUDY,
                phaseRemainingMillis = remainingInStudy.coerceAtLeast(0L),
                phaseTotalMillis = studyMillis,
                currentCycle = cycleIndex,
                totalCycles = totalCycles,
                isAppBlockingActive = true
            )
        } else {
            val remainingInBreak = (cyclePeriod - posInCycle).coerceAtMost(endTime - now)
            SessionCycleState(
                phase = SessionPhase.BREAK,
                phaseRemainingMillis = remainingInBreak.coerceAtLeast(0L),
                phaseTotalMillis = breakMillis,
                currentCycle = cycleIndex,
                totalCycles = totalCycles,
                isAppBlockingActive = false
            )
        }
    }

    suspend fun getBlockedPackagesSync(): Set<String> {
        val prefs = context.dataStore.data.first()
        return prefs[KEY_BLOCKED_PACKAGES] ?: emptySet()
    }

    suspend fun getIntervalsSync(): Pair<Int, Int> {
        val prefs = context.dataStore.data.first()
        val studyMin = prefs[KEY_STUDY_INTERVAL_MIN] ?: 30
        val breakMin = prefs[KEY_BREAK_INTERVAL_MIN] ?: 10
        return Pair(studyMin, breakMin)
    }

    suspend fun getLanguageSync(): String {
        val prefs = context.dataStore.data.first()
        return prefs[KEY_LANGUAGE] ?: "hi"
    }
}


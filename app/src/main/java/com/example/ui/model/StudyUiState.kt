package com.example.ui.model

import com.example.data.db.StudySessionEntity

enum class SessionPhase {
    IDLE,
    STUDY,
    BREAK
}

data class StudyUiState(
    val isStrictLockActive: Boolean = false,
    val remainingMillis: Long = 0L,
    val totalDurationMillis: Long = 0L,
    val sessionStartTime: Long = 0L,
    val sessionEndTime: Long = 0L,
    val studyIntervalMinutes: Int = 30,
    val breakIntervalMinutes: Int = 10,
    val currentPhase: SessionPhase = SessionPhase.IDLE,
    val currentPhaseRemainingMillis: Long = 0L,
    val currentPhaseTotalMillis: Long = 0L,
    val currentCycleNumber: Int = 1,
    val totalCyclesCount: Int = 1,
    val todayFocusMinutes: Int = 0,
    val completedSessionsCount: Int = 0,
    val streakDays: Int = 0,
    val totalFocusMinutes: Int = 0,
    val blockedAppsCount: Int = 0,
    val installedApps: List<AppInfo> = emptyList(),
    val selectedPackages: Set<String> = emptySet(),
    val language: String = "hi", // "hi" or "en"
    val recentSessions: List<StudySessionEntity> = emptyList(),
    val hasUsagePermission: Boolean = false,
    val hasOverlayPermission: Boolean = false,
    val hasAccessibilityPermission: Boolean = false,
    val showCompletionCelebration: Boolean = false,
    val completedSessionMinutes: Int = 0
) {
    val isCurrentlyInBreak: Boolean
        get() = isStrictLockActive && currentPhase == SessionPhase.BREAK

    val isCurrentlyInStudy: Boolean
        get() = isStrictLockActive && currentPhase == SessionPhase.STUDY

    val progressFraction: Float
        get() {
            if (totalDurationMillis <= 0L) return 0f
            val elapsed = (totalDurationMillis - remainingMillis).coerceAtLeast(0L)
            return (elapsed.toFloat() / totalDurationMillis.toFloat()).coerceIn(0f, 1f)
        }

    val phaseProgressFraction: Float
        get() {
            if (currentPhaseTotalMillis <= 0L) return 0f
            val elapsed = (currentPhaseTotalMillis - currentPhaseRemainingMillis).coerceAtLeast(0L)
            return (elapsed.toFloat() / currentPhaseTotalMillis.toFloat()).coerceIn(0f, 1f)
        }
}


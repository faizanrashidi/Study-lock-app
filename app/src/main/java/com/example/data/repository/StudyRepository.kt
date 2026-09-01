package com.example.data.repository

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import com.example.data.datastore.StudyPreferences
import com.example.data.db.BlockedAppDao
import com.example.data.db.BlockedAppEntity
import com.example.data.db.StudySessionDao
import com.example.data.db.StudySessionEntity
import com.example.ui.model.AppCategory
import com.example.ui.model.AppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class StudyRepository(
    private val context: Context,
    private val studySessionDao: StudySessionDao,
    private val blockedAppDao: BlockedAppDao,
    private val preferences: StudyPreferences
) {

    val isStrictActive: Flow<Boolean> = preferences.isStrictActiveFlow
    val activeSessionState: Flow<com.example.data.datastore.ActiveSessionState> = preferences.activeSessionStateFlow
    val sessionEndTime: Flow<Long> = preferences.sessionEndTimeFlow
    val sessionStartTime: Flow<Long> = preferences.sessionStartTimeFlow
    val targetDurationMinutes: Flow<Int> = preferences.targetDurationMinutesFlow
    val blockedPackages: Flow<Set<String>> = preferences.blockedPackagesFlow
    val language: Flow<String> = preferences.languageFlow
    val streakDays: Flow<Int> = preferences.streakDaysFlow

    val completedSessions: Flow<List<StudySessionEntity>> = studySessionDao.getCompletedSessions()
    val allSessions: Flow<List<StudySessionEntity>> = studySessionDao.getAllSessions()
    val totalFocusMinutes: Flow<Int?> = studySessionDao.getTotalFocusMinutes()
    val completedSessionsCount: Flow<Int> = studySessionDao.getCompletedSessionsCount()

    fun getTodayFocusMinutes(): Flow<Int?> {
        val todayStr = getTodayDateString()
        return studySessionDao.getTodayFocusMinutes(todayStr)
    }

    suspend fun startStrictStudySession(
        durationMinutes: Int,
        studyIntervalMin: Int = 30,
        breakIntervalMin: Int = 10,
        selectedApps: Set<String>
    ): Long {
        return withContext(Dispatchers.IO) {
            val startTime = System.currentTimeMillis()
            val endTime = startTime + (durationMinutes * 60 * 1000L)
            val todayStr = getTodayDateString()

            val session = StudySessionEntity(
                startTimeMillis = startTime,
                endTimeMillis = endTime,
                durationMinutes = durationMinutes,
                isCompleted = false,
                blockedAppsCount = selectedApps.size,
                dateString = todayStr,
                title = "Strict Study Session ($durationMinutes min)"
            )

            val sessionId = studySessionDao.insertSession(session)
            preferences.startStrictSession(
                sessionId = sessionId,
                startTimeMillis = startTime,
                endTimeMillis = endTime,
                durationMinutes = durationMinutes,
                studyIntervalMin = studyIntervalMin,
                breakIntervalMin = breakIntervalMin,
                blockedPackages = selectedApps
            )
            sessionId
        }
    }

    suspend fun completeActiveSession(sessionId: Long = 0L) {
        withContext(Dispatchers.IO) {
            val todayStr = getTodayDateString()
            val sessions = studySessionDao.getAllSessions().first()
            val targetId = if (sessionId > 0) sessionId else preferences.getActiveSessionId()
            val current = sessions.find { it.id == targetId } ?: sessions.firstOrNull { !it.isCompleted }
            if (current != null) {
                studySessionDao.updateSession(current.copy(isCompleted = true))
            }
            preferences.updateStreak(todayStr)
            preferences.completeStrictSession()
        }
    }

    suspend fun setLanguage(lang: String) {
        preferences.setLanguage(lang)
    }

    suspend fun updateBlockedApps(packages: Set<String>) {
        withContext(Dispatchers.IO) {
            preferences.setBlockedPackages(packages)
            // Also sync with Room database
            val existingApps = blockedAppDao.getAllApps().first()
            for (app in existingApps) {
                val shouldBeBlocked = packages.contains(app.packageName)
                if (app.isBlocked != shouldBeBlocked) {
                    blockedAppDao.updateAppBlockedStatus(app.packageName, shouldBeBlocked)
                }
            }
        }
    }

    suspend fun getInstalledAndSuggestedApps(): List<AppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = pm.queryIntentActivities(mainIntent, 0)
        val myPackageName = context.packageName

        val currentBlocked = preferences.getBlockedPackagesSync()

        val list = mutableListOf<AppInfo>()

        for (resolveInfo in resolveInfos) {
            val pkg = resolveInfo.activityInfo.packageName
            if (pkg == myPackageName) continue // Don't block self
            if (pkg == "com.android.settings") continue // Settings
            if (pkg == "com.google.android.dialer" || pkg == "com.android.dialer" || pkg == "com.android.server.telecom" || pkg == "com.android.phone") continue // Phone dialer / emergency
            if (pkg == "com.android.deskclock" || pkg == "com.google.android.deskclock") continue // Clock/Alarm
            if (pkg == "com.android.emergency") continue // Emergency info

            val appName = resolveInfo.loadLabel(pm).toString()
            val icon = resolveInfo.loadIcon(pm)
            val isSystem = (resolveInfo.activityInfo.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0

            val category = categorizePackage(pkg)
            val isBlocked = if (currentBlocked.isNotEmpty()) {
                currentBlocked.contains(pkg)
            } else {
                isDefaultDistractingApp(pkg)
            }

            list.add(
                AppInfo(
                    packageName = pkg,
                    appName = appName,
                    isBlocked = isBlocked,
                    category = category,
                    icon = icon,
                    isSystemApp = isSystem
                )
            )
        }

        // If list is empty (e.g. In some restricted emulators), populate standard popular apps list
        if (list.isEmpty()) {
            list.addAll(getFallbackAppsList(currentBlocked))
        }

        list.sortedWith(compareBy({ !it.isBlocked }, { it.appName.lowercase(Locale.getDefault()) }))
    }

    private fun categorizePackage(pkg: String): AppCategory {
        val lower = pkg.lowercase(Locale.getDefault())
        return when {
            lower.contains("game") || lower.contains("pubg") || lower.contains("freefire") ||
                    lower.contains("candycrush") || lower.contains("roblox") || lower.contains("minecraft") ||
                    lower.contains("ludo") || lower.contains("subway") || lower.contains("clash") ||
                    lower.contains("chess") || lower.contains("asphalt") -> AppCategory.GAMES

            lower.contains("instagram") || lower.contains("facebook") || lower.contains("twitter") ||
                    lower.contains("snapchat") || lower.contains("tiktok") || lower.contains("reddit") ||
                    lower.contains("whatsapp") || lower.contains("telegram") || lower.contains("discord") ||
                    lower.contains("messenger") || lower.contains("threads") || lower.contains("linkedin") ||
                    lower.contains("pinterest") -> AppCategory.SOCIAL

            lower.contains("youtube") || lower.contains("netflix") || lower.contains("primevideo") ||
                    lower.contains("hulu") || lower.contains("spotify") || lower.contains("hotstar") ||
                    lower.contains("jiocinema") || lower.contains("mxplayer") || lower.contains("twitch") ||
                    lower.contains("crunchyroll") || lower.contains("music") -> AppCategory.ENTERTAINMENT

            lower.contains("chrome") || lower.contains("firefox") || lower.contains("browser") ||
                    lower.contains("opera") || lower.contains("edge") || lower.contains("brave") ||
                    lower.contains("ucbrowser") || lower.contains("kiwi") -> AppCategory.BROWSER

            else -> AppCategory.OTHER
        }
    }

    private fun isDefaultDistractingApp(pkg: String): Boolean {
        val lower = pkg.lowercase(Locale.getDefault())
        return lower.contains("youtube") || lower.contains("instagram") ||
                lower.contains("facebook") || lower.contains("tiktok") ||
                lower.contains("twitter") || lower.contains("snapchat") ||
                lower.contains("reddit") || lower.contains("netflix") ||
                lower.contains("game") || lower.contains("chrome") ||
                lower.contains("pubg") || lower.contains("freefire")
    }

    private fun getFallbackAppsList(currentBlocked: Set<String>): List<AppInfo> {
        val defaults = listOf(
            Triple("com.instagram.android", "Instagram", AppCategory.SOCIAL),
            Triple("com.facebook.katana", "Facebook", AppCategory.SOCIAL),
            Triple("com.snapchat.android", "Snapchat", AppCategory.SOCIAL),
            Triple("com.twitter.android", "X (Twitter)", AppCategory.SOCIAL),
            Triple("com.whatsapp", "WhatsApp", AppCategory.SOCIAL),
            Triple("org.telegram.messenger", "Telegram", AppCategory.SOCIAL),
            Triple("com.reddit.frontpage", "Reddit", AppCategory.SOCIAL),
            Triple("com.google.android.youtube", "YouTube", AppCategory.ENTERTAINMENT),
            Triple("com.netflix.mediaclient", "Netflix", AppCategory.ENTERTAINMENT),
            Triple("com.spotify.music", "Spotify", AppCategory.ENTERTAINMENT),
            Triple("in.startv.hotstar", "Disney+ Hotstar", AppCategory.ENTERTAINMENT),
            Triple("com.dts.freefireth", "Free Fire MAX", AppCategory.GAMES),
            Triple("com.pubg.imobile", "BGMI / PUBG", AppCategory.GAMES),
            Triple("com.king.candycrushsaga", "Candy Crush", AppCategory.GAMES),
            Triple("com.android.chrome", "Google Chrome", AppCategory.BROWSER),
            Triple("org.mozilla.firefox", "Firefox Browser", AppCategory.BROWSER)
        )

        return defaults.map { (pkg, name, cat) ->
            AppInfo(
                packageName = pkg,
                appName = name,
                isBlocked = if (currentBlocked.isNotEmpty()) currentBlocked.contains(pkg) else true,
                category = cat,
                icon = null,
                isSystemApp = false
            )
        }
    }

    fun getTodayDateString(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        return sdf.format(Date())
    }
}

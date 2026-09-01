package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.StudyApplication
import com.example.ui.model.SessionPhase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

class StudyLockService : Service() {

    private val serviceScope = CoroutineScope(Dispatchers.Default + Job())
    private var timerJob: Job? = null

    // Track phase transitions to fire prominent alert notifications
    private var lastObservedPhase: SessionPhase? = null
    private var breakWarningSentForCycle: Int = -1

    companion object {
        const val ONGOING_CHANNEL_ID = "study_lock_channel"
        const val ALERTS_CHANNEL_ID = "study_alerts_channel"

        const val ONGOING_NOTIFICATION_ID = 1001
        const val COMPLETE_NOTIFICATION_ID = 1002
        const val BREAK_START_NOTIFICATION_ID = 1003
        const val BREAK_WARNING_NOTIFICATION_ID = 1004
        const val STUDY_RESUMED_NOTIFICATION_ID = 1005

        const val ACTION_START_LOCK = "ACTION_START_LOCK"
        const val ACTION_CHECK_STATE = "ACTION_CHECK_STATE"

        fun startService(context: Context) {
            val intent = Intent(context, StudyLockService::class.java).apply {
                action = ACTION_START_LOCK
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stopService(context: Context) {
            val intent = Intent(context, StudyLockService::class.java)
            context.stopService(intent)
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(
            ONGOING_NOTIFICATION_ID,
            buildLockNotification(
                phase = SessionPhase.STUDY,
                phaseTimeStr = "Starting...",
                totalTimeStr = "Starting...",
                cycle = 1,
                totalCycles = 1
            )
        )
        startWatchdogAndTimer()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return

            // 1. Silent Ongoing Service Channel (low importance so ticks don't beep every second)
            val ongoingChannel = NotificationChannel(
                ONGOING_CHANNEL_ID,
                getString(R.string.channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.channel_desc)
                setShowBadge(false)
            }

            // 2. High Priority Alert Channel for Break Start, Warning & Resumption Alerts
            val alertsChannel = NotificationChannel(
                ALERTS_CHANNEL_ID,
                "Study & Break Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifications for Break Starts, 1-Min Warning, and Study Resumptions"
                enableVibration(true)
                setShowBadge(true)
            }

            manager.createNotificationChannel(ongoingChannel)
            manager.createNotificationChannel(alertsChannel)
        }
    }

    private fun startWatchdogAndTimer() {
        timerJob?.cancel()
        timerJob = serviceScope.launch {
            val repo = StudyApplication.instance.repository
            val prefs = StudyApplication.instance.preferences

            var uninitializedRetries = 0
            while (isActive) {
                val endTime = prefs.getActiveEndTime()
                val now = System.currentTimeMillis()

                if (endTime <= 0L) {
                    if (uninitializedRetries < 10) {
                        uninitializedRetries++
                        delay(200)
                        continue
                    } else {
                        // Truly no active session configured
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                        break
                    }
                }
                uninitializedRetries = 0

                val remainingMillis = endTime - now

                if (remainingMillis <= 0L) {
                    // Session Completed!
                    repo.completeActiveSession()
                    showCompletionNotification()
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    break
                }

                val cycleState = prefs.getCurrentCycleState(now)
                val totalTimeStr = formatMillisToHms(remainingMillis)
                val phaseTimeStr = formatMillisToHms(cycleState.phaseRemainingMillis)
                val (studyMin, breakMin) = prefs.getIntervalsSync()

                // Check for Phase Transitions & Alert Notifications
                handlePhaseTransitionAlerts(
                    currentPhase = cycleState.phase,
                    phaseRemainingMillis = cycleState.phaseRemainingMillis,
                    phaseTimeStr = phaseTimeStr,
                    currentCycle = cycleState.currentCycle,
                    studyMin = studyMin,
                    breakMin = breakMin
                )

                // Update continuous live notification (10:00 -> 09:59 -> 09:58 ...)
                val notification = buildLockNotification(
                    phase = cycleState.phase,
                    phaseTimeStr = phaseTimeStr,
                    totalTimeStr = totalTimeStr,
                    cycle = cycleState.currentCycle,
                    totalCycles = cycleState.totalCycles
                )
                val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                manager?.notify(ONGOING_NOTIFICATION_ID, notification)

                // Watchdog: check foreground app via UsageStats if permission granted and currently in STUDY mode
                if (cycleState.isAppBlockingActive && AppBlockDetector.hasUsageStatsPermission(applicationContext)) {
                    val currentForeground = AppBlockDetector.getForegroundAppPackage(applicationContext)
                    if (currentForeground != null && currentForeground != packageName) {
                        val blockedSet = prefs.getBlockedPackagesSync()
                        if (blockedSet.contains(currentForeground)) {
                            AppBlockDetector.triggerLockOverlay(
                                applicationContext,
                                currentForeground,
                                cycleState.phaseRemainingMillis
                            )
                        }
                    }
                }

                delay(1000)
            }
        }
    }

    private fun handlePhaseTransitionAlerts(
        currentPhase: SessionPhase,
        phaseRemainingMillis: Long,
        phaseTimeStr: String,
        currentCycle: Int,
        studyMin: Int,
        breakMin: Int
    ) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        if (lastObservedPhase != null && lastObservedPhase != currentPhase) {
            if (currentPhase == SessionPhase.BREAK) {
                // Phase changed: Study -> Break!
                manager.cancel(STUDY_RESUMED_NOTIFICATION_ID)
                manager.cancel(BREAK_WARNING_NOTIFICATION_ID)
                showBreakStartedNotification(breakMin, phaseTimeStr)
            } else if (currentPhase == SessionPhase.STUDY) {
                // Phase changed: Break -> Study!
                manager.cancel(BREAK_START_NOTIFICATION_ID)
                manager.cancel(BREAK_WARNING_NOTIFICATION_ID)
                showStudyResumedNotification(currentCycle, studyMin)
            }
        }

        // Check for 1-minute remaining warning in Break phase
        if (currentPhase == SessionPhase.BREAK) {
            // Check if break has roughly 1 minute remaining (between 45s and 65s) and not notified for this cycle
            if (phaseRemainingMillis in 45000L..65000L && breakWarningSentForCycle != currentCycle) {
                showBreakEndingWarningNotification()
                breakWarningSentForCycle = currentCycle
            }
        }

        lastObservedPhase = currentPhase
    }

    private fun showBreakStartedNotification(breakMinutes: Int, phaseTimeStr: String) {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            BREAK_START_NOTIFICATION_ID,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = "🔓 Break Time Started (अब Break Time है)"
        val shortMessage = "App restrictions हटा दी गई हैं। अब आप अपने blocked apps इस्तेमाल कर सकते हैं। Break: $breakMinutes मिनट"
        val bigText = """
            • Study Mode temporarily paused है।
            • सभी selected blocked apps की restrictions अस्थायी रूप से हट गई हैं।
            • आप अब blocked और allowed दोनों apps इस्तेमाल कर सकते हैं।
            • Break Time Remaining: $phaseTimeStr (कुल $breakMinutes मिनट)
        """.trimIndent()

        val notification = NotificationCompat.Builder(this, ALERTS_CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(shortMessage)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .build()

        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        manager?.notify(BREAK_START_NOTIFICATION_ID, notification)
    }

    private fun showBreakEndingWarningNotification() {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            BREAK_WARNING_NOTIFICATION_ID,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = "⏰ Break लगभग समाप्त (Break Ending in 1 Min)"
        val message = "Study Mode 1 मिनट में फिर शुरू होगा। कृपया पढ़ाई के लिए तैयार हो जाएं।"

        val notification = NotificationCompat.Builder(this, ALERTS_CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText("⏰ $message\nBlocked apps अपने आप दोबारा लॉक हो जाएंगे।"))
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .build()

        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        manager?.notify(BREAK_WARNING_NOTIFICATION_ID, notification)
    }

    private fun showStudyResumedNotification(cycleNumber: Int, studyMinutes: Int) {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            STUDY_RESUMED_NOTIFICATION_ID,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = "🔒 STUDY MODE RESUMED (Cycle $cycleNumber)"
        val shortMessage = "📚 Study Time शुरू हो गया। App restrictions फिर से लागू कर दी गई हैं।"
        val bigText = """
            📚 Study Time शुरू हो गया
            • App restrictions फिर से लागू कर दी गई हैं।
            • Blocked apps अब फिर से restricted हैं।
            • अगला Study Cycle: $studyMinutes मिनट (Focus Mode ON)
        """.trimIndent()

        val notification = NotificationCompat.Builder(this, ALERTS_CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(shortMessage)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .build()

        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        manager?.notify(STUDY_RESUMED_NOTIFICATION_ID, notification)
    }

    private fun buildLockNotification(
        phase: SessionPhase,
        phaseTimeStr: String,
        totalTimeStr: String,
        cycle: Int,
        totalCycles: Int
    ): Notification {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val isBreak = phase == SessionPhase.BREAK

        val title = if (isBreak) {
            "🔓 Break Time: $phaseTimeStr (Apps Unlocked)"
        } else {
            "🔒 Strict Study Lock (Cycle $cycle/$totalCycles)"
        }

        val content = if (isBreak) {
            "Break: $phaseTimeStr • Apps Unlocked • Total left: $totalTimeStr"
        } else {
            "Study: $phaseTimeStr • Focus Mode • Total left: $totalTimeStr"
        }

        val bigText = if (isBreak) {
            "🔓 Break Time: $phaseTimeStr\nApp restrictions हटाई गई हैं। आप blocked apps इस्तेमाल कर सकते हैं।\nTotal left: $totalTimeStr • Cycle $cycle of $totalCycles"
        } else {
            "🔒 Focus Study: $phaseTimeStr\nBlocked apps are strictly locked.\nTotal left: $totalTimeStr • Cycle $cycle of $totalCycles"
        }

        return NotificationCompat.Builder(this, ONGOING_CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    private fun showCompletionNotification() {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            COMPLETE_NOTIFICATION_ID,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, ALERTS_CHANNEL_ID)
            .setContentTitle(getString(R.string.session_completed_title))
            .setContentText("🎉 बधाई हो! आपका Study Session सफलतापूर्वक समाप्त हुआ। सभी restrictions हटा दी गई हैं।")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "🎉 Study Session Complete!\nबधाई हो! आपका Study Session सफलतापूर्वक समाप्त हुआ। सभी restrictions हटा दी गई हैं और आपका सत्र इतिहास में सुरक्षित कर दिया गया है।"
                )
            )
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .build()

        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        manager?.notify(COMPLETE_NOTIFICATION_ID, notification)
    }

    private fun formatMillisToHms(millis: Long): String {
        val totalSec = (millis / 1000).coerceAtLeast(0)
        val hours = totalSec / 3600
        val minutes = (totalSec % 3600) / 60
        val seconds = totalSec % 60
        return String.format(Locale.getDefault(), "%02d:%02d:%02d", hours, minutes, seconds)
    }

    override fun onDestroy() {
        timerJob?.cancel()
        super.onDestroy()
    }
}

package com.example.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import com.example.StudyApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class StudyFocusAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(Dispatchers.Main + Job())

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return

        val targetPackage = event.packageName?.toString() ?: return
        if (targetPackage == packageName) return // Ignore self

        // Exempt system UI, home launcher, phone calling, emergency, clock
        if (targetPackage == "com.android.systemui" ||
            targetPackage == "android" ||
            targetPackage.contains("launcher", ignoreCase = true) ||
            targetPackage == "com.google.android.dialer" ||
            targetPackage == "com.android.dialer" ||
            targetPackage == "com.android.phone" ||
            targetPackage == "com.android.server.telecom" ||
            targetPackage == "com.android.emergency" ||
            targetPackage == "com.android.deskclock" ||
            targetPackage == "com.google.android.deskclock" ||
            targetPackage == "com.android.settings") {
            return
        }

        serviceScope.launch(Dispatchers.IO) {
            val prefs = StudyApplication.instance.preferences
            if (prefs.isStrictSessionActiveNow()) {
                // If currently in a BREAK interval, allow all apps freely!
                if (!prefs.isCurrentlyInStudyInterval()) {
                    return@launch
                }

                val blockedSet = prefs.getBlockedPackagesSync()
                if (blockedSet.contains(targetPackage)) {
                    val cycleState = prefs.getCurrentCycleState()
                    val remainingMillis = if (cycleState.phaseRemainingMillis > 0) {
                        cycleState.phaseRemainingMillis
                    } else {
                        prefs.getActiveEndTime() - System.currentTimeMillis()
                    }

                    if (remainingMillis > 0) {
                        // Immediately intercept and show the Study Lock Screen
                        AppBlockDetector.triggerLockOverlay(
                            applicationContext,
                            targetPackage,
                            remainingMillis
                        )
                    }
                }
            }
        }
    }

    override fun onInterrupt() {
        // Service interrupted
    }
}

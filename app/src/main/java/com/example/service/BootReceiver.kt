package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.datastore.StudyPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == "android.intent.action.QUICKBOOT_POWERON") {

            val prefs = StudyPreferences(context)
            CoroutineScope(Dispatchers.IO).launch {
                if (prefs.isStrictSessionActiveNow()) {
                    // Restore background service and lock enforcement
                    StudyLockService.startService(context)
                }
            }
        }
    }
}

package com.duskwall.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.UserManager
import com.duskwall.app.DuskWallApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_LOCKED_BOOT_COMPLETED &&
            action != QUICKBOOT_POWERON
        ) {
            return
        }

        // Only access DataStore / WorkManager when credential-encrypted storage is available
        val userManager = context.getSystemService(UserManager::class.java)
        if (userManager != null && !userManager.isUserUnlocked) {
            return
        }

        val pendingResult = goAsync()
        val app = context.applicationContext as? DuskWallApplication
        if (app == null) {
            pendingResult.finish()
            return
        }

        CoroutineScope(Dispatchers.Default).launch {
            try {
                app.container.themeDetectionManager.syncIfNeeded(
                    configuration = context.resources.configuration,
                    force = false
                )
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val QUICKBOOT_POWERON = "android.intent.action.QUICKBOOT_POWERON"
    }
}

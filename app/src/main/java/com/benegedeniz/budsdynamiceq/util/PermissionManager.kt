package com.benegedeniz.budsdynamiceq.util

import android.Manifest
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.benegedeniz.budsdynamiceq.media.MediaListenerService

object PermissionManager {
    fun hasRequiredPermissions(context: Context): Boolean {
        val prefs = context.getSharedPreferences("BudsPrefs", Context.MODE_PRIVATE)
        val hasCompletedSetup = prefs.getBoolean("has_seen_app_intro", false)
        
        val requiredPermissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (hasCompletedSetup) {
                arrayOf(
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.BLUETOOTH_SCAN
                )
            } else {
                arrayOf(
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.POST_NOTIFICATIONS
                )
            }
        } else {
            arrayOf(
                Manifest.permission.BLUETOOTH,
                Manifest.permission.BLUETOOTH_ADMIN
            )
        }
        val systemPerms = requiredPermissions.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
        // Only media features need notification access, so it must never lock anyone out after setup.
        return systemPerms && (hasCompletedSetup || hasNotificationAccess(context))
    }

    /** Asks the system directly as well: the settings list alone can miss access that was granted. */
    fun hasNotificationAccess(context: Context): Boolean =
        MediaListenerService.instance != null ||
            context.getSystemService(NotificationManager::class.java)
                .isNotificationListenerAccessGranted(ComponentName(context, MediaListenerService::class.java)) ||
            NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
}

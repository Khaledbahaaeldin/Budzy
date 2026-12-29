package com.benegedeniz.budsdynamiceq.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import com.benegedeniz.budsdynamiceq.bluetooth.BudsBrand

/** The earbuds' own app, from Samsung or Anker. While it is active it keeps taking the connection back from Budzy. */
data class OfficialApp(val packageName: String, val label: String) {
    fun openSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
        }
    }

    companion object {
        /** The part for one earbud model comes first: Galaxy Wearable itself may still be needed for a watch. Also listed in the manifest. */
        private val SAMSUNG = listOf("friday", "popcorn", "neobean", "attic", "berry", "zenith", "pearl", "paran", "jelly")
            .map { "com.samsung.accessory.${it}mgr" } + "com.samsung.android.app.watchmanager"

        private val SOUNDCORE = listOf("com.oceanwing.soundcore")

        /** The first one that is installed and not turned off. */
        fun find(context: Context, brand: BudsBrand): OfficialApp? = (if (brand == BudsBrand.SOUNDCORE) SOUNDCORE else SAMSUNG).firstNotNullOfOrNull { name ->
            try {
                val info = context.packageManager.getApplicationInfo(name, 0)
                if (info.enabled) OfficialApp(name, info.loadLabel(context.packageManager).toString()) else null
            } catch (_: PackageManager.NameNotFoundException) {
                null
            }
        }
    }
}

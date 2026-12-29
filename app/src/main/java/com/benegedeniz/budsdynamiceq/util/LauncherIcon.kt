package com.benegedeniz.budsdynamiceq.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.benegedeniz.budsdynamiceq.MainActivity
import com.benegedeniz.budsdynamiceq.R

/** The icons the user can choose from. Each one is an activity-alias in the manifest, and exactly one is enabled. */
enum class LauncherIcon(private val alias: String, @param:DrawableRes val picture: Int, @param:StringRes val label: Int) {
    EARBUDS("IconEarbuds", R.drawable.icon_earbuds, R.string.icon_earbuds),
    FLAT("IconFlat", R.drawable.icon_flat, R.string.icon_flat);

    fun component(context: Context) = ComponentName(context, "${MainActivity::class.java.name.substringBeforeLast('.')}.$alias")

    companion object {
        /**
         * Shows [chosen] in the launcher. Android closes the screen that was opened through the icon that goes away,
         * so this is called once the user has left the app.
         */
        fun apply(context: Context, chosen: LauncherIcon) {
            val packages = context.packageManager
            val isShown = { icon: LauncherIcon ->
                when (packages.getComponentEnabledSetting(icon.component(context))) {
                    PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> icon == EARBUDS
                    else -> packages.getComponentEnabledSetting(icon.component(context)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                }
            }
            // The new one first, so there is never a moment without an icon.
            for (icon in entries.sortedByDescending { it == chosen }) {
                if (isShown(icon) == (icon == chosen)) continue
                val state = if (icon == chosen) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                packages.setComponentEnabledSetting(icon.component(context), state, PackageManager.DONT_KILL_APP)
            }
        }

        fun saved(context: Context): LauncherIcon =
            context.getSharedPreferences("BudsPrefs", Context.MODE_PRIVATE).getString("launcher_icon", null).let { name -> entries.find { it.name == name } } ?: EARBUDS
    }
}

package com.benegedeniz.budsdynamiceq

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.benegedeniz.budsdynamiceq.ui.main.MainScreen
import com.benegedeniz.budsdynamiceq.util.LauncherIcon
import com.benegedeniz.budsdynamiceq.ui.setup.IntroScreen
import com.benegedeniz.budsdynamiceq.ui.setup.SetupScreen
import com.benegedeniz.budsdynamiceq.ui.theme.BudsDynamicEQTheme
import com.benegedeniz.budsdynamiceq.util.CrashLog
import com.benegedeniz.budsdynamiceq.util.PermissionManager
import com.benegedeniz.budsdynamiceq.util.UpdateChecker
import kotlinx.coroutines.launch

/** Opens the settings with what is new. */
const val ACTION_SHOW_UPDATE = "io.github.khaledbahaaeldin.budzy.SHOW_UPDATE"

val LocalGlobalNavBarBottom = compositionLocalOf { 0.dp }

class MainActivity : ComponentActivity() {
    private var showUpdate by mutableStateOf(false)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == ACTION_SHOW_UPDATE) showUpdate = true
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(com.benegedeniz.budsdynamiceq.util.LanguageUtils.setLocale(newBase))
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) LauncherIcon.apply(this, LauncherIcon.saved(this))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashLog.install(this)
        // Not when Android brings the app back later with the same intent.
        val isOld = savedInstanceState != null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (intent.action == ACTION_SHOW_UPDATE && !isOld) showUpdate = true
        UpdateChecker.keepWatch(this)
        enableEdgeToEdge()
        
        // Start Foreground Service only if we have a saved device
        val prefs = getSharedPreferences("BudsPrefs", Context.MODE_PRIVATE)
        val hasSavedDevice = prefs.getString("saved_mac_address", null) != null
        
        if (hasSavedDevice && PermissionManager.hasRequiredPermissions(this)) {
            val serviceIntent = Intent(this, com.benegedeniz.budsdynamiceq.service.BudsService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(serviceIntent)
            } else {
                startService(serviceIntent)
            }
        }

        setContent {
            val prefs = getSharedPreferences("BudsPrefs", Context.MODE_PRIVATE)
            var themePreference by remember { mutableStateOf(prefs.getInt("theme_preference", 0)) }
            var enableHaptics by remember { mutableStateOf(prefs.getBoolean("enable_haptics", true)) }
            
            DisposableEffect(Unit) {
                val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { sharedPreferences, key ->
                    when (key) {
                        "theme_preference" -> themePreference = sharedPreferences.getInt(key, 0)
                        "enable_haptics" -> enableHaptics = sharedPreferences.getBoolean(key, true)
                    }
                }
                prefs.registerOnSharedPreferenceChangeListener(listener)
                onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
            }

            val systemDarkTheme = androidx.compose.foundation.isSystemInDarkTheme()
            val isDarkTheme = when (themePreference) {
                1 -> false
                2 -> true
                else -> systemDarkTheme
            }

            BudsDynamicEQTheme(darkTheme = isDarkTheme) {
                var permissionsGranted by remember { mutableStateOf(PermissionManager.hasRequiredPermissions(this@MainActivity)) }
                // The saved name is older than the first-run order: it now means setup was finished once.
                var isSetUp by remember { mutableStateOf(prefs.getBoolean("has_seen_app_intro", false)) }
                var hasSeenWelcome by remember { mutableStateOf(prefs.getBoolean("has_seen_welcome", false)) }
                var startByConnecting by remember { mutableStateOf(false) }
                val appCoroutineScope = rememberCoroutineScope()
                val appContext = LocalContext.current
                
                LaunchedEffect(Unit) {
                    val versionName = try {
                        appContext.packageManager.getPackageInfo(appContext.packageName, 0).versionName ?: "N/A"
                    } catch (e: Exception) {
                        "N/A"
                    }
                    UpdateChecker.checkForUpdates(versionName, appCoroutineScope)
                }
                
                val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                val originalHaptic = androidx.compose.ui.platform.LocalHapticFeedback.current
                val customHaptic = remember(enableHaptics, originalHaptic) {
                    if (enableHaptics) {
                        originalHaptic
                    } else {
                        object : androidx.compose.ui.hapticfeedback.HapticFeedback {
                            override fun performHapticFeedback(hapticFeedbackType: androidx.compose.ui.hapticfeedback.HapticFeedbackType) {
                                // Do nothing
                            }
                        }
                    }
                }
                
                CompositionLocalProvider(
                    LocalGlobalNavBarBottom provides navBarBottom,
                    androidx.compose.ui.platform.LocalHapticFeedback provides customHaptic
                ) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        when {
                            permissionsGranted && isSetUp -> MainScreen(startByConnecting, showUpdate) { showUpdate = false }
                            !isSetUp && !hasSeenWelcome -> IntroScreen {
                                prefs.edit().putBoolean("has_seen_welcome", true).apply()
                                hasSeenWelcome = true
                            }
                            else -> SetupScreen {
                                startByConnecting = !isSetUp && !hasSavedDevice
                                prefs.edit().putBoolean("has_seen_app_intro", true).apply()
                                isSetUp = true
                                permissionsGranted = true
                            }
                        }
                    }
                }
            }
        }
    }
}
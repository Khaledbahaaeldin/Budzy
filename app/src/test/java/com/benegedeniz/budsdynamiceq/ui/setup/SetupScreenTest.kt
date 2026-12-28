package com.benegedeniz.budsdynamiceq.ui.setup

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.benegedeniz.budsdynamiceq.media.MediaListenerService
import com.benegedeniz.budsdynamiceq.util.PermissionManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h892dp-xhdpi", application = Application::class)
class SetupScreenTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private var done = false

    private fun allowBluetooth() = shadowOf(app).grantPermissions(
        Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.POST_NOTIFICATIONS,
    )

    /** Grants it in the system only, leaving the settings list the old check read untouched. */
    private fun allowNotificationAccess() = shadowOf(app.getSystemService(NotificationManager::class.java))
        .setNotificationListenerAccessGranted(ComponentName(app, MediaListenerService::class.java), true)

    @Test
    fun noticesAccessThatArrivesWhileOpen() {
        allowBluetooth()
        rule.setContent { SetupScreen { done = true } }
        rule.mainClock.advanceTimeBy(2000)
        rule.onNodeWithText("Choose earbuds").assertDoesNotExist()
        allowNotificationAccess()
        rule.mainClock.advanceTimeBy(2000)
        rule.onNodeWithText("Choose earbuds").assertIsDisplayed().performClick()
        assertTrue(done)
    }

    @Test
    fun canContinueWithoutAccess() {
        allowBluetooth()
        rule.setContent { SetupScreen { done = true } }
        rule.onNodeWithText("Continue anyway").assertIsDisplayed().performClick()
        assertTrue(done)
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi", fontScale = 1.3f)
    fun canContinueOnSmallScreenWithLargeText() = canContinueWithoutAccess()

    @Test
    fun missingAccessOnlyMattersDuringSetup() {
        allowBluetooth()
        assertFalse(PermissionManager.hasRequiredPermissions(app))
        app.getSharedPreferences("BudsPrefs", Context.MODE_PRIVATE).edit().putBoolean("has_seen_app_intro", true).commit()
        assertTrue(PermissionManager.hasRequiredPermissions(app))
    }
}

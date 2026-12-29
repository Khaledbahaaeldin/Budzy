package com.benegedeniz.budsdynamiceq.ui.settings

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.ui.kit.FlatSheet
import com.benegedeniz.budsdynamiceq.ui.kit.shoot
import com.benegedeniz.budsdynamiceq.ui.kit.show
import com.benegedeniz.budsdynamiceq.util.LauncherIcon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xhdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LauncherIconTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun choosing() {
        var icon by mutableStateOf(LauncherIcon.EARBUDS)
        rule.show { FlatSheet("App icon", "Your home screen may drop the old icon. Add Budzy again from the app list.") { IconChoice(icon) { icon = it } } }
        rule.shoot("icon")
        rule.onNodeWithText("Flat earbuds").performClick()
        assertEquals(LauncherIcon.FLAT, icon)
    }

    @Test @Config(qualifiers = "ru-w360dp-h640dp-night-xhdpi", fontScale = 1.3f)
    fun darkRussian() {
        rule.show(dark = true) { FlatSheet("Значок приложения") { IconChoice(LauncherIcon.FLAT) {} } }
        rule.shoot("icon-ru-dark")
    }

    @Test fun oneIconIsShownAtATime() {
        val context = RuntimeEnvironment.getApplication()
        fun shown() = context.packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(context.packageName), 0)
            .map { it.activityInfo.name.substringAfterLast('.') }.filter { it.startsWith("Icon") || it == "MainActivity" }
        assertEquals(listOf("IconEarbuds"), shown())
        for (icon in listOf(LauncherIcon.EARBUDS, LauncherIcon.FLAT, LauncherIcon.FLAT, LauncherIcon.EARBUDS)) {
            LauncherIcon.apply(context, icon)
            assertEquals(listOf(icon.component(context).className.substringAfterLast('.')), shown())
        }
    }

    @Test fun layers() {
        val resources = RuntimeEnvironment.getApplication().resources
        for ((name, id) in listOf("launcher" to R.mipmap.ic_launcher, "launcher-flat" to R.mipmap.ic_launcher_flat)) {
            val icon = resources.getDrawable(id, null) as AdaptiveIconDrawable
            assertNotNull(icon.monochrome)
            val out = Bitmap.createBitmap(384, 384, Bitmap.Config.ARGB_8888)
            icon.setBounds(0, 0, 384, 384)
            icon.draw(Canvas(out))
            File("build/screens").mkdirs()
            File("build/screens/$name.png").outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}

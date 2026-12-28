package com.benegedeniz.budsdynamiceq.ui.kit

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import com.benegedeniz.budsdynamiceq.ui.home.HomeRule
import com.benegedeniz.budsdynamiceq.ui.theme.BudsDynamicEQTheme
import java.io.File

/** Shows [content] in the app theme with the clock held, so a picture can be taken at a known moment. */
fun HomeRule.show(dark: Boolean = false, millis: Int = 2400, content: @Composable () -> Unit) {
    mainClock.autoAdvance = false
    setContent {
        BudsDynamicEQTheme(darkTheme = dark, dynamicColor = false) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { content() }
        }
    }
    pass(millis)
}

/** Images load off the main thread, so they get real time as well as test time. */
fun HomeRule.pass(millis: Int) = repeat(millis / 96) {
    waitForIdle()
    Thread.sleep(25)
    mainClock.advanceTimeBy(96)
}

fun HomeRule.shoot(name: String) {
    waitForIdle()
    runOnIdle {
        val view = activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        File("build/screens/$name.png").apply { parentFile!!.mkdirs() }.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}

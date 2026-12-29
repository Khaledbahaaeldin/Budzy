package com.benegedeniz.budsdynamiceq.util

import android.app.Application
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class CrashLogTest {
    private val context = RuntimeEnvironment.getApplication()
    private val before = Thread.getDefaultUncaughtExceptionHandler()

    @After fun end() = Thread.setDefaultUncaughtExceptionHandler(before)

    @Test
    fun keepsTheCrashAndPassesItOn() {
        assertNull(CrashLog.last(context))
        var passedOn: Throwable? = null
        Thread.setDefaultUncaughtExceptionHandler { _, error -> passedOn = error }
        CrashLog.install(context)
        CrashLog.install(context)
        val crash = IllegalStateException("No answer from A4:C1:38:4E:09:D3")
        Thread.getDefaultUncaughtExceptionHandler()!!.uncaughtException(Thread.currentThread(), crash)
        assertSame(crash, passedOn)
        val text = CrashLog.last(context)!!
        assertTrue(text, text.startsWith("Budzy ") && "Android 15" in text)
        assertTrue(text, "IllegalStateException" in text && "CrashLogTest" in text)
        assertFalse("the address is left out", "A4:C1" in text)
    }
}

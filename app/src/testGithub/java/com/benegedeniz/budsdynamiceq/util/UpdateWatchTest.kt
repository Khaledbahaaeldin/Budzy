package com.benegedeniz.budsdynamiceq.util

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.app.job.JobScheduler
import android.content.Context
import android.content.pm.PackageManager
import com.benegedeniz.budsdynamiceq.ACTION_SHOW_UPDATE
import com.benegedeniz.budsdynamiceq.MainActivity
import com.benegedeniz.budsdynamiceq.util.UpdateChecker.UpdateStatus
import java.io.IOException
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class UpdateWatchTest {
    private val context: Application = RuntimeEnvironment.getApplication()
    private val jobs = context.getSystemService(JobScheduler::class.java)
    private val notes = context.getSystemService(NotificationManager::class.java)
    private val prefs = context.getSharedPreferences("BudsPrefs", Context.MODE_PRIVATE)
    private val realAsk = UpdateChecker.ask

    private fun installed(version: String) {
        shadowOf(context.packageManager).getInternalMutablePackageInfo(context.packageName).versionName = version
    }

    private fun github(tag: String) {
        UpdateChecker.ask = { 200 to """{"tag_name":"$tag","html_url":"https://github.com/x/releases/$tag","body":"- New"}""" }
    }

    private val shown: Notification? get() = notes.activeNotifications.firstOrNull { it.id == UpdateWatch.NOTE }?.notification

    @Before fun begin() = installed("1.0.0")

    @After fun end() {
        UpdateChecker.ask = realAsk
        UpdateChecker.forget()
    }

    @Test
    fun looksOnceADayWhenOnline() {
        UpdateWatch.keep(context)
        val job = jobs.getPendingJob(UpdateWatch.JOB)!!
        assertTrue(job.isPeriodic && job.isPersisted)
        assertEquals(24 * 60 * 60 * 1000L, job.intervalMillis)
        assertNotNull(job.requiredNetwork)
        UpdateWatch.keep(context)
        assertTrue("opening the app again must not start the day over", job === jobs.getPendingJob(UpdateWatch.JOB))
        // Android 14 refuses a job that waits for the network without this one.
        val asked = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS).requestedPermissions!!
        assertTrue(Manifest.permission.ACCESS_NETWORK_STATE in asked && Manifest.permission.RECEIVE_BOOT_COMPLETED in asked)
    }

    @Test
    fun theSwitchStopsIt() {
        UpdateWatch.keep(context)
        github("v1.0.1")
        UpdateWatch.look(context)
        assertNotNull(shown)
        prefs.edit().putBoolean("update_notices", false).commit()
        UpdateWatch.keep(context)
        assertNull(jobs.getPendingJob(UpdateWatch.JOB))
        assertNull(shown)
        github("v1.0.2")
        UpdateWatch.look(context)
        assertNull("a check that was already on its way stays silent", shown)
    }

    @Test
    fun tellsOncePerVersionWithoutASound() {
        github("v1.0.1")
        UpdateWatch.look(context)
        val note = shown!!
        assertEquals("Budzy has an update", note.extras.getString(Notification.EXTRA_TITLE))
        assertEquals("You have 1.0.0, the new one is 1.0.1", note.extras.getString(Notification.EXTRA_TEXT))
        assertEquals(NotificationManager.IMPORTANCE_LOW, notes.getNotificationChannel(note.channelId).importance)
        assertTrue(note.flags and Notification.FLAG_AUTO_CANCEL != 0)
        val tap = shadowOf(note.contentIntent).savedIntent
        assertEquals(MainActivity::class.java.name, tap.component!!.className)
        assertEquals(ACTION_SHOW_UPDATE, tap.action)
        assertTrue("the app shows it too", UpdateChecker.updateStatus.value is UpdateStatus.Available)

        notes.cancelAll()
        UpdateWatch.look(context)
        assertNull("told already", shown)
        github("v1.0.2")
        UpdateWatch.look(context)
        assertNotNull("a newer one is news", shown)
    }

    @Test
    fun staysSilentWithoutNews() {
        for (answer in listOf<() -> Pair<Int, String>>(
            { 200 to """{"tag_name":"v1.0.0","html_url":"x"}""" }, { 404 to "" }, { 500 to "" }, { 200 to "not json" }, { throw IOException("offline") },
        )) {
            UpdateChecker.ask = answer
            UpdateWatch.look(context)
            assertNull(shown)
        }
        github("v1.0.1")
        UpdateWatch.look(context)
        assertNotNull(shown)
    }

    @Test
    fun waitsWhileNotificationsAreOff() {
        shadowOf(notes).setNotificationsEnabled(false)
        github("v1.0.1")
        UpdateWatch.look(context)
        shadowOf(notes).setNotificationsEnabled(true)
        UpdateWatch.look(context)
        assertNotNull(shown)
    }

    @Test
    fun goesAwayOnceTheUpdateIsIn() {
        github("v1.0.1")
        UpdateWatch.look(context)
        assertNotNull(shown)
        installed("1.0.1")
        UpdateWatch.keep(context)
        assertNull(shown)
    }

    @Test
    fun theJobDoesTheLooking() {
        github("v1.0.1")
        val service = Robolectric.setupService(UpdateJob::class.java)
        assertTrue(service.onStartJob(null))
        val end = System.currentTimeMillis() + 5000
        while ((shown == null || !shadowOf(service).isJobFinished) && System.currentTimeMillis() < end) Thread.sleep(20)
        assertNotNull(shown)
        assertTrue(shadowOf(service).isJobFinished)
        assertFalse(shadowOf(service).isRescheduleNeeded)
    }
}

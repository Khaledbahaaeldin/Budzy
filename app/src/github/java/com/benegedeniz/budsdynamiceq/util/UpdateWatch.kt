package com.benegedeniz.budsdynamiceq.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.benegedeniz.budsdynamiceq.ACTION_SHOW_UPDATE
import com.benegedeniz.budsdynamiceq.MainActivity
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.util.UpdateChecker.UpdateStatus
import kotlin.concurrent.thread

private const val DAY_MS = 24 * 60 * 60 * 1000L
/** The last version a notification told about. */
private const val TOLD = "update_told"

/** Asks GitHub once a day for a newer Budzy, and tells about each version once, without a sound. */
object UpdateWatch {
    // Far from the numbers WorkManager, which the widgets bring along, gives its own jobs.
    const val JOB = 20_261_230
    const val NOTE = 3
    private const val CHANNEL = "updates"

    private fun prefs(context: Context) = context.getSharedPreferences("BudsPrefs", Context.MODE_PRIVATE)
    private fun isOn(context: Context) = prefs(context).getBoolean("update_notices", true)
    private fun notes(context: Context) = context.getSystemService(NotificationManager::class.java)
    private fun installed(context: Context) = context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()

    /** Starts or stops the daily look, as the setting says, and takes back a notification that no longer holds. */
    fun keep(context: Context) {
        val jobs = context.getSystemService(JobScheduler::class.java)
        if (!isOn(context)) {
            jobs.cancel(JOB)
            notes(context).cancel(NOTE)
            return
        }
        val told = prefs(context).getString(TOLD, null)
        if (told != null && !UpdateChecker.isVersionLower(installed(context), told)) notes(context).cancel(NOTE)
        // Scheduling it again would start the day over.
        if (jobs.getPendingJob(JOB) != null) return
        jobs.schedule(
            JobInfo.Builder(JOB, ComponentName(context, UpdateJob::class.java))
                .setPeriodic(DAY_MS).setPersisted(true).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build(),
        )
    }

    /** Goes online, so not for the main thread. */
    fun look(context: Context) {
        val version = installed(context)
        val update = UpdateChecker.look(version) as? UpdateStatus.Available ?: return
        UpdateChecker.found(update)
        val notes = notes(context)
        if (!isOn(context) || !notes.areNotificationsEnabled() || prefs(context).getString(TOLD, null) == update.latestVersion) return
        val words = LanguageUtils.setLocale(context)
        notes.createNotificationChannel(NotificationChannel(CHANNEL, words.getString(R.string.upd_channel), NotificationManager.IMPORTANCE_LOW))
        val open = Intent(context, MainActivity::class.java).setAction(ACTION_SHOW_UPDATE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        notes.notify(
            NOTE,
            NotificationCompat.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_earbuds).setColor(context.getColor(R.color.note_primary))
                .setContentTitle(words.getString(R.string.upd_title)).setContentText(words.getString(R.string.upd_versions, version, update.latestVersion))
                .setContentIntent(PendingIntent.getActivity(context, NOTE, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
                .setAutoCancel(true).build(),
        )
        prefs(context).edit().putString(TOLD, update.latestVersion).apply()
    }
}

class UpdateJob : JobService() {
    override fun onStartJob(params: JobParameters?): Boolean {
        thread(name = "update-look") {
            runCatching { UpdateWatch.look(applicationContext) }
            // Without an answer, tomorrow is soon enough.
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters?) = false
}

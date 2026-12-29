package com.benegedeniz.budsdynamiceq.util

import android.content.Context
import android.os.Build
import java.io.File
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/** Keeps the last crash on the phone, so its owner can share it. Nothing is sent by itself. */
object CrashLog {
    private const val MAX_LENGTH = 12_000
    private val ADDRESS = Regex("([0-9A-Fa-f]{2}[:-]){5}[0-9A-Fa-f]{2}")
    private var isInstalled = false

    /** Safe to call from every way into the app. Android still handles the crash as usual afterwards. */
    @Synchronized
    fun install(context: Context) {
        if (isInstalled) return
        isInstalled = true
        val app = context.applicationContext
        val next = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { save(app, thread.name, error) }
            next?.uncaughtException(thread, error)
        }
    }

    fun save(context: Context, thread: String, error: Throwable) {
        val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName
        val time = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS)
        val text = """
            |Budzy $version crashed, $time
            |${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}, thread $thread
            |
        """.trimMargin() + error.stackTraceToString()
        file(context).writeText(text.replace(ADDRESS, "xx:xx:xx:xx:xx:xx").take(MAX_LENGTH))
    }

    fun last(context: Context): String? = runCatching { file(context).takeIf { it.exists() }?.readText() }.getOrNull()

    private fun file(context: Context) = File(context.noBackupFilesDir, "last-crash.txt")
}

package com.benegedeniz.budsdynamiceq.util

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object UpdateChecker {
    const val CAN_CHECK = true
    private const val LATEST_URL = "https://api.github.com/repos/Khaledbahaaeldin/Budzy/releases/latest"

    sealed class UpdateStatus {
        object Idle : UpdateStatus()
        object Checking : UpdateStatus()
        data class Available(val latestVersion: String, val downloadUrl: String, val notes: String = "") : UpdateStatus()
        object UpToDate : UpdateStatus()
        data class Error(val message: String) : UpdateStatus()
    }

    private val _updateStatus = MutableStateFlow<UpdateStatus>(UpdateStatus.Idle)
    val updateStatus: StateFlow<UpdateStatus> = _updateStatus.asStateFlow()

    private val _isUpdateAvailable = MutableStateFlow(false)
    val isUpdateAvailable: StateFlow<Boolean> = _isUpdateAvailable.asStateFlow()

    /** Asks GitHub: the status code and the answer. Tests put their own here. */
    internal var ask: () -> Pair<Int, String> = ::askGitHub

    private fun askGitHub(): Pair<Int, String> {
        val connection = URL(LATEST_URL).openConnection() as HttpURLConnection
        connection.connectTimeout = 5000
        connection.readTimeout = 5000
        connection.useCaches = false
        val code = connection.responseCode
        return code to if (code == HttpURLConnection.HTTP_OK) connection.inputStream.bufferedReader().use { it.readText() } else ""
    }

    internal fun forget() {
        _updateStatus.value = UpdateStatus.Idle
        _isUpdateAvailable.value = false
    }

    internal fun found(status: UpdateStatus) {
        _updateStatus.value = status
        _isUpdateAvailable.value = status is UpdateStatus.Available
    }

    /** What GitHub says about [currentVersion]. Goes online, so not for the main thread. */
    internal fun look(currentVersion: String): UpdateStatus = try {
        val (code, answer) = ask()
        when (code) {
            HttpURLConnection.HTTP_OK -> {
                val release = JSONObject(answer)
                val latest = release.getString("tag_name").trimStart('v', 'V')
                if (isVersionLower(currentVersion, latest)) UpdateStatus.Available(latest, release.getString("html_url"), release.optString("body")) else UpdateStatus.UpToDate
            }
            // No release has been published yet.
            HttpURLConnection.HTTP_NOT_FOUND -> UpdateStatus.UpToDate
            else -> UpdateStatus.Error("HTTP $code")
        }
    } catch (e: Exception) {
        UpdateStatus.Error(e.localizedMessage ?: "Network error")
    }

    fun checkForUpdates(currentVersion: String, scope: CoroutineScope) {
        if (currentVersion.isEmpty() || currentVersion == "N/A") return
        scope.launch(Dispatchers.IO) {
            // An update that is known stays on screen while asking again, and when there is no answer.
            val known = _updateStatus.value is UpdateStatus.Available
            if (!known) _updateStatus.value = UpdateStatus.Checking
            val status = look(currentVersion)
            if (!known || status !is UpdateStatus.Error) found(status)
        }
    }

    /** Looks once a day while the app is closed, if the setting allows it. */
    fun keepWatch(context: Context) = UpdateWatch.keep(context)

    fun isVersionLower(current: String, latest: String): Boolean {
        fun parse(v: String): List<Int> {
            return v.trim().trimStart('v', 'V')
                .split(".")
                .map { part -> part.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }
        }
        val cParts = parse(current)
        val lParts = parse(latest)
        val maxLen = maxOf(cParts.size, lParts.size)
        for (i in 0 until maxLen) {
            val c = cParts.getOrElse(i) { 0 }
            val l = lParts.getOrElse(i) { 0 }
            if (c < l) return true
            if (c > l) return false
        }
        return false
    }
}

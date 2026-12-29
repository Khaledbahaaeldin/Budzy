package com.benegedeniz.budsdynamiceq.util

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

    fun checkForUpdates(currentVersion: String, scope: CoroutineScope) {
        if (currentVersion.isEmpty() || currentVersion == "N/A") return
        
        scope.launch(Dispatchers.IO) {
            _updateStatus.value = UpdateStatus.Checking
            try {
                val url = URL(LATEST_URL)
                val connection = url.openConnection() as HttpURLConnection
                connection.connectTimeout = 5000
                connection.readTimeout = 5000
                connection.requestMethod = "GET"
                connection.useCaches = false
                
                val responseCode = connection.responseCode
                if (responseCode == HttpURLConnection.HTTP_OK) {
                    val release = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                    val latest = release.getString("tag_name").trimStart('v', 'V')
                    if (isVersionLower(currentVersion, latest)) {
                        _isUpdateAvailable.value = true
                        _updateStatus.value = UpdateStatus.Available(latest, release.getString("html_url"), release.optString("body"))
                    } else {
                        _isUpdateAvailable.value = false
                        _updateStatus.value = UpdateStatus.UpToDate
                    }
                } else if (responseCode == HttpURLConnection.HTTP_NOT_FOUND) {
                    // No release has been published yet.
                    _isUpdateAvailable.value = false
                    _updateStatus.value = UpdateStatus.UpToDate
                } else {
                    _updateStatus.value = UpdateStatus.Error("HTTP $responseCode")
                }
            } catch (e: Exception) {
                _updateStatus.value = UpdateStatus.Error(e.localizedMessage ?: "Network error")
            }
        }
    }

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

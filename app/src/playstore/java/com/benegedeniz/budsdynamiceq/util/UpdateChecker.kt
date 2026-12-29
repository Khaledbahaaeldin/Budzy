package com.benegedeniz.budsdynamiceq.util

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object UpdateChecker {
    /** The store this build comes from updates it. */
    const val CAN_CHECK = false

    sealed class UpdateStatus {
        object Idle : UpdateStatus()
        object Checking : UpdateStatus()
        data class Available(val latestVersion: String, val downloadUrl: String, val notes: String = "") : UpdateStatus()
        object UpToDate : UpdateStatus()
        data class Error(val message: String) : UpdateStatus()
    }

    private val _updateStatus = MutableStateFlow<UpdateStatus>(UpdateStatus.UpToDate)
    val updateStatus: StateFlow<UpdateStatus> = _updateStatus.asStateFlow()

    private val _isUpdateAvailable = MutableStateFlow(false)
    val isUpdateAvailable: StateFlow<Boolean> = _isUpdateAvailable.asStateFlow()

    /** The store tells about updates. */
    fun keepWatch(context: Context) = Unit

    fun checkForUpdates(currentVersion: String, scope: CoroutineScope) {
        // No-op for Play Store flavor. It's always up to date from the app's perspective.
        _updateStatus.value = UpdateStatus.UpToDate
        _isUpdateAvailable.value = false
    }
}

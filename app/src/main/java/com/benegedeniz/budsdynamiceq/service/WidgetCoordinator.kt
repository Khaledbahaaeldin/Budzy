package com.benegedeniz.budsdynamiceq.service

import android.content.Context
import android.util.Log
import androidx.glance.appwidget.updateAll
import com.benegedeniz.budsdynamiceq.bluetooth.BudsController
import com.benegedeniz.budsdynamiceq.ui.widget.BatteryWidget
import com.benegedeniz.budsdynamiceq.ui.widget.NoiseControlWidget
import com.benegedeniz.budsdynamiceq.ui.widget.outside
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** Wakes the widgets when something they show has changed. */
class WidgetCoordinator(private val context: Context, private val scope: CoroutineScope, private val budsController: BudsController) {
    fun start() {
        scope.launch {
            budsController.outside().collectLatest {
                delay(200L) // The batteries report one after the other.
                try {
                    NoiseControlWidget().updateAll(context)
                    BatteryWidget().updateAll(context)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e("WidgetCoordinator", "Failed to update widgets", e)
                }
            }
        }
    }
}

package com.rsps1008.daysmatter.alarm

import android.content.BroadcastReceiver
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

internal fun BroadcastReceiver.runInBackground(block: suspend () -> Unit) {
    val pending = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
        try {
            block()
        } catch (error: Exception) {
            Log.e("DayMatter", "Broadcast update failed", error)
        } finally {
            pending.finish()
        }
    }
}

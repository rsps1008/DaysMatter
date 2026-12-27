package com.rsps1008.daysmatter.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.rsps1008.daysmatter.data.DayMatterRepository
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(NotificationScheduler.EXTRA_EVENT_ID, -1L)
        if (id < 0L) return
        val day = intent.getLongExtra(NotificationScheduler.EXTRA_OCCURRENCE_DAY, Long.MIN_VALUE)
        runInBackground {
            DayMatterRepository.handleReminder(id, day.takeUnless { it == Long.MIN_VALUE })
        }
    }
}

package com.rsps1008.daysmatter.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.rsps1008.daysmatter.data.DayMatterRepository
import com.rsps1008.daysmatter.widget.DayMatterWidgetProvider
class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> runInBackground {
                DayMatterRepository.refreshReminders()
                DayMatterWidgetProvider.refreshToNearestAndUpdate(context.applicationContext)
            }
        }
    }
}

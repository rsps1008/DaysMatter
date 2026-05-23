package com.rsps1008.daysmatter

import android.app.Application
import com.rsps1008.daysmatter.alarm.NotificationScheduler
import com.rsps1008.daysmatter.data.DayMatterRepository
import com.rsps1008.daysmatter.widget.DayMatterWidgetProvider

class DayMatterApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        DayMatterRepository.initialize(this)
        NotificationScheduler.createChannel(this)
        DayMatterWidgetProvider.scheduleNextDailyRefresh(this)
    }
}

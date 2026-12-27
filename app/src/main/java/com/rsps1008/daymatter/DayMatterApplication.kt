package com.rsps1008.daysmatter

import android.app.Application
import com.rsps1008.daysmatter.alarm.NotificationScheduler
import com.rsps1008.daysmatter.data.DayMatterRepository

class DayMatterApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        DayMatterRepository.initialize(this)
        com.rsps1008.daysmatter.drive.DriveAutoBackupJob.initialize(this)
        NotificationScheduler.createChannel(this)
    }
}

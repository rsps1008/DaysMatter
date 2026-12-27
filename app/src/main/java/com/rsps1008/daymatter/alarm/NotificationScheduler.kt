package com.rsps1008.daysmatter.alarm

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.rsps1008.daysmatter.R
import com.rsps1008.daysmatter.data.CountdownLogic
import com.rsps1008.daysmatter.data.EventItem
import com.rsps1008.daysmatter.ui.UiText
import java.time.LocalDate
import java.time.ZonedDateTime

object NotificationScheduler {
    const val CHANNEL_ID = "daymatter_reminders"
    const val EXTRA_EVENT_ID = "extra_event_id"

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            UiText.reminderChannelName(),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = UiText.reminderChannelDescription()
        }
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }

    fun schedule(context: Context, event: EventItem, earliest: LocalDate = LocalDate.now()) {
        cancel(context, event.id)
        val next = CountdownLogic.nextReminder(event, ZonedDateTime.now(), earliest) ?: return
        val intent = pendingIntent(context, event.id, next.toLocalDate().toEpochDay(), PendingIntent.FLAG_UPDATE_CURRENT)
            ?: return
        context.getSystemService(AlarmManager::class.java)
            .setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.toInstant().toEpochMilli(), intent)
    }

    fun cancel(context: Context, eventId: Long) {
        val manager = context.getSystemService(AlarmManager::class.java)
        pendingIntent(context, eventId, null, PendingIntent.FLAG_NO_CREATE)?.let {
            manager.cancel(it)
            it.cancel()
        }
        // Cancel alarms created by versions that used only the integer request code.
        PendingIntent.getBroadcast(
            context, eventId.toInt(), Intent(context, ReminderReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )?.let {
            manager.cancel(it)
            it.cancel()
        }
    }

    fun postReminder(context: Context, event: EventItem, occurrence: LocalDate) {
        createChannel(context)
        val countdown = CountdownLogic.resolveCountdown(event, target = occurrence)
        val text = if (countdown.days == 0L) {
            UiText.reminderToday(event.title, event.category)
        } else {
            countdown.displayText
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(event.title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$text · ${countdown.subtitle}"))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        NotificationManagerCompat.from(context).notify(event.id.toString(), 0, notification)
    }

    const val EXTRA_OCCURRENCE_DAY = "extra_occurrence_day"

    private fun pendingIntent(context: Context, eventId: Long, day: Long?, flags: Int): PendingIntent? {
        val intent = Intent(context, ReminderReceiver::class.java)
            .setData(android.net.Uri.parse("daymatter://reminder/$eventId"))
            .putExtra(EXTRA_EVENT_ID, eventId)
        if (day != null) intent.putExtra(EXTRA_OCCURRENCE_DAY, day)
        return PendingIntent.getBroadcast(context, 0, intent, flags or PendingIntent.FLAG_IMMUTABLE)
    }
}

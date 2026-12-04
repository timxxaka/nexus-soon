package com.example.timxxaka

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

class ScheduleNotificationReceiver : BroadcastReceiver() {

    companion object {
        private const val CHANNEL_ID = "schedule_reminders"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra("title") ?: "Напоминание"
        val description = intent.getStringExtra("description")
            ?: "Начало через 10 минут"

        createChannel(context)

        if (
            Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val manager = context.getSystemService(
            Context.NOTIFICATION_SERVICE
        ) as NotificationManager

        val openIntent = Intent(
            context,
            MainActivity::class.java
        )

        val contentIntent = PendingIntent.getActivity(
            context,
            5000,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
        )

        val builder = if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
        ) {
            Notification.Builder(context, CHANNEL_ID)
        } else {
            Notification.Builder(context)
        }

        val notification = builder
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(description)
            .setStyle(
                Notification.BigTextStyle()
                    .bigText(description)
            )
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setPriority(Notification.PRIORITY_HIGH)
            .setCategory(Notification.CATEGORY_REMINDER)
            .setShowWhen(true)
            .build()

        val notificationId = intent.getStringExtra("key")
            ?.hashCode()
            ?.and(0x7fffffff)
            ?: System.currentTimeMillis().toInt()

        manager.notify(notificationId, notification)

        // Обновляем будущие напоминания.
        NotificationScheduler.rescheduleAll(context)
    }

    private fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val manager = context.getSystemService(
            Context.NOTIFICATION_SERVICE
        ) as NotificationManager

        val channel = NotificationChannel(
            CHANNEL_ID,
            "Расписание и события",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Напоминания о твоих событиях и дополнительных занятиях"
            enableVibration(true)
        }

        manager.createNotificationChannel(channel)
    }
}

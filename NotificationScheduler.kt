package com.example.timxxaka

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.DayOfWeek

object NotificationScheduler {

    private const val PREFS = "notification_schedule"
    private const val KEY_CODES = "scheduled_codes"

    private const val MINUTES_BEFORE = 10
    private const val DAYS_AHEAD = 30

    private data class ExtraLesson(
        val title: String,
        val startTime: String
    )

    private fun getExtraLessons(day: DayOfWeek): List<ExtraLesson> {
        return when (day) {
            DayOfWeek.MONDAY -> listOf(
                ExtraLesson("Доп. по обществознанию ОГЭ", "15:35")
            )

            DayOfWeek.TUESDAY -> listOf(
                ExtraLesson("Математика ВШЭ", "16:40"),
                ExtraLesson("Русский ВШЭ", "18:10")
            )

            DayOfWeek.WEDNESDAY -> listOf(
                ExtraLesson("Английский ВШЭ", "16:40"),
                ExtraLesson("Программирование ВШЭ", "18:10")
            )

            DayOfWeek.THURSDAY -> listOf(
                ExtraLesson("Вальс", "15:35")
            )

            else -> emptyList()
        }
    }

    fun rescheduleAll(context: Context) {
        val appContext = context.applicationContext

        cancelPreviousAlarms(appContext)

        val alarmManager =
            appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        val now = ZonedDateTime.now()
        val zone = now.zone
        val codes = mutableSetOf<String>()

        fun schedule(
            key: String,
            title: String,
            date: LocalDate,
            startTime: String,
            description: String
        ) {
            try {
                val start = ZonedDateTime.of(
                    date,
                    LocalTime.parse(startTime),
                    zone
                )

                val trigger = start.minusMinutes(
                    MINUTES_BEFORE.toLong()
                )

                if (!trigger.isAfter(now)) return

                val requestCode =
                    (key.hashCode() and 0x7fffffff).coerceAtLeast(1)

                val intent = Intent(
                    appContext,
                    ScheduleNotificationReceiver::class.java
                ).apply {
                    action = "com.example.timxxaka.SCHEDULE_NOTIFICATION"
                    putExtra("title", title)
                    putExtra("description", description)
                    putExtra("key", key)
                }

                val pendingIntent = PendingIntent.getBroadcast(
                    appContext,
                    requestCode,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or
                            PendingIntent.FLAG_IMMUTABLE
                )

                val triggerMillis =
                    trigger.toInstant().toEpochMilli()

                if (
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    alarmManager.canScheduleExactAlarms()
                ) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerMillis,
                        pendingIntent
                    )
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerMillis,
                        pendingIntent
                    )
                } else {
                    alarmManager.setExact(
                        AlarmManager.RTC_WAKEUP,
                        triggerMillis,
                        pendingIntent
                    )
                }

                codes.add(requestCode.toString())

            } catch (_: Exception) {
                // Некорректное событие пропускается.
            }
        }

        // 1. Обычные пользовательские события
        EventStorage.getEvents(appContext).forEach { event ->
            try {
                schedule(
                    key = "event_${event.id}",
                    title = event.title,
                    date = LocalDate.parse(event.date),
                    startTime = event.startTime,
                    description = "Начало через 10 минут · ${event.startTime}"
                )
            } catch (_: Exception) {
                // Некорректное событие пропускается.
            }
        }

        // 2. Постоянные пользовательские события
        for (offset in 0 until DAYS_AHEAD) {
            val date = now.toLocalDate().plusDays(offset.toLong())

            val recurringEvents =
                RecurringEventStorage.getEventsForDate(
                    appContext,
                    date.toString(),
                    date.dayOfWeek.value
                )

            recurringEvents.forEach { event ->
                schedule(
                    key = "recurring_${event.id}_$date",
                    title = event.title,
                    date = date,
                    startTime = event.startTime,
                    description = "Повторяющееся событие · Начало через 10 минут"
                )
            }
        }

        // 3. Дополнительные занятия
        for (offset in 0 until DAYS_AHEAD) {
            val date = now.toLocalDate().plusDays(offset.toLong())

            getExtraLessons(date.dayOfWeek).forEach { lesson ->
                schedule(
                    key = "extra_${date}_${lesson.startTime}_${lesson.title}",
                    title = lesson.title,
                    date = date,
                    startTime = lesson.startTime,
                    description = "Дополнительное занятие · Начало через 10 минут"
                )
            }
        }

        // Сохраняем идентификаторы всех созданных уведомлений
        appContext.getSharedPreferences(
            PREFS,
            Context.MODE_PRIVATE
        ).edit()
            .putStringSet(KEY_CODES, codes)
            .apply()
    }

    private fun cancelPreviousAlarms(context: Context) {
        val alarmManager =
            context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        val prefs = context.getSharedPreferences(
            PREFS,
            Context.MODE_PRIVATE
        )

        val codes = prefs.getStringSet(
            KEY_CODES,
            emptySet()
        ) ?: emptySet()

        codes.forEach { value ->
            val requestCode = value.toIntOrNull() ?: return@forEach

            val intent = Intent(
                context,
                ScheduleNotificationReceiver::class.java
            ).apply {
                action = "com.example.timxxaka.SCHEDULE_NOTIFICATION"
            }

            val pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_NO_CREATE or
                        PendingIntent.FLAG_IMMUTABLE
            )

            if (pendingIntent != null) {
                alarmManager.cancel(pendingIntent)
                pendingIntent.cancel()
            }
        }

        prefs.edit()
            .remove(KEY_CODES)
            .apply()
    }
}

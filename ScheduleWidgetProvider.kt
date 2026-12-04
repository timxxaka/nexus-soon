package com.example.timxxaka

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.widget.RemoteViews
import java.time.DayOfWeek
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

class ScheduleWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_REFRESH = "com.example.timxxaka.REFRESH_WIDGET"

        private const val BELL_OFFSET_SECONDS = 20

        private const val SIZE_COMPACT = 0
        private const val SIZE_STANDARD = 1
        private const val SIZE_EXTENDED = 2
    }

    enum class ItemType {
        LESSON,
        EVENT,
        BREAK
    }

    data class ScheduleItem(
        val title: String,
        val start: Int,
        val end: Int,
        val type: ItemType
    )

    /**
     * Совместимость со старым вызовом из MainActivity.
     * Временное пустое расписание: личные уроки больше не зашиты в код.
     * Позже подключим MainActivity напрямую к ScheduleStorage.
     */
    fun getLessons(day: DayOfWeek): List<ScheduleItem> {
        return emptyList()
    }

    /**
     * Получить уроки из локального хранилища пользователя.
     */
    fun getLessons(
        context: Context,
        day: DayOfWeek
    ): List<ScheduleItem> {

        return ScheduleStorage.getLessons(
            context,
            day.value
        ).map { lesson ->

            ScheduleItem(
                title = lesson.title,
                start = parseTime(lesson.startTime) ?: 0,
                end = parseTime(lesson.endTime) ?: 0,
                type = ItemType.LESSON
            )
        }
    }

    // =========================================================
    // ПЕРЕМЕНЫ
    // =========================================================

    fun addBreaks(
        lessons: List<ScheduleItem>
    ): List<ScheduleItem> {

        val sortedLessons = lessons.sortedBy { it.start }
        val result = mutableListOf<ScheduleItem>()

        for (i in sortedLessons.indices) {

            val current = sortedLessons[i]
            result.add(current)

            if (i < sortedLessons.lastIndex) {

                val next = sortedLessons[i + 1]
                val duration = next.start - current.end

                if (duration in 1..20) {
                    result.add(
                        ScheduleItem(
                            title = "Перемена",
                            start = current.end,
                            end = next.start,
                            type = ItemType.BREAK
                        )
                    )
                }
            }
        }

        return result
    }

    // =========================================================
    // ОБНОВЛЕНИЕ ВИДЖЕТА
    // =========================================================

    override fun onUpdate(
        context: Context,
        manager: AppWidgetManager,
        ids: IntArray
    ) {

        ids.forEach { id ->
            updateWidget(context, manager, id)
        }

        scheduleNextUpdate(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        manager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: android.os.Bundle
    ) {

        super.onAppWidgetOptionsChanged(
            context,
            manager,
            appWidgetId,
            newOptions
        )

        updateWidget(context, manager, appWidgetId)
    }

    override fun onReceive(
        context: Context,
        intent: Intent
    ) {

        super.onReceive(context, intent)

        if (intent.action == ACTION_REFRESH) {

            val manager = AppWidgetManager.getInstance(context)

            val ids = manager.getAppWidgetIds(
                ComponentName(
                    context,
                    ScheduleWidgetProvider::class.java
                )
            )

            ids.forEach { id ->
                updateWidget(context, manager, id)
            }

            scheduleNextUpdate(context)
        }
    }

    // =========================================================
    // ВЫБОР РАЗМЕРА
    // =========================================================

    private fun getWidgetSize(
        manager: AppWidgetManager,
        widgetId: Int
    ): Int {

        val options = manager.getAppWidgetOptions(widgetId)

        val width = options.getInt(
            AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,
            250
        )

        val height = options.getInt(
            AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,
            110
        )

        return when {

            width < 230 || height < 110 ->
                SIZE_COMPACT

            width >= 300 && height >= 180 ->
                SIZE_EXTENDED

            else ->
                SIZE_STANDARD
        }
    }

    private fun getLayoutForSize(size: Int): Int {

        return when (size) {

            SIZE_COMPACT ->
                R.layout.schedule_widget_compact

            SIZE_EXTENDED ->
                R.layout.schedule_widget_extended

            else ->
                R.layout.schedule_widget
        }
    }

    // =========================================================
    // ОСНОВНАЯ ЛОГИКА
    // =========================================================

    private fun updateWidget(
        context: Context,
        manager: AppWidgetManager,
        widgetId: Int
    ) {

        val size = getWidgetSize(manager, widgetId)
        val layout = getLayoutForSize(size)

        val isCompact = size == SIZE_COMPACT

        val views = RemoteViews(
            context.packageName,
            layout
        )

        val now = ZonedDateTime.now()
        val today = now.toLocalDate()

        val currentTime =
            now.hour * 60 + now.minute

        val currentSeconds =
            now.hour * 3600 +
            now.minute * 60 +
            now.second

        val formatter = DateTimeFormatter.ofPattern(
            "EEEE, d MMMM",
            Locale("ru")
        )

        views.setTextViewText(
            R.id.dayText,
            today.format(formatter).replaceFirstChar {
                it.uppercase()
            }
        )

        // -----------------------------------------------------
        // СОБИРАЕМ РАСПИСАНИЕ
        // -----------------------------------------------------

        val items = mutableListOf<ScheduleItem>()

        val lessons = getLessons(
            context,
            today.dayOfWeek
        )

        items.addAll(addBreaks(lessons))

        // Разовые события

        EventStorage.getEvents(context).forEach { event ->

            if (event.date == today.toString()) {

                val start = parseTime(event.startTime)
                val end = parseTime(event.endTime)

                if (
                    start != null &&
                    end != null &&
                    end > start
                ) {

                    items.add(
                        ScheduleItem(
                            title = event.title,
                            start = start,
                            end = end,
                            type = ItemType.EVENT
                        )
                    )
                }
            }
        }

        // Постоянные события

        RecurringEventStorage.getEventsForDate(
            context,
            today.toString(),
            today.dayOfWeek.value
        ).forEach { event ->

            val start = parseTime(event.startTime)
            val end = parseTime(event.endTime)

            if (
                start != null &&
                end != null &&
                end > start
            ) {

                items.add(
                    ScheduleItem(
                        title = event.title,
                        start = start,
                        end = end,
                        type = ItemType.EVENT
                    )
                )
            }
        }

        val sorted = items.sortedBy { it.start }

        // -----------------------------------------------------
        // ОПРЕДЕЛЯЕМ ТЕКУЩЕЕ ЗАНЯТИЕ
        // -----------------------------------------------------

        val activeEvent = sorted.firstOrNull {
            it.type == ItemType.EVENT &&
                currentTime >= it.start &&
                currentTime < it.end
        }

        val activeLesson = sorted.firstOrNull {
            it.type == ItemType.LESSON &&
                currentTime >= it.start &&
                currentTime < it.end
        }

        val activeBreak = sorted.firstOrNull {
            it.type == ItemType.BREAK &&
                currentTime >= it.start &&
                currentTime < it.end
        }

        val current =
            activeEvent ?: activeLesson ?: activeBreak

        val next = sorted.firstOrNull {
            it.start > currentTime &&
                it.type != ItemType.BREAK
        }

        // -----------------------------------------------------
        // ТЕКСТЫ И ТАЙМЕР
        // -----------------------------------------------------

        var countdownTargetSeconds: Int? = null
        var countdownLabel = ""

        when (current?.type) {

            ItemType.EVENT -> {

                views.setTextViewText(
                    R.id.liveText,
                    "ТВОЁ СОБЫТИЕ"
                )

                views.setTextViewText(
                    R.id.lessonText,
                    current.title
                )

                countdownTargetSeconds = current.end * 60
                countdownLabel = "До конца события"
            }

            ItemType.LESSON -> {

                views.setTextViewText(
                    R.id.liveText,
                    "СЕЙЧАС"
                )

                views.setTextViewText(
                    R.id.lessonText,
                    current.title
                )

                countdownTargetSeconds =
                    current.end * 60 - BELL_OFFSET_SECONDS

                countdownLabel = "До конца урока"
            }

            ItemType.BREAK -> {

                views.setTextViewText(
                    R.id.liveText,
                    "ПЕРЕМЕНА"
                )

                views.setTextViewText(
                    R.id.lessonText,
                    next?.title ?: "Отдыхай"
                )

                countdownTargetSeconds =
                    current.end * 60 - BELL_OFFSET_SECONDS

                countdownLabel = "До конца перемены"
            }

            else -> {

                if (next != null) {

                    views.setTextViewText(
                        R.id.liveText,
                        "ДАЛЕЕ"
                    )

                    views.setTextViewText(
                        R.id.lessonText,
                        next.title
                    )

                    countdownTargetSeconds =
                        next.start * 60 - BELL_OFFSET_SECONDS

                    countdownLabel = "До начала занятия"

                } else {

                    views.setTextViewText(
                        R.id.liveText,
                        "РАСПИСАНИЕ"
                    )

                    views.setTextViewText(
                        R.id.lessonText,
                        "На сегодня всё"
                    )
                }
            }
        }

        // -----------------------------------------------------
        // ТАЙМЕР
        // -----------------------------------------------------

        if (countdownTargetSeconds != null) {

            val remainingSeconds =
                (countdownTargetSeconds - currentSeconds)
                    .coerceAtLeast(0)

            val countdownBase =
                SystemClock.elapsedRealtime() +
                    remainingSeconds * 1000L

            views.setChronometer(
                R.id.clockText,
                countdownBase,
                "%s",
                true
            )

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                views.setChronometerCountDown(
                    R.id.clockText,
                    true
                )
            }

        } else {

            views.setTextViewText(
                R.id.clockText,
                "--:--:--"
            )
        }

        // -----------------------------------------------------
        // ДОПОЛНИТЕЛЬНЫЕ ЭЛЕМЕНТЫ
        // В COMPACT ИХ НЕТ
        // -----------------------------------------------------

        if (!isCompact) {

            val timerText = when {

                current?.type == ItemType.EVENT ->
                    "ОСТАЛОСЬ ДО КОНЦА"

                current?.type == ItemType.LESSON ->
                    "ОСТАЛОСЬ ДО КОНЦА"

                current?.type == ItemType.BREAK ->
                    "ДО СЛЕДУЮЩЕГО УРОКА"

                next != null ->
                    "ДО НАЧАЛА ЗАНЯТИЯ"

                else ->
                    "СВОБОДНОЕ ВРЕМЯ"
            }

            views.setTextViewText(
                R.id.timerText,
                timerText
            )

            // Прогресс

            if (current != null) {

                val duration = current.end - current.start
                val elapsed = currentTime - current.start

                val progress = if (duration > 0) {
                    (elapsed * 100 / duration).coerceIn(0, 100)
                } else {
                    0
                }

                views.setProgressBar(
                    R.id.progressBar,
                    100,
                    progress,
                    false
                )

            } else {

                views.setProgressBar(
                    R.id.progressBar,
                    100,
                    0,
                    false
                )
            }

            // Следующее занятие

            views.setTextViewText(
                R.id.nextText,
                if (next != null) {
                    "Следующее: ${next.title} · ${formatTime(next.start)}"
                } else {
                    countdownLabel.ifEmpty {
                        "Больше занятий нет"
                    }
                }
            )
        }

        manager.updateAppWidget(widgetId, views)
    }

    // =========================================================
    // ВРЕМЯ
    // =========================================================

    fun parseTime(value: String): Int? {

        return try {

            val parts = value.split(":")

            if (parts.size != 2) return null

            val hours = parts[0].toInt()
            val minutes = parts[1].toInt()

            if (hours !in 0..23 || minutes !in 0..59) {
                null
            } else {
                hours * 60 + minutes
            }

        } catch (_: Exception) {
            null
        }
    }

    private fun formatTime(minutes: Int): String {

        return String.format(
            Locale.US,
            "%02d:%02d",
            minutes / 60,
            minutes % 60
        )
    }

    // =========================================================
    // АВТООБНОВЛЕНИЕ
    // =========================================================

    private fun scheduleNextUpdate(context: Context) {

        val alarmManager =
            context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        val intent = Intent(
            context,
            ScheduleWidgetProvider::class.java
        ).apply {
            action = ACTION_REFRESH
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            1001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
        )

        alarmManager.setAndAllowWhileIdle(
            AlarmManager.ELAPSED_REALTIME,
            SystemClock.elapsedRealtime() + 60_000,
            pendingIntent
        )
    }
}

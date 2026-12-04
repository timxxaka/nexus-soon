package com.example.timxxaka

import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.time.LocalDate
import java.util.Locale

object RecurringEventManager {

    private val white = Color.rgb(234, 234, 234)
    private val muted = Color.rgb(155, 155, 160)
    private val glass = Color.rgb(43, 43, 47)
    private val accent = Color.rgb(218, 218, 218)

    private val dayNames = listOf(
        "Понедельник",
        "Вторник",
        "Среда",
        "Четверг",
        "Пятница",
        "Суббота",
        "Воскресенье"
    )

    fun show(
        activity: Activity,
        onChanged: () -> Unit,
        onAdd: () -> Unit
    ) {
        val events = RecurringEventStorage.getEvents(activity)

        val layout = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 18), dp(activity, 8),
                dp(activity, 18), dp(activity, 8))
        }

        if (events.isEmpty()) {
            layout.addView(text(
                activity,
                "Пока нет постоянных событий",
                15f,
                muted
            ))
        } else {
            events.sortedBy { it.startTime }.forEach { event ->

                val row = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(
                        dp(activity, 13),
                        dp(activity, 12),
                        dp(activity, 13),
                        dp(activity, 12)
                    )
                    background = background(glass, 16)
                }

                row.addView(text(
                    activity,
                    event.title,
                    15f,
                    white,
                    true
                ))

                val days = event.weekdays
                    .sorted()
                    .mapNotNull { dayNames.getOrNull(it - 1) }
                    .joinToString(", ")

                row.addView(text(
                    activity,
                    "$days · ${event.startTime}–${event.endTime}",
                    11f,
                    muted
                ))

                val dates = if (event.endDate.isNullOrBlank()) {
                    "С ${event.startDate} · без окончания"
                } else {
                    "${event.startDate} — ${event.endDate}"
                }

                row.addView(text(
                    activity,
                    dates,
                    10f,
                    muted
                ))

                val actions = LinearLayout(activity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.END
                }

                val edit = actionText(activity, "ИЗМЕНИТЬ")
                val delete = actionText(activity, "УДАЛИТЬ")

                edit.setOnClickListener {
                    editEvent(activity, event.id, onChanged)
                }

                delete.setOnClickListener {
                    AlertDialog.Builder(activity)
                        .setTitle("Удалить событие?")
                        .setMessage("«${event.title}» будет удалено из постоянного расписания.")
                        .setNegativeButton("Отмена", null)
                        .setPositiveButton("Удалить") { _, _ ->
                            RecurringEventStorage.deleteEvent(
                                activity,
                                event.id
                            )
                            onChanged()
                            show(activity, onChanged, onAdd)
                        }
                        .show()
                }

                actions.addView(edit)
                actions.addView(delete)

                row.addView(actions)

                val params = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                params.bottomMargin = dp(activity, 9)

                layout.addView(row, params)
            }
        }

        val scroll = ScrollView(activity).apply {
            addView(layout)
            isFillViewport = true
        }

        AlertDialog.Builder(activity)
            .setTitle("Постоянные события")
            .setView(scroll)
            .setNegativeButton("Закрыть", null)
            .setPositiveButton("＋ Добавить", null)
            .create()
            .also { dialog ->
                dialog.setOnShowListener {
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                        .setOnClickListener {
                            dialog.dismiss()
                            onAdd()
                        }
                }
                dialog.show()
            }
    }

    private fun editEvent(
        activity: Activity,
        eventId: Long,
        onChanged: () -> Unit
    ) {
        val event = RecurringEventStorage.getEvents(activity)
            .firstOrNull { it.id == eventId } ?: return

        val layout = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(
                dp(activity, 20),
                dp(activity, 8),
                dp(activity, 20),
                dp(activity, 8)
            )
        }

        val titleInput = EditText(activity).apply {
            setText(event.title)
            setTextColor(white)
            setHintTextColor(muted)
            hint = "Название события"
            textSize = 15f
            background = background(glass, 14)
            setPadding(
                dp(activity, 13),
                dp(activity, 10),
                dp(activity, 13),
                dp(activity, 10)
            )
        }

        layout.addView(titleInput)
        space(activity, layout, 14)

        layout.addView(text(
            activity,
            "ДНИ НЕДЕЛИ",
            10f,
            muted,
            true
        ))

        val checks = mutableListOf<CheckBox>()

        dayNames.forEachIndexed { index, day ->
            val check = CheckBox(activity).apply {
                text = day
                textSize = 13f
                setTextColor(white)
                buttonTintList =
                    android.content.res.ColorStateList.valueOf(accent)
                isChecked = index + 1 in event.weekdays
            }
            checks.add(check)
            layout.addView(check)
        }

        var startTime = event.startTime
        var endTime = event.endTime
        var startDate = LocalDate.parse(event.startDate)
        var endDate = event.endDate?.let { LocalDate.parse(it) }

        fun button(label: String, action: () -> Unit): TextView {
            return actionText(activity, label).apply {
                gravity = Gravity.CENTER
                setPadding(
                    dp(activity, 10),
                    dp(activity, 12),
                    dp(activity, 10),
                    dp(activity, 12)
                )
                setOnClickListener { action() }
            }
        }

        val startTimeButton = button("Начало: $startTime") {
            pickTime(activity, startTime) {
                startTime = it
                startTimeButtonText?.text = "Начало: $it"
            }
        }

        // Обновление надписей после выбора времени
        startTimeButtonText = startTimeButton

        val endTimeButton = button("Конец: $endTime") {
            pickTime(activity, endTime) {
                endTime = it
                endTimeButtonText?.text = "Конец: $it"
            }
        }
        endTimeButtonText = endTimeButton

        val startDateButton = button("Дата начала: $startDate") {
            pickDate(activity, startDate) {
                startDate = it
                startDateButtonText?.text = "Дата начала: $it"

                if (endDate != null && endDate!! < startDate) {
                    endDate = null
                    endDateButtonText?.text = "Дата окончания: без ограничений"
                }
            }
        }
        startDateButtonText = startDateButton

        val endDateButton = button(
            "Дата окончания: ${endDate ?: "без ограничений"}"
        ) {
            pickDate(activity, endDate ?: startDate) {
                if (it < startDate) {
                    Toast.makeText(
                        activity,
                        "Дата окончания раньше даты начала",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    endDate = it
                    endDateButtonText?.text = "Дата окончания: $it"
                }
            }
        }
        endDateButtonText = endDateButton

        val clearEndButton = button("Убрать дату окончания") {
            endDate = null
            endDateButton.text = "Дата окончания: без ограничений"
        }

        space(activity, layout, 10)
        layout.addView(startTimeButton)
        layout.addView(endTimeButton)
        layout.addView(startDateButton)
        layout.addView(endDateButton)
        layout.addView(clearEndButton)

        val scroll = ScrollView(activity).apply {
            addView(layout)
        }

        val dialog = AlertDialog.Builder(activity)
            .setTitle("Редактирование события")
            .setView(scroll)
            .setNegativeButton("Отмена", null)
            .setNeutralButton("Удалить", null)
            .setPositiveButton("Сохранить", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL)
                .setOnClickListener {
                    AlertDialog.Builder(activity)
                        .setTitle("Удалить событие?")
                        .setMessage(event.title)
                        .setNegativeButton("Отмена", null)
                        .setPositiveButton("Удалить") { _, _ ->
                            RecurringEventStorage.deleteEvent(
                                activity,
                                event.id
                            )
                            dialog.dismiss()
                            onChanged()
                            show(
                                activity,
                                onChanged
                            ) {
                                // Добавление выполняется через MainActivity
                            }
                        }
                        .show()
                }

            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener {
                    val title = titleInput.text.toString().trim()

                    if (title.isEmpty()) {
                        titleInput.error = "Введи название"
                        return@setOnClickListener
                    }

                    val weekdays = checks.mapIndexedNotNull { index, check ->
                        if (check.isChecked) index + 1 else null
                    }

                    if (weekdays.isEmpty()) {
                        Toast.makeText(
                            activity,
                            "Выбери хотя бы один день",
                            Toast.LENGTH_SHORT
                        ).show()
                        return@setOnClickListener
                    }

                    val start = parseTime(startTime)
                    val end = parseTime(endTime)

                    if (start == null || end == null || end <= start) {
                        Toast.makeText(
                            activity,
                            "Проверь время события",
                            Toast.LENGTH_SHORT
                        ).show()
                        return@setOnClickListener
                    }

                    if (endDate != null && endDate!! < startDate) {
                        Toast.makeText(
                            activity,
                            "Проверь даты события",
                            Toast.LENGTH_SHORT
                        ).show()
                        return@setOnClickListener
                    }

                    val updated = event.copy(
                        title = title,
                        weekdays = weekdays,
                        startTime = startTime,
                        endTime = endTime,
                        startDate = startDate.toString(),
                        endDate = endDate?.toString()
                    )

                    val all = RecurringEventStorage.getEvents(activity)
                    val index = all.indexOfFirst { it.id == event.id }

                    if (index >= 0) {
                        all[index] = updated
                        RecurringEventStorage.saveEvents(activity, all)
                    }

                    dialog.dismiss()
                    onChanged()
                }
        }

        dialog.show()
    }

    private var startTimeButtonText: TextView? = null
    private var endTimeButtonText: TextView? = null
    private var startDateButtonText: TextView? = null
    private var endDateButtonText: TextView? = null

    private fun pickDate(
        activity: Activity,
        current: LocalDate,
        callback: (LocalDate) -> Unit
    ) {
        DatePickerDialog(
            activity,
            { _, year, month, day ->
                callback(LocalDate.of(year, month + 1, day))
            },
            current.year,
            current.monthValue - 1,
            current.dayOfMonth
        ).show()
    }

    private fun pickTime(
        activity: Activity,
        current: String,
        callback: (String) -> Unit
    ) {
        val parts = current.split(":")
        TimePickerDialog(
            activity,
            { _, hour, minute ->
                callback(
                    String.format(Locale.US, "%02d:%02d", hour, minute)
                )
            },
            parts.getOrNull(0)?.toIntOrNull() ?: 15,
            parts.getOrNull(1)?.toIntOrNull() ?: 0,
            true
        ).show()
    }

    private fun parseTime(value: String): Int? {
        return try {
            val parts = value.split(":")
            if (parts.size != 2) return null
            val h = parts[0].toInt()
            val m = parts[1].toInt()
            if (h !in 0..23 || m !in 0..59) null else h * 60 + m
        } catch (_: Exception) {
            null
        }
    }

    private fun text(
        activity: Activity,
        value: String,
        size: Float,
        color: Int,
        bold: Boolean = false
    ) = TextView(activity).apply {
        text = value
        textSize = size
        setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun actionText(activity: Activity, value: String) =
        TextView(activity).apply {
            text = value
            textSize = 10f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(accent)
            setPadding(
                dp(activity, 10),
                dp(activity, 9),
                dp(activity, 10),
                dp(activity, 9)
            )
        }

    private fun space(
        activity: Activity,
        parent: LinearLayout,
        height: Int
    ) {
        parent.addView(
            View(activity),
            LinearLayout.LayoutParams(1, dp(activity, height))
        )
    }

    private fun background(color: Int, radius: Int) =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = radius.toFloat()
            setStroke(1, Color.argb(35, 255, 255, 255))
        }

    private fun dp(activity: Activity, value: Int) =
        (value * activity.resources.displayMetrics.density).toInt()
}

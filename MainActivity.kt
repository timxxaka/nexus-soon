package com.example.timxxaka

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Movie
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

class MainActivity : Activity() {

    companion object {
        private const val NOTIFICATION_PERMISSION_REQUEST = 101
        private const val EXTRA_APPWIDGET_ID =
            AppWidgetManager.EXTRA_APPWIDGET_ID
    }

    private val white = Color.rgb(234, 234, 234)
    private val muted = Color.rgb(155, 155, 160)
    private val bgColor = Color.rgb(23, 23, 25)
    private val glassColor = Color.rgb(43, 43, 47)
    private val accent = Color.rgb(218, 218, 218)

    private lateinit var mainContent: FrameLayout
    private lateinit var panelDim: View
    private lateinit var managementPanel: LinearLayout

    private var selectedDate: LocalDate = LocalDate.now()
    private var panelOpen = false

    private var touchStartX = 0f
    private var touchStartY = 0f

    private val interpolator = DecelerateInterpolator(1.6f)

    private val dayNames =
        listOf("ПН", "ВТ", "СР", "ЧТ", "ПТ", "СБ", "ВС")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = Color.rgb(17, 17, 19)
        window.navigationBarColor = Color.rgb(17, 17, 19)

        setContentView(R.layout.activity_main)

        mainContent = findViewById(R.id.mainContent)
        panelDim = findViewById(R.id.panelDim)
        managementPanel = findViewById(R.id.managementPanel)

        selectedDate = LocalDate.now()

        findViewById<Button>(R.id.addEventButton).apply {
            setOnClickListener {
                closePanel()
                showAddItemTypeDialog()
            }
            addPressEffect(this)
        }

        findViewById<Button>(R.id.recurringEventButton).apply {
            setOnClickListener {
                closePanel()
                showRecurringEventsDialog()
            }
            addPressEffect(this)
        }

        findViewById<Button>(R.id.cancelEventButton).apply {
            setOnClickListener {
                closePanel()
                showCancelEventsDialog()
            }
            addPressEffect(this)
        }

        findViewById<Button>(R.id.closePanelButton).apply {
            setOnClickListener { closePanel() }
            addPressEffect(this)
        }

        panelDim.setOnClickListener { closePanel() }

        addExtraPanelButtons()

        requestNotificationPermissionIfNeeded()
        NotificationScheduler.rescheduleAll(this)

        renderMainScreen()
    }

    // =========================================================
    // ДОПОЛНИТЕЛЬНЫЕ КНОПКИ ПАНЕЛИ
    // =========================================================

    private fun addExtraPanelButtons() {
        managementPanel.addView(
            createPanelButton("МОИ УРОКИ") {
                closePanel()
                showLessonsManager()
            }
        )

        managementPanel.addView(
            createPanelButton("МОИ ВИДЖЕТЫ") {
                closePanel()
                showMyWidgets()
            }
        )

        managementPanel.addView(
            createPanelButton("РАЗРАБОТКА") {
                closePanel()
                showDeveloperSection()
            }
        )
    }

    private fun createPanelButton(
        title: String,
        action: () -> Unit
    ): Button {
        return Button(this).apply {
            text = title
            textSize = 12f
            isAllCaps = false
            setTextColor(white)
            background = roundedBackground(glassColor, 14)
            minHeight = dp(48)
            setOnClickListener { action() }
            addPressEffect(this)
        }
    }

    // =========================================================
    // АНИМАЦИИ NEXUS
    // =========================================================

    private fun animateAppear(
        view: View,
        delay: Long = 0L,
        distanceDp: Float = 12f,
        duration: Long = 280L
    ) {
        view.animate().cancel()

        val distance =
            distanceDp * resources.displayMetrics.density

        view.alpha = 0f
        view.translationY = distance

        view.post {
            view.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(delay)
                .setDuration(duration)
                .setInterpolator(interpolator)
                .withEndAction {
                    view.alpha = 1f
                    view.translationY = 0f
                }
                .start()
        }
    }

    private fun addPressEffect(view: View) {
        view.setOnTouchListener { touchedView, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    touchedView.animate().cancel()
                    touchedView.animate()
                        .scaleX(0.97f)
                        .scaleY(0.97f)
                        .setDuration(80L)
                        .start()
                }

                MotionEvent.ACTION_UP,
                MotionEvent.ACTION_CANCEL -> {
                    touchedView.animate().cancel()
                    touchedView.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(150L)
                        .setInterpolator(interpolator)
                        .start()
                }
            }
            false
        }
    }

    // =========================================================
    // ГЛАВНЫЙ ЭКРАН
    // =========================================================

    private fun renderMainScreen() {
        mainContent.removeAllViews()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(24), dp(22), dp(18))
            setBackgroundColor(bgColor)
        }

        mainContent.addView(
            root,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val titleColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        titleColumn.addView(
            createText(
                "N E X U S",
                27f,
                white,
                Typeface.create("sans-serif-medium", Typeface.BOLD)
            )
        )

        titleColumn.addView(
            createText(
                "YOUR DAILY SYSTEM",
                10f,
                muted,
                Typeface.DEFAULT
            ).apply {
                letterSpacing = 0.18f
            }
        )

        header.addView(
            titleColumn,
            LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
            )
        )

        val calendarButton = createText(
            "CALENDAR",
            10f,
            white,
            Typeface.DEFAULT_BOLD
        ).apply {
            setPadding(dp(11), dp(9), dp(11), dp(9))
            background = roundedBackground(glassColor, 30)
            setOnClickListener {
                showDatePicker(selectedDate) {
                    selectedDate = it
                    renderMainScreen()
                }
            }
        }

        addPressEffect(calendarButton)
        header.addView(calendarButton)

        val todayButton = createText(
            "TODAY",
            10f,
            muted,
            Typeface.DEFAULT_BOLD
        ).apply {
            setPadding(dp(11), dp(9), dp(11), dp(9))
            background = roundedBackground(glassColor, 30)
            setOnClickListener {
                selectedDate = LocalDate.now()
                renderMainScreen()
            }
        }

        addPressEffect(todayButton)

        val todayParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        todayParams.marginStart = dp(7)
        header.addView(todayButton, todayParams)

        root.addView(header)
        animateAppear(header, distanceDp = 8f)

        addSpace(root, 30)

        val weekTitle = createText(
            "WEEK OVERVIEW",
            10f,
            muted,
            Typeface.DEFAULT_BOLD
        )
        root.addView(weekTitle)
        animateAppear(weekTitle, delay = 35L)

        addSpace(root, 8)

        val weekStart = mondayOf(selectedDate)
        val weekEnd = weekStart.plusDays(6)

        val weekRange = createText(
            formatWeekRange(weekStart, weekEnd),
            12f,
            white,
            Typeface.DEFAULT_BOLD
        )
        root.addView(weekRange)
        animateAppear(weekRange, delay = 55L)

        addSpace(root, 12)

        val weekNavigationRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val previousWeekButton = createWeekArrow("‹")
        previousWeekButton.setOnClickListener {
            selectedDate = selectedDate.minusWeeks(1)
            renderMainScreen()
        }
        addPressEffect(previousWeekButton)

        weekNavigationRow.addView(
            previousWeekButton,
            LinearLayout.LayoutParams(dp(32), dp(48))
        )

        val dayRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        for (index in 0..6) {
            val date = weekStart.plusDays(index.toLong())
            val isSelected = date == selectedDate
            val isToday = date == LocalDate.now()

            val dayView = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(2), dp(9), dp(2), dp(9))
                background = roundedBackground(
                    if (isSelected) accent else glassColor,
                    15
                )
                setOnClickListener {
                    selectedDate = date
                    renderMainScreen()
                }
            }

            addPressEffect(dayView)

            dayView.addView(
                createText(
                    dayNames[index],
                    9f,
                    if (isSelected) bgColor else muted,
                    Typeface.DEFAULT_BOLD
                )
            )

            dayView.addView(
                createText(
                    date.dayOfMonth.toString(),
                    15f,
                    if (isSelected) bgColor else white,
                    Typeface.DEFAULT_BOLD
                )
            )

            if (isToday) {
                val dot = View(this).apply {
                    background = roundedBackground(
                        if (isSelected) bgColor else accent,
                        20
                    )
                }

                val dotParams =
                    LinearLayout.LayoutParams(dp(4), dp(4))
                dotParams.topMargin = dp(4)
                dayView.addView(dot, dotParams)
            }

            val params =
                LinearLayout.LayoutParams(0, dp(64), 1f)
            params.marginStart = dp(2)
            params.marginEnd = dp(2)
            dayRow.addView(dayView, params)

            animateAppear(
                dayView,
                delay = 65L + index * 25L,
                distanceDp = 7f,
                duration = 230L
            )
        }

        weekNavigationRow.addView(
            dayRow,
            LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
            )
        )

        val nextWeekButton = createWeekArrow("›")
        nextWeekButton.setOnClickListener {
            selectedDate = selectedDate.plusWeeks(1)
            renderMainScreen()
        }
        addPressEffect(nextWeekButton)

        weekNavigationRow.addView(
            nextWeekButton,
            LinearLayout.LayoutParams(dp(32), dp(48))
        )

        root.addView(weekNavigationRow)
        addSpace(root, 28)

        val dateFormatter = DateTimeFormatter.ofPattern(
            "EEEE, d MMMM",
            Locale("ru")
        )

        val formattedDate = selectedDate
            .format(dateFormatter)
            .replaceFirstChar { it.uppercase() }

        val selectedDateTitle = createText(
            formattedDate,
            23f,
            white,
            Typeface.create("sans-serif-medium", Typeface.BOLD)
        )
        root.addView(selectedDateTitle)
        animateAppear(selectedDateTitle, delay = 80L)

        val dateSubtitle = createText(
            if (selectedDate == LocalDate.now()) {
                "РАСПИСАНИЕ НА СЕГОДНЯ"
            } else {
                "РАСПИСАНИЕ НА ВЫБРАННЫЙ ДЕНЬ"
            },
            9f,
            muted,
            Typeface.DEFAULT_BOLD
        )
        root.addView(dateSubtitle)
        animateAppear(dateSubtitle, delay = 100L)

        addSpace(root, 18)

        val scrollView = ScrollView(this).apply {
            isFillViewport = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }

        val scheduleColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val items = getItemsForDate(selectedDate)

        if (items.isEmpty()) {
            val freeCard = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(20), dp(35), dp(20), dp(35))
                background = roundedBackground(glassColor, 22)
            }

            freeCard.addView(
                createText("✦", 30f, white, Typeface.DEFAULT_BOLD)
            )
            addSpace(freeCard, 8)

            freeCard.addView(
                createText(
                    "Свободный день",
                    19f,
                    white,
                    Typeface.DEFAULT_BOLD
                )
            )

            freeCard.addView(
                createText(
                    "На этот день пока ничего не запланировано",
                    12f,
                    muted,
                    Typeface.DEFAULT
                )
            )

            scheduleColumn.addView(freeCard)
            animateAppear(freeCard, delay = 100L)
        } else {
            items.forEachIndexed { index, item ->
                val card = createScheduleCard(item, selectedDate)
                scheduleColumn.addView(card)

                animateAppear(
                    view = card,
                    delay = 100L + index * 45L,
                    distanceDp = 10f,
                    duration = 280L
                )

                addSpace(scheduleColumn, 9)
            }
        }

        scrollView.addView(scheduleColumn)

        root.addView(
            scrollView,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        val bottomRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(12), 0, 0)
        }

        val developerColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            isClickable = true
            isFocusable = true
            setOnClickListener { showDeveloperSection() }
        }

        developerColumn.addView(
            createText(
                "DEVELOPED BY TIMXXAKA",
                9f,
                white,
                Typeface.DEFAULT_BOLD
            )
        )

        developerColumn.addView(
            createText(
                "О приложении · помощь · FAQ",
                10f,
                muted,
                Typeface.DEFAULT
            ).apply {
                setPadding(0, dp(3), 0, 0)
            }
        )

        developerColumn.addView(
            createText(
                "NEXUS / DEVELOPMENT ↗",
                10f,
                accent,
                Typeface.DEFAULT_BOLD
            ).apply {
                setPadding(0, dp(3), 0, 0)
            }
        )

        addPressEffect(developerColumn)

        bottomRow.addView(
            developerColumn,
            LinearLayout.LayoutParams(0, dp(54), 1f)
        )

        val plusButton = TextView(this).apply {
            text = "+"
            textSize = 29f
            gravity = Gravity.CENTER
            setTextColor(bgColor)
            typeface = Typeface.create(
                "sans-serif-light",
                Typeface.NORMAL
            )
            background = roundedBackground(accent, 50)
            elevation = dp(8).toFloat()
            setOnClickListener { openPanel() }
        }

        addPressEffect(plusButton)

        bottomRow.addView(
            plusButton,
            LinearLayout.LayoutParams(dp(54), dp(54))
        )

        root.addView(bottomRow)
        animateAppear(bottomRow, delay = 120L, distanceDp = 7f)

        mainContent.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    touchStartX = event.x
                    touchStartY = event.y
                    true
                }

                MotionEvent.ACTION_UP -> {
                    val dx = event.x - touchStartX
                    val dy = event.y - touchStartY

                    if (
                        abs(dx) > dp(90) &&
                        abs(dx) > abs(dy) * 1.3f
                    ) {
                        if (dx < 0) {
                            selectedDate = selectedDate.plusWeeks(1)
                        } else {
                            selectedDate = selectedDate.minusWeeks(1)
                        }

                        renderMainScreen()
                        true
                    } else {
                        false
                    }
                }

                MotionEvent.ACTION_CANCEL -> false
                else -> false
            }
        }
    }

    // =========================================================
    // НЕДЕЛЬНАЯ НАВИГАЦИЯ
    // =========================================================

    private fun createWeekArrow(symbol: String): TextView {
        return createText(
            symbol,
            29f,
            white,
            Typeface.DEFAULT
        ).apply {
            gravity = Gravity.CENTER
            background = roundedBackground(glassColor, 13)
            isClickable = true
            isFocusable = true
        }
    }

    private fun formatWeekRange(
        start: LocalDate,
        end: LocalDate
    ): String {
        val locale = Locale("ru")

        return when {
            start.year != end.year -> {
                val first = start.format(
                    DateTimeFormatter.ofPattern(
                        "d MMMM yyyy",
                        locale
                    )
                )
                val last = end.format(
                    DateTimeFormatter.ofPattern(
                        "d MMMM yyyy",
                        locale
                    )
                )
                "$first — $last"
            }

            start.month != end.month -> {
                val first = start.format(
                    DateTimeFormatter.ofPattern(
                        "d MMMM",
                        locale
                    )
                )
                val last = end.format(
                    DateTimeFormatter.ofPattern(
                        "d MMMM yyyy",
                        locale
                    )
                )
                "$first — $last"
            }

            else -> {
                val last = end.format(
                    DateTimeFormatter.ofPattern(
                        "d MMMM yyyy",
                        locale
                    )
                )
                "${start.dayOfMonth}–$last"
            }
        }.replaceFirstChar { it.uppercase() }
    }

    // =========================================================
    // РАСПИСАНИЕ ИЗ ЛОКАЛЬНОГО ХРАНИЛИЩА
    // =========================================================

    private fun getItemsForDate(
        date: LocalDate
    ): List<ScheduleWidgetProvider.ScheduleItem> {
        val provider = ScheduleWidgetProvider()

        val lessons = ScheduleStorage.getLessons(
            this,
            date.dayOfWeek.value
        ).mapNotNull { lesson ->
            val start = provider.parseTime(lesson.startTime)
            val end = provider.parseTime(lesson.endTime)

            if (start == null || end == null || end <= start) {
                null
            } else {
                ScheduleWidgetProvider.ScheduleItem(
                    lesson.title,
                    start,
                    end,
                    ScheduleWidgetProvider.ItemType.LESSON
                )
            }
        }

        val result = provider.addBreaks(lessons).toMutableList()

        EventStorage.getEvents(this).forEach { event ->
            if (event.date == date.toString()) {
                val start = provider.parseTime(event.startTime)
                val end = provider.parseTime(event.endTime)

                if (start != null && end != null && end > start) {
                    result.add(
                        ScheduleWidgetProvider.ScheduleItem(
                            event.title,
                            start,
                            end,
                            ScheduleWidgetProvider.ItemType.EVENT
                        )
                    )
                }
            }
        }

        RecurringEventStorage.getEventsForDate(
            this,
            date.toString(),
            date.dayOfWeek.value
        ).forEach { event ->
            val start = provider.parseTime(event.startTime)
            val end = provider.parseTime(event.endTime)

            if (start != null && end != null && end > start) {
                result.add(
                    ScheduleWidgetProvider.ScheduleItem(
                        event.title,
                        start,
                        end,
                        ScheduleWidgetProvider.ItemType.EVENT
                    )
                )
            }
        }

        return result.sortedBy { it.start }
    }

    // =========================================================
    // КАРТОЧКИ РАСПИСАНИЯ
    // =========================================================

    private fun createScheduleCard(
        item: ScheduleWidgetProvider.ScheduleItem,
        date: LocalDate
    ): View {
        val now = Calendar.getInstance()

        val currentMinutes =
            now.get(Calendar.HOUR_OF_DAY) * 60 +
                now.get(Calendar.MINUTE)

        val isToday = date == LocalDate.now()
        val isCurrent = isToday &&
            currentMinutes >= item.start &&
            currentMinutes < item.end
        val isPast = isToday && currentMinutes >= item.end

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(15), dp(14), dp(15), dp(14))
            background = roundedBackground(
                if (isCurrent) Color.rgb(57, 57, 61) else glassColor,
                18
            )
        }

        val timeColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }

        timeColumn.addView(
            createText(
                formatTime(item.start),
                13f,
                if (isPast) muted else white,
                Typeface.DEFAULT_BOLD
            )
        )

        timeColumn.addView(
            createText(
                formatTime(item.end),
                11f,
                muted,
                Typeface.DEFAULT
            )
        )

        card.addView(
            timeColumn,
            LinearLayout.LayoutParams(
                dp(55),
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )

        val divider = View(this).apply {
            setBackgroundColor(
                if (isCurrent) accent else Color.rgb(75, 75, 79)
            )
        }

        val dividerParams =
            LinearLayout.LayoutParams(dp(2), dp(38))
        dividerParams.marginStart = dp(12)
        dividerParams.marginEnd = dp(13)
        card.addView(divider, dividerParams)

        val titleColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val label = when (item.type) {
            ScheduleWidgetProvider.ItemType.LESSON -> "УРОК"
            ScheduleWidgetProvider.ItemType.EVENT -> "СОБЫТИЕ"
            ScheduleWidgetProvider.ItemType.BREAK -> "ПЕРЕМЕНА"
        }

        titleColumn.addView(
            createText(
                label,
                9f,
                muted,
                Typeface.DEFAULT_BOLD
            )
        )

        titleColumn.addView(
            createText(
                item.title,
                14f,
                if (isPast) muted else white,
                Typeface.create(
                    "sans-serif-medium",
                    Typeface.NORMAL
                )
            )
        )

        card.addView(
            titleColumn,
            LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
            )
        )

        if (isCurrent) {
            val nowLabel = createText(
                "NOW",
                9f,
                bgColor,
                Typeface.DEFAULT_BOLD
            ).apply {
                setPadding(dp(8), dp(5), dp(8), dp(5))
                background = roundedBackground(accent, 20)
            }
            card.addView(nowLabel)
        }

        return card
    }

    // =========================================================
    // ВЫЕЗЖАЮЩАЯ ПАНЕЛЬ
    // =========================================================

    private fun openPanel() {
        if (panelOpen) return

        panelOpen = true
        panelDim.visibility = View.VISIBLE
        managementPanel.visibility = View.VISIBLE

        if (Build.VERSION.SDK_INT >= 31) {
            mainContent.setRenderEffect(
                RenderEffect.createBlurEffect(
                    16f,
                    16f,
                    Shader.TileMode.CLAMP
                )
            )
        }

        panelDim.alpha = 0f
        panelDim.animate()
            .alpha(1f)
            .setDuration(180)
            .setInterpolator(interpolator)
            .start()

        managementPanel.post {
            managementPanel.animate().cancel()
            managementPanel.translationY =
                managementPanel.height.toFloat()

            managementPanel.animate()
                .translationY(0f)
                .setDuration(280)
                .setInterpolator(interpolator)
                .start()
        }
    }

    private fun closePanel() {
        if (!panelOpen) return

        panelOpen = false

        managementPanel.animate()
            .translationY(managementPanel.height.toFloat())
            .setDuration(220)
            .setInterpolator(interpolator)
            .withEndAction {
                managementPanel.visibility = View.GONE
                managementPanel.translationY = 0f
            }
            .start()

        panelDim.animate()
            .alpha(0f)
            .setDuration(180)
            .withEndAction {
                panelDim.visibility = View.GONE
                panelDim.alpha = 1f
            }
            .start()

        if (Build.VERSION.SDK_INT >= 31) {
            mainContent.setRenderEffect(null)
        }
    }

    @Deprecated("Deprecated in Android")
    override fun onBackPressed() {
        if (panelOpen) {
            closePanel()
        } else {
            super.onBackPressed()
        }
    }

    // =========================================================
    // ВЫБОР ТИПА НОВОЙ ЗАПИСИ
    // =========================================================

    private fun showAddItemTypeDialog() {
        val types = arrayOf(
            "Урок",
            "Разовое событие",
            "Перемена"
        )

        AlertDialog.Builder(this)
            .setTitle("Что добавить?")
            .setItems(types) { _, which ->
                when (which) {
                    0 -> showAddLessonDialog()
                    1 -> showAddEventDialog()
                    2 -> showBreakInfo()
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun showBreakInfo() {
        AlertDialog.Builder(this)
            .setTitle("Перемены")
            .setMessage(
                "NEXUS автоматически формирует перемены между уроками, если между ними есть свободный промежуток. Отдельно создавать их не нужно."
            )
            .setPositiveButton("Понятно", null)
            .show()
    }

    // =========================================================
    // ДОБАВЛЕНИЕ И УПРАВЛЕНИЕ УРОКАМИ
    // =========================================================

    private fun showLessonsManager() {
        val lessons = ScheduleStorage.getAllLessons(this)
            .sortedWith(
                compareBy<StoredLesson> { it.weekday }
                    .thenBy { it.startTime }
            )

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(8), dp(18), dp(8))
        }

        val addButton = createDialogButton("+ Добавить урок").apply {
            setTextColor(bgColor)
            background = roundedBackground(accent, 14)
            setOnClickListener { showAddLessonDialog() }
        }

        layout.addView(addButton)
        addSpace(layout, 12)

        if (lessons.isEmpty()) {
            val empty = createText(
                "Твоё расписание пока пустое.\nДобавь первый урок — он сохранится на этом устройстве.",
                13f,
                muted,
                Typeface.DEFAULT
            )
            empty.gravity = Gravity.CENTER
            empty.setPadding(dp(12), dp(24), dp(12), dp(24))
            layout.addView(empty)
        } else {
            lessons.forEach { lesson ->
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(14), dp(12), dp(14), dp(12))
                    background = roundedBackground(glassColor, 16)
                }

                card.addView(
                    createText(
                        lesson.title,
                        15f,
                        white,
                        Typeface.DEFAULT_BOLD
                    )
                )

                addSpace(card, 5)

                card.addView(
                    createText(
                        "${weekdayLabels()[lesson.weekday - 1]} · ${lesson.startTime}–${lesson.endTime}",
                        12f,
                        muted,
                        Typeface.DEFAULT
                    )
                )

                addSpace(card, 9)

                val actions = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                }

                val edit = createDialogButton("Изменить")
                edit.setOnClickListener {
                    showEditLessonDialog(lesson)
                }

                val delete = createDialogButton("Удалить")
                delete.setTextColor(Color.rgb(255, 135, 135))
                delete.setOnClickListener {
                    confirmDeleteLesson(lesson)
                }

                actions.addView(
                    edit,
                    LinearLayout.LayoutParams(0, dp(43), 1f)
                )

                actions.addView(
                    View(this),
                    LinearLayout.LayoutParams(dp(8), 1)
                )

                actions.addView(
                    delete,
                    LinearLayout.LayoutParams(0, dp(43), 1f)
                )

                card.addView(actions)
                layout.addView(card)
                addSpace(layout, 9)
            }
        }

        val scroll = ScrollView(this).apply {
            addView(layout)
        }

        AlertDialog.Builder(this)
            .setTitle("Мои уроки")
            .setView(scroll)
            .setNegativeButton("Закрыть", null)
            .show()
    }

    private fun showAddLessonDialog() {
        showLessonEditor(null)
    }

    private fun showEditLessonDialog(lesson: StoredLesson) {
        showLessonEditor(lesson)
    }

    private fun showLessonEditor(existing: StoredLesson?) {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(8))
        }

        val titleInput = EditText(this).apply {
            hint = "Название урока"
            setTextColor(white)
            setHintTextColor(muted)
            textSize = 15f
            background = roundedBackground(glassColor, 14)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            if (existing != null) setText(existing.title)
        }

        var weekday = existing?.weekday ?: 1
        var startTime = existing?.startTime ?: "09:00"
        var endTime = existing?.endTime ?: "09:45"

        val dayButton = createDialogButton(
            "День: ${weekdayLabels()[weekday - 1]}"
        )

        dayButton.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("День недели")
                .setSingleChoiceItems(
                    arrayOf(
                        "Понедельник",
                        "Вторник",
                        "Среда",
                        "Четверг",
                        "Пятница",
                        "Суббота",
                        "Воскресенье"
                    ),
                    weekday - 1
                ) { dialog, selected ->
                    weekday = selected + 1
                    dayButton.text =
                        "День: ${weekdayLabels()[weekday - 1]}"
                    dialog.dismiss()
                }
                .setNegativeButton("Отмена", null)
                .show()
        }

        val startButton =
            createDialogButton("Начало: $startTime")
        val endButton =
            createDialogButton("Конец: $endTime")

        startButton.setOnClickListener {
            showTimePicker(startTime) {
                startTime = it
                startButton.text = "Начало: $startTime"
            }
        }

        endButton.setOnClickListener {
            showTimePicker(endTime) {
                endTime = it
                endButton.text = "Конец: $endTime"
            }
        }

        layout.addView(titleInput)
        addSpace(layout, 10)
        layout.addView(dayButton)
        addSpace(layout, 8)
        layout.addView(startButton)
        addSpace(layout, 8)
        layout.addView(endButton)

        val dialog = AlertDialog.Builder(this)
            .setTitle(
                if (existing == null) {
                    "Новый урок"
                } else {
                    "Редактировать урок"
                }
            )
            .setView(layout)
            .setNegativeButton("Отмена", null)
            .setPositiveButton(
                if (existing == null) "Добавить" else "Сохранить",
                null
            )
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener {
                    val title =
                        titleInput.text.toString().trim()

                    if (title.isBlank()) {
                        titleInput.error = "Введи название"
                        return@setOnClickListener
                    }

                    val start = parseTime(startTime)
                    val end = parseTime(endTime)

                    if (
                        start == null ||
                        end == null ||
                        end <= start
                    ) {
                        Toast.makeText(
                            this,
                            "Проверь время урока",
                            Toast.LENGTH_SHORT
                        ).show()
                        return@setOnClickListener
                    }

                    val lesson = StoredLesson(
                        id = existing?.id
                            ?: java.util.UUID.randomUUID().toString(),
                        title = title,
                        weekday = weekday,
                        startTime = startTime,
                        endTime = endTime
                    )

                    if (existing == null) {
                        ScheduleStorage.addLesson(this, lesson)
                    } else {
                        ScheduleStorage.updateLesson(this, lesson)
                    }

                    updateWidget()
                    dialog.dismiss()
                    renderMainScreen()

                    Toast.makeText(
                        this,
                        if (existing == null) {
                            "Урок добавлен"
                        } else {
                            "Урок изменён"
                        },
                        Toast.LENGTH_SHORT
                    ).show()

                    showLessonsManager()
                }
        }

        dialog.show()
    }

    private fun confirmDeleteLesson(lesson: StoredLesson) {
        AlertDialog.Builder(this)
            .setTitle("Удалить урок?")
            .setMessage(
                "«${lesson.title}» будет удалён из расписания."
            )
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Удалить") { _, _ ->
                ScheduleStorage.deleteLesson(this, lesson.id)
                updateWidget()
                renderMainScreen()

                Toast.makeText(
                    this,
                    "Урок удалён",
                    Toast.LENGTH_SHORT
                ).show()

                showLessonsManager()
            }
            .show()
    }

    // =========================================================
    // МОИ ВИДЖЕТЫ
    // =========================================================

    private fun showMyWidgets() {
        val manager = AppWidgetManager.getInstance(this)
        val provider = ComponentName(
            this,
            ScheduleWidgetProvider::class.java
        )

        val widgetIds = manager.getAppWidgetIds(provider)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(8), dp(18), dp(8))
        }

        layout.addView(
            createText(
                "Добавляй несколько виджетов NEXUS на главный экран и настраивай каждый отдельно.",
                13f,
                muted,
                Typeface.DEFAULT
            )
        )

        addSpace(layout, 14)

        val addButton =
            createDialogButton("+ Добавить виджет").apply {
                setTextColor(bgColor)
                background = roundedBackground(accent, 14)
                setOnClickListener { requestAddWidget() }
            }

        layout.addView(addButton)
        addSpace(layout, 16)

        layout.addView(
            createText(
                "УСТАНОВЛЕННЫЕ ВИДЖЕТЫ",
                10f,
                muted,
                Typeface.DEFAULT_BOLD
            )
        )

        addSpace(layout, 8)

        if (widgetIds.isEmpty()) {
            layout.addView(
                createText(
                    "Пока нет добавленных виджетов.\nНажми «Добавить виджет», чтобы разместить NEXUS на рабочем столе.",
                    13f,
                    muted,
                    Typeface.DEFAULT
                ).apply {
                    setPadding(0, dp(12), 0, dp(12))
                }
            )
        } else {
            widgetIds.forEach { widgetId ->
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(13), dp(12), dp(13), dp(12))
                    background = roundedBackground(glassColor, 15)
                }

                card.addView(
                    createText(
                        "NEXUS Widget #$widgetId",
                        14f,
                        white,
                        Typeface.DEFAULT_BOLD
                    )
                )

                addSpace(card, 8)

                val configure = createDialogButton("Настроить")
                configure.setOnClickListener {
                    openWidgetConfiguration(widgetId)
                }

                card.addView(configure)
                layout.addView(card)
                addSpace(layout, 8)
            }
        }

        val scroll = ScrollView(this).apply {
            addView(layout)
        }

        AlertDialog.Builder(this)
            .setTitle("Мои виджеты")
            .setView(scroll)
            .setNegativeButton("Закрыть", null)
            .show()
    }

    private fun requestAddWidget() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            Toast.makeText(
                this,
                "Добавление виджета через приложение требует Android 8.0 или новее",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        val manager = AppWidgetManager.getInstance(this)

        if (!manager.isRequestPinAppWidgetSupported) {
            Toast.makeText(
                this,
                "Твой лаунчер не поддерживает добавление виджетов из приложения. Добавь NEXUS через меню виджетов рабочего стола.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        val provider = ComponentName(
            this,
            ScheduleWidgetProvider::class.java
        )

        val accepted = manager.requestPinAppWidget(
            provider,
            null,
            null
        )

        if (!accepted) {
            Toast.makeText(
   
package com.example.timxxaka

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Movie
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

class MainActivity : Activity() {

    companion object {
        private const val NOTIFICATION_PERMISSION_REQUEST = 101
        private const val EXTRA_APPWIDGET_ID =
            AppWidgetManager.EXTRA_APPWIDGET_ID
    }

    private val white = Color.rgb(234, 234, 234)
    private val muted = Color.rgb(155, 155, 160)
    private val bgColor = Color.rgb(23, 23, 25)
    private val glassColor = Color.rgb(43, 43, 47)
    private val accent = Color.rgb(218, 218, 218)

    private lateinit var mainContent: FrameLayout
    private lateinit var panelDim: View
    private lateinit var managementPanel: LinearLayout

    private var selectedDate: LocalDate = LocalDate.now()
    private var panelOpen = false

    private var touchStartX = 0f
    private var touchStartY = 0f

    private val interpolator = DecelerateInterpolator(1.6f)

    private val dayNames =
        listOf("ПН", "ВТ", "СР", "ЧТ", "ПТ", "СБ", "ВС")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = Color.rgb(17, 17, 19)
        window.navigationBarColor = Color.rgb(17, 17, 19)

        setContentView(R.layout.activity_main)

        mainContent = findViewById(R.id.mainContent)
        panelDim = findViewById(R.id.panelDim)
        managementPanel = findViewById(R.id.managementPanel)

        selectedDate = LocalDate.now()

        findViewById<Button>(R.id.addEventButton).apply {
            setOnClickListener {
                closePanel()
                showAddItemTypeDialog()
            }
            addPressEffect(this)
        }

        findViewById<Button>(R.id.recurringEventButton).apply {
            setOnClickListener {
                closePanel()
                showRecurringEventsDialog()
            }
            addPressEffect(this)
        }

        findViewById<Button>(R.id.cancelEventButton).apply {
            setOnClickListener {
                closePanel()
                showCancelEventsDialog()
            }
            addPressEffect(this)
        }

        findViewById<Button>(R.id.closePanelButton).apply {
            setOnClickListener { closePanel() }
            addPressEffect(this)
        }

        panelDim.setOnClickListener { closePanel() }

        addExtraPanelButtons()

        requestNotificationPermissionIfNeeded()
        NotificationScheduler.rescheduleAll(this)

        renderMainScreen()
    }

    // =========================================================
    // ДОПОЛНИТЕЛЬНЫЕ КНОПКИ ПАНЕЛИ
    // =========================================================

    private fun addExtraPanelButtons() {
        managementPanel.addView(
            createPanelButton("МОИ УРОКИ") {
                closePanel()
                showLessonsManager()
            }
        )

        managementPanel.addView(
            createPanelButton("МОИ ВИДЖЕТЫ") {
                closePanel()
                showMyWidgets()
            }
        )

        managementPanel.addView(
            createPanelButton("РАЗРАБОТКА") {
                closePanel()
                showDeveloperSection()
            }
        )
    }

    private fun createPanelButton(
        title: String,
        action: () -> Unit
    ): Button {
        return Button(this).apply {
            text = title
            textSize = 12f
            isAllCaps = false
            setTextColor(white)
            background = roundedBackground(glassColor, 14)
            minHeight = dp(48)
            setOnClickListener { action() }
            addPressEffect(this)
        }
    }

    // =========================================================
    // АНИМАЦИИ NEXUS
    // =========================================================

    private fun animateAppear(
        view: View,
        delay: Long = 0L,
        distanceDp: Float = 12f,
        duration: Long = 280L
    ) {
        view.animate().cancel()

        val distance =
            distanceDp * resources.displayMetrics.density

        view.alpha = 0f
        view.translationY = distance

        view.post {
            view.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(delay)
                .setDuration(duration)
                .setInterpolator(interpolator)
                .withEndAction {
                    view.alpha = 1f
                    view.translationY = 0f
                }
                .start()
        }
    }

    private fun addPressEffect(view: View) {
        view.setOnTouchListener { touchedView, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    touchedView.animate().cancel()
                    touchedView.animate()
                        .scaleX(0.97f)
                        .scaleY(0.97f)
                        .setDuration(80L)
                        .start()
                }

                MotionEvent.ACTION_UP,
                MotionEvent.ACTION_CANCEL -> {
                    touchedView.animate().cancel()
                    touchedView.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(150L)
                        .setInterpolator(interpolator)
                        .start()
                }
            }
            false
        }
    }

    // =========================================================
    // ГЛАВНЫЙ ЭКРАН
    // =========================================================

    private fun renderMainScreen() {
        mainContent.removeAllViews()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(24), dp(22), dp(18))
            setBackgroundColor(bgColor)
        }

        mainContent.addView(
            root,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val titleColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        titleColumn.addView(
            createText(
                "N E X U S",
                27f,
                white,
                Typeface.create("sans-serif-medium", Typeface.BOLD)
            )
        )

        titleColumn.addView(
            createText(
                "YOUR DAILY SYSTEM",
                10f,
                muted,
                Typeface.DEFAULT
            ).apply {
                letterSpacing = 0.18f
            }
        )

        header.addView(
            titleColumn,
            LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
            )
        )

        val calendarButton = createText(
            "CALENDAR",
            10f,
            white,
            Typeface.DEFAULT_BOLD
        ).apply {
            setPadding(dp(11), dp(9), dp(11), dp(9))
            background = roundedBackground(glassColor, 30)
            setOnClickListener {
                showDatePicker(selectedDate) {
                    selectedDate = it
                    renderMainScreen()
                }
            }
        }

        addPressEffect(calendarButton)
        header.addView(calendarButton)

        val todayButton = createText(
            "TODAY",
            10f,
            muted,
            Typeface.DEFAULT_BOLD
        ).apply {
            setPadding(dp(11), dp(9), dp(11), dp(9))
            background = roundedBackground(glassColor, 30)
            setOnClickListener {
                selectedDate = LocalDate.now()
                renderMainScreen()
            }
        }

        addPressEffect(todayButton)

        val todayParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        todayParams.marginStart = dp(7)
        header.addView(todayButton, todayParams)

        root.addView(header)
        animateAppear(header, distanceDp = 8f)

        addSpace(root, 30)

        val weekTitle = createText(
            "WEEK OVERVIEW",
            10f,
            muted,
            Typeface.DEFAULT_BOLD
        )
        root.addView(weekTitle)
        animateAppear(weekTitle, delay = 35L)

        addSpace(root, 8)

        val weekStart = mondayOf(selectedDate)
        val weekEnd = weekStart.plusDays(6)

        val weekRange = createText(
            formatWeekRange(weekStart, weekEnd),
            12f,
            white,
            Typeface.DEFAULT_BOLD
        )
        root.addView(weekRange)
        animateAppear(weekRange, delay = 55L)

        addSpace(root, 12)

        val weekNavigationRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val previousWeekButton = createWeekArrow("‹")
        previousWeekButton.setOnClickListener {
            selectedDate = selectedDate.minusWeeks(1)
            renderMainScreen()
        }
        addPressEffect(previousWeekButton)

        weekNavigationRow.addView(
            previousWeekButton,
            LinearLayout.LayoutParams(dp(32), dp(48))
        )

        val dayRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        for (index in 0..6) {
            val date = weekStart.plusDays(index.toLong())
            val isSelected = date == selectedDate
            val isToday = date == LocalDate.now()

            val dayView = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(2), dp(9), dp(2), dp(9))
                background = roundedBackground(
                    if (isSelected) accent else glassColor,
                    15
                )
                setOnClickListener {
                    selectedDate = date
                    renderMainScreen()
                }
            }

            addPressEffect(dayView)

            dayView.addView(
                createText(
                    dayNames[index],
                    9f,
                    if (isSelected) bgColor else muted,
                    Typeface.DEFAULT_BOLD
                )
            )

            dayView.addView(
                createText(
                    date.dayOfMonth.toString(),
                    15f,
                    if (isSelected) bgColor else white,
                    Typeface.DEFAULT_BOLD
                )
            )

            if (isToday) {
                val dot = View(this).apply {
                    background = roundedBackground(
                        if (isSelected) bgColor else accent,
                        20
                    )
                }

                val dotParams =
                    LinearLayout.LayoutParams(dp(4), dp(4))
                dotParams.topMargin = dp(4)
                dayView.addView(dot, dotParams)
            }

            val params =
                LinearLayout.LayoutParams(0, dp(64), 1f)
            params.marginStart = dp(2)
            params.marginEnd = dp(2)
            dayRow.addView(dayView, params)

            animateAppear(
                dayView,
                delay = 65L + index * 25L,
                distanceDp = 7f,
                duration = 230L
            )
        }

        weekNavigationRow.addView(
            dayRow,
            LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
            )
        )

        val nextWeekButton = createWeekArrow("›")
        nextWeekButton.setOnClickListener {
            selectedDate = selectedDate.plusWeeks(1)
            renderMainScreen()
        }
        addPressEffect(nextWeekButton)

        weekNavigationRow.addView(
            nextWeekButton,
            LinearLayout.LayoutParams(dp(32), dp(48))
        )

        root.addView(weekNavigationRow)
        addSpace(root, 28)

        val dateFormatter = DateTimeFormatter.ofPattern(
            "EEEE, d MMMM",
            Locale("ru")
        )

        val formattedDate = selectedDate
            .format(dateFormatter)
            .replaceFirstChar { it.uppercase() }

        val selectedDateTitle = createText(
            formattedDate,
            23f,
            white,
            Typeface.create("sans-serif-medium", Typeface.BOLD)
        )
        root.addView(selectedDateTitle)
        animateAppear(selectedDateTitle, delay = 80L)

        val dateSubtitle = createText(
            if (selectedDate == LocalDate.now()) {
                "РАСПИСАНИЕ НА СЕГОДНЯ"
            } else {
                "РАСПИСАНИЕ НА ВЫБРАННЫЙ ДЕНЬ"
            },
            9f,
            muted,
            Typeface.DEFAULT_BOLD
        )
        root.addView(dateSubtitle)
        animateAppear(dateSubtitle, delay = 100L)

        addSpace(root, 18)

        val scrollView = ScrollView(this).apply {
            isFillViewport = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }

        val scheduleColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val items = getItemsForDate(selectedDate)

        if (items.isEmpty()) {
            val freeCard = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(20), dp(35), dp(20), dp(35))
                background = roundedBackground(glassColor, 22)
            }

            freeCard.addView(
                createText("✦", 30f, white, Typeface.DEFAULT_BOLD)
            )
            addSpace(freeCard, 8)

            freeCard.addView(
                createText(
                    "Свободный день",
                    19f,
                    white,
                    Typeface.DEFAULT_BOLD
                )
            )

            freeCard.addView(
                createText(
                    "На этот день пока ничего не запланировано",
                    12f,
                    muted,
                    Typeface.DEFAULT
                )
            )

            scheduleColumn.addView(freeCard)
            animateAppear(freeCard, delay = 100L)
        } else {
            items.forEachIndexed { index, item ->
                val card = createScheduleCard(item, selectedDate)
                scheduleColumn.addView(card)

                animateAppear(
                    view = card,
                    delay = 100L + index * 45L,
                    distanceDp = 10f,
                    duration = 280L
                )

                addSpace(scheduleColumn, 9)
            }
        }

        scrollView.addView(scheduleColumn)

        root.addView(
            scrollView,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        val bottomRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(12), 0, 0)
        }

        val developerColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            isClickable = true
            isFocusable = true
            setOnClickListener { showDeveloperSection() }
        }

        developerColumn.addView(
            createText(
                "DEVELOPED BY TIMXXAKA",
                9f,
                white,
                Typeface.DEFAULT_BOLD
            )
        )

        developerColumn.addView(
            createText(
                "О приложении · помощь · FAQ",
                10f,
                muted,
                Typeface.DEFAULT
            ).apply {
                setPadding(0, dp(3), 0, 0)
            }
        )

        developerColumn.addView(
            createText(
                "NEXUS / DEVELOPMENT ↗",
                10f,
                accent,
                Typeface.DEFAULT_BOLD
            ).apply {
                setPadding(0, dp(3), 0, 0)
            }
        )

        addPressEffect(developerColumn)

        bottomRow.addView(
            developerColumn,
            LinearLayout.LayoutParams(0, dp(54), 1f)
        )

        val plusButton = TextView(this).apply {
            text = "+"
            textSize = 29f
            gravity = Gravity.CENTER
            setTextColor(bgColor)
            typeface = Typeface.create(
                "sans-serif-light",
                Typeface.NORMAL
            )
            background = roundedBackground(accent, 50)
            elevation = dp(8).toFloat()
            setOnClickListener { openPanel() }
        }

        addPressEffect(plusButton)

        bottomRow.addView(
            plusButton,
            LinearLayout.LayoutParams(dp(54), dp(54))
        )

        root.addView(bottomRow)
        animateAppear(bottomRow, delay = 120L, distanceDp = 7f)

        mainContent.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    touchStartX = event.x
                    touchStartY = event.y
                    true
                }

                MotionEvent.ACTION_UP -> {
                    val dx = event.x - touchStartX
                    val dy = event.y - touchStartY

                    if (
                        abs(dx) > dp(90) &&
                        abs(dx) > abs(dy) * 1.3f
                    ) {
                        if (dx < 0) {
                            selectedDate = selectedDate.plusWeeks(1)
                        } else {
                            selectedDate = selectedDate.minusWeeks(1)
                        }

                        renderMainScreen()
                        true
                    } else {
                        false
                    }
                }

                MotionEvent.ACTION_CANCEL -> false
                else -> false
            }
        }
    }

    // =========================================================
    // НЕДЕЛЬНАЯ НАВИГАЦИЯ
    // =========================================================

    private fun createWeekArrow(symbol: String): TextView {
        return createText(
            symbol,
            29f,
            white,
            Typeface.DEFAULT
        ).apply {
            gravity = Gravity.CENTER
            background = roundedBackground(glassColor, 13)
            isClickable = true
            isFocusable = true
        }
    }

    private fun formatWeekRange(
        start: LocalDate,
        end: LocalDate
    ): String {
        val locale = Locale("ru")

        return when {
            start.year != end.year -> {
                val first = start.format(
                    DateTimeFormatter.ofPattern(
                        "d MMMM yyyy",
                        locale
                    )
                )
                val last = end.format(
                    DateTimeFormatter.ofPattern(
                        "d MMMM yyyy",
                        locale
                    )
                )
                "$first — $last"
            }

            start.month != end.month -> {
                val first = start.format(
                    DateTimeFormatter.ofPattern(
                        "d MMMM",
                        locale
                    )
                )
                val last = end.format(
                    DateTimeFormatter.ofPattern(
                        "d MMMM yyyy",
                        locale
                    )
                )
                "$first — $last"
            }

            else -> {
                val last = end.format(
                    DateTimeFormatter.ofPattern(
                        "d MMMM yyyy",
                        locale
                    )
                )
                "${start.dayOfMonth}–$last"
            }
        }.replaceFirstChar { it.uppercase() }
    }

    // =========================================================
    // РАСПИСАНИЕ ИЗ ЛОКАЛЬНОГО ХРАНИЛИЩА
    // =========================================================

    private fun getItemsForDate(
        date: LocalDate
    ): List<ScheduleWidgetProvider.ScheduleItem> {
        val provider = ScheduleWidgetProvider()

        val lessons = ScheduleStorage.getLessons(
            this,
            date.dayOfWeek.value
        ).mapNotNull { lesson ->
            val start = provider.parseTime(lesson.startTime)
            val end = provider.parseTime(lesson.endTime)

            if (start == null || end == null || end <= start) {
                null
            } else {
                ScheduleWidgetProvider.ScheduleItem(
                    lesson.title,
                    start,
                    end,
                    ScheduleWidgetProvider.ItemType.LESSON
                )
            }
        }

        val result = provider.addBreaks(lessons).toMutableList()

        EventStorage.getEvents(this).forEach { event ->
            if (event.date == date.toString()) {
                val start = provider.parseTime(event.startTime)
                val end = provider.parseTime(event.endTime)

                if (start != null && end != null && end > start) {
                    result.add(
                        ScheduleWidgetProvider.ScheduleItem(
                            event.title,
                            start,
                            end,
                            ScheduleWidgetProvider.ItemType.EVENT
                        )
                    )
                }
            }
        }

        RecurringEventStorage.getEventsForDate(
            this,
            date.toString(),
            date.dayOfWeek.value
        ).forEach { event ->
            val start = provider.parseTime(event.startTime)
            val end = provider.parseTime(event.endTime)

            if (start != null && end != null && end > start) {
                result.add(
                    ScheduleWidgetProvider.ScheduleItem(
                        event.title,
                        start,
                        end,
                        ScheduleWidgetProvider.ItemType.EVENT
                    )
                )
            }
        }

        return result.sortedBy { it.start }
    }

    // =========================================================
    // КАРТОЧКИ РАСПИСАНИЯ
    // =========================================================

    private fun createScheduleCard(
        item: ScheduleWidgetProvider.ScheduleItem,
        date: LocalDate
    ): View {
        val now = Calendar.getInstance()

        val currentMinutes =
            now.get(Calendar.HOUR_OF_DAY) * 60 +
                now.get(Calendar.MINUTE)

        val isToday = date == LocalDate.now()
        val isCurrent = isToday &&
            currentMinutes >= item.start &&
            currentMinutes < item.end
        val isPast = isToday && currentMinutes >= item.end

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(15), dp(14), dp(15), dp(14))
            background = roundedBackground(
                if (isCurrent) Color.rgb(57, 57, 61) else glassColor,
                18
            )
        }

        val timeColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }

        timeColumn.addView(
            createText(
                formatTime(item.start),
                13f,
                if (isPast) muted else white,
                Typeface.DEFAULT_BOLD
            )
        )

        timeColumn.addView(
            createText(
                formatTime(item.end),
                11f,
                muted,
                Typeface.DEFAULT
            )
        )

        card.addView(
            timeColumn,
            LinearLayout.LayoutParams(
                dp(55),
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )

        val divider = View(this).apply {
            setBackgroundColor(
                if (isCurrent) accent else Color.rgb(75, 75, 79)
            )
        }

        val dividerParams =
            LinearLayout.LayoutParams(dp(2), dp(38))
        dividerParams.marginStart = dp(12)
        dividerParams.marginEnd = dp(13)
        card.addView(divider, dividerParams)

        val titleColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val label = when (item.type) {
            ScheduleWidgetProvider.ItemType.LESSON -> "УРОК"
            ScheduleWidgetProvider.ItemType.EVENT -> "СОБЫТИЕ"
            ScheduleWidgetProvider.ItemType.BREAK -> "ПЕРЕМЕНА"
        }

        titleColumn.addView(
            createText(
                label,
                9f,
                muted,
                Typeface.DEFAULT_BOLD
            )
        )

        titleColumn.addView(
            createText(
                item.title,
                14f,
                if (isPast) muted else white,
                Typeface.create(
                    "sans-serif-medium",
                    Typeface.NORMAL
                )
            )
        )

        card.addView(
            titleColumn,
            LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
            )
        )

        if (isCurrent) {
            val nowLabel = createText(
                "NOW",
                9f,
                bgColor,
                Typeface.DEFAULT_BOLD
            ).apply {
                setPadding(dp(8), dp(5), dp(8), dp(5))
                background = roundedBackground(accent, 20)
            }
            card.addView(nowLabel)
        }

        return card
    }

    // =========================================================
    // ВЫЕЗЖАЮЩАЯ ПАНЕЛЬ
    // =========================================================

    private fun openPanel() {
        if (panelOpen) return

        panelOpen = true
        panelDim.visibility = View.VISIBLE
        managementPanel.visibility = View.VISIBLE

        if (Build.VERSION.SDK_INT >= 31) {
            mainContent.setRenderEffect(
                RenderEffect.createBlurEffect(
                    16f,
                    16f,
                    Shader.TileMode.CLAMP
                )
            )
        }

        panelDim.alpha = 0f
        panelDim.animate()
            .alpha(1f)
            .setDuration(180)
            .setInterpolator(interpolator)
            .start()

        managementPanel.post {
            managementPanel.animate().cancel()
            managementPanel.translationY =
                managementPanel.height.toFloat()

            managementPanel.animate()
                .translationY(0f)
                .setDuration(280)
                .setInterpolator(interpolator)
                .start()
        }
    }

    private fun closePanel() {
        if (!panelOpen) return

        panelOpen = false

        managementPanel.animate()
            .translationY(managementPanel.height.toFloat())
            .setDuration(220)
            .setInterpolator(interpolator)
            .withEndAction {
                managementPanel.visibility = View.GONE
                managementPanel.translationY = 0f
            }
            .start()

        panelDim.animate()
            .alpha(0f)
            .setDuration(180)
            .withEndAction {
                panelDim.visibility = View.GONE
                panelDim.alpha = 1f
            }
            .start()

        if (Build.VERSION.SDK_INT >= 31) {
            mainContent.setRenderEffect(null)
        }
    }

    @Deprecated("Deprecated in Android")
    override fun onBackPressed() {
        if (panelOpen) {
            closePanel()
        } else {
            super.onBackPressed()
        }
    }

    // =========================================================
    // ВЫБОР ТИПА НОВОЙ ЗАПИСИ
    // =========================================================

    private fun showAddItemTypeDialog() {
        val types = arrayOf(
            "Урок",
            "Разовое событие",
            "Перемена"
        )

        AlertDialog.Builder(this)
            .setTitle("Что добавить?")
            .setItems(types) { _, which ->
                when (which) {
                    0 -> showAddLessonDialog()
                    1 -> showAddEventDialog()
                    2 -> showBreakInfo()
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun showBreakInfo() {
        AlertDialog.Builder(this)
            .setTitle("Перемены")
            .setMessage(
                "NEXUS автоматически формирует перемены между уроками, если между ними есть свободный промежуток. Отдельно создавать их не нужно."
            )
            .setPositiveButton("Понятно", null)
            .show()
    }

    // =========================================================
    // ДОБАВЛЕНИЕ И УПРАВЛЕНИЕ УРОКАМИ
    // =========================================================

    private fun showLessonsManager() {
        val lessons = ScheduleStorage.getAllLessons(this)
            .sortedWith(
                compareBy<StoredLesson> { it.weekday }
                    .thenBy { it.startTime }
            )

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(8), dp(18), dp(8))
        }

        val addButton = createDialogButton("+ Добавить урок").apply {
            setTextColor(bgColor)
            background = roundedBackground(accent, 14)
            setOnClickListener { showAddLessonDialog() }
        }

        layout.addView(addButton)
        addSpace(layout, 12)

        if (lessons.isEmpty()) {
            val empty = createText(
                "Твоё расписание пока пустое.\nДобавь первый урок — он сохранится на этом устройстве.",
                13f,
                muted,
                Typeface.DEFAULT
            )
            empty.gravity = Gravity.CENTER
            empty.setPadding(dp(12), dp(24), dp(12), dp(24))
            layout.addView(empty)
        } else {
            lessons.forEach { lesson ->
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(14), dp(12), dp(14), dp(12))
                    background = roundedBackground(glassColor, 16)
                }

                card.addView(
                    createText(
                        lesson.title,
                        15f,
                        white,
                        Typeface.DEFAULT_BOLD
                    )
                )

                addSpace(card, 5)

                card.addView(
                    createText(
                        "${weekdayLabels()[lesson.weekday - 1]} · ${lesson.startTime}–${lesson.endTime}",
                        12f,
                        muted,
                        Typeface.DEFAULT
                    )
                )

                addSpace(card, 9)

                val actions = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                }

                val edit = createDialogButton("Изменить")
                edit.setOnClickListener {
                    showEditLessonDialog(lesson)
                }

                val delete = createDialogButton("Удалить")
                delete.setTextColor(Color.rgb(255, 135, 135))
                delete.setOnClickListener {
                    confirmDeleteLesson(lesson)
                }

                actions.addView(
                    edit,
                    LinearLayout.LayoutParams(0, dp(43), 1f)
                )

                actions.addView(
                    View(this),
                    LinearLayout.LayoutParams(dp(8), 1)
                )

                actions.addView(
                    delete,
                    LinearLayout.LayoutParams(0, dp(43), 1f)
                )

                card.addView(actions)
                layout.addView(card)
                addSpace(layout, 9)
            }
        }

        val scroll = ScrollView(this).apply {
            addView(layout)
        }

        AlertDialog.Builder(this)
            .setTitle("Мои уроки")
            .setView(scroll)
            .setNegativeButton("Закрыть", null)
            .show()
    }

    private fun showAddLessonDialog() {
        showLessonEditor(null)
    }

    private fun showEditLessonDialog(lesson: StoredLesson) {
        showLessonEditor(lesson)
    }

    private fun showLessonEditor(existing: StoredLesson?) {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(8))
        }

        val titleInput = EditText(this).apply {
            hint = "Название урока"
            setTextColor(white)
            setHintTextColor(muted)
            textSize = 15f
            background = roundedBackground(glassColor, 14)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            if (existing != null) setText(existing.title)
        }

        var weekday = existing?.weekday ?: 1
        var startTime = existing?.startTime ?: "09:00"
        var endTime = existing?.endTime ?: "09:45"

        val dayButton = createDialogButton(
            "День: ${weekdayLabels()[weekday - 1]}"
        )

        dayButton.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("День недели")
                .setSingleChoiceItems(
                    arrayOf(
                        "Понедельник",
                        "Вторник",
                        "Среда",
                        "Четверг",
                        "Пятница",
                        "Суббота",
                        "Воскресенье"
                    ),
                    weekday - 1
                ) { dialog, selected ->
                    weekday = selected + 1
                    dayButton.text =
                        "День: ${weekdayLabels()[weekday - 1]}"
                    dialog.dismiss()
                }
                .setNegativeButton("Отмена", null)
                .show()
        }

        val startButton =
            createDialogButton("Начало: $startTime")
        val endButton =
            createDialogButton("Конец: $endTime")

        startButton.setOnClickListener {
            showTimePicker(startTime) {
                startTime = it
                startButton.text = "Начало: $startTime"
            }
        }

        endButton.setOnClickListener {
            showTimePicker(endTime) {
                endTime = it
                endButton.text = "Конец: $endTime"
            }
        }

        layout.addView(titleInput)
        addSpace(layout, 10)
        layout.addView(dayButton)
        addSpace(layout, 8)
        layout.addView(startButton)
        addSpace(layout, 8)
        layout.addView(endButton)

        val dialog = AlertDialog.Builder(this)
            .setTitle(
                if (existing == null) {
                    "Новый урок"
                } else {
                    "Редактировать урок"
                }
            )
            .setView(layout)
            .setNegativeButton("Отмена", null)
            .setPositiveButton(
                if (existing == null) "Добавить" else "Сохранить",
                null
            )
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener {
                    val title =
                        titleInput.text.toString().trim()

                    if (title.isBlank()) {
                        titleInput.error = "Введи название"
                        return@setOnClickListener
                    }

                    val start = parseTime(startTime)
                    val end = parseTime(endTime)

                    if (
                        start == null ||
                        end == null ||
                        end <= start
                    ) {
                        Toast.makeText(
                            this,
                            "Проверь время урока",
                            Toast.LENGTH_SHORT
                        ).show()
                        return@setOnClickListener
                    }

                    val lesson = StoredLesson(
                        id = existing?.id
                            ?: java.util.UUID.randomUUID().toString(),
                        title = title,
                        weekday = weekday,
                        startTime = startTime,
                        endTime = endTime
                    )

                    if (existing == null) {
                        ScheduleStorage.addLesson(this, lesson)
                    } else {
                        ScheduleStorage.updateLesson(this, lesson)
                    }

                    updateWidget()
                    dialog.dismiss()
                    renderMainScreen()

                    Toast.makeText(
                        this,
                        if (existing == null) {
                            "Урок добавлен"
                        } else {
                            "Урок изменён"
                        },
                        Toast.LENGTH_SHORT
                    ).show()

                    showLessonsManager()
                }
        }

        dialog.show()
    }

    private fun confirmDeleteLesson(lesson: StoredLesson) {
        AlertDialog.Builder(this)
            .setTitle("Удалить урок?")
            .setMessage(
                "«${lesson.title}» будет удалён из расписания."
            )
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Удалить") { _, _ ->
                ScheduleStorage.deleteLesson(this, lesson.id)
                updateWidget()
                renderMainScreen()

                Toast.makeText(
                    this,
                    "Урок удалён",
                    Toast.LENGTH_SHORT
                ).show()

                showLessonsManager()
            }
            .show()
    }

    // =========================================================
    // МОИ ВИДЖЕТЫ
    // =========================================================

    private fun showMyWidgets() {
        val manager = AppWidgetManager.getInstance(this)
        val provider = ComponentName(
            this,
            ScheduleWidgetProvider::class.java
        )

        val widgetIds = manager.getAppWidgetIds(provider)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(8), dp(18), dp(8))
        }

        layout.addView(
            createText(
                "Добавляй несколько виджетов NEXUS на главный экран и настраивай каждый отдельно.",
                13f,
                muted,
                Typeface.DEFAULT
            )
        )

        addSpace(layout, 14)

        val addButton =
            createDialogButton("+ Добавить виджет").apply {
                setTextColor(bgColor)
                background = roundedBackground(accent, 14)
                setOnClickListener { requestAddWidget() }
            }

        layout.addView(addButton)
        addSpace(layout, 16)

        layout.addView(
            createText(
                "УСТАНОВЛЕННЫЕ ВИДЖЕТЫ",
                10f,
                muted,
                Typeface.DEFAULT_BOLD
            )
        )

        addSpace(layout, 8)

        if (widgetIds.isEmpty()) {
            layout.addView(
                createText(
                    "Пока нет добавленных виджетов.\nНажми «Добавить виджет», чтобы разместить NEXUS на рабочем столе.",
                    13f,
                    muted,
                    Typeface.DEFAULT
                ).apply {
                    setPadding(0, dp(12), 0, dp(12))
                }
            )
        } else {
            widgetIds.forEach { widgetId ->
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(13), dp(12), dp(13), dp(12))
                    background = roundedBackground(glassColor, 15)
                }

                card.addView(
                    createText(
                        "NEXUS Widget #$widgetId",
                        14f,
                        white,
                        Typeface.DEFAULT_BOLD
                    )
                )

                addSpace(card, 8)

                val configure = createDialogButton("Настроить")
                configure.setOnClickListener {
                    openWidgetConfiguration(widgetId)
                }

                card.addView(configure)
                layout.addView(card)
                addSpace(layout, 8)
            }
        }

        val scroll = ScrollView(this).apply {
            addView(layout)
        }

        AlertDialog.Builder(this)
            .setTitle("Мои виджеты")
            .setView(scroll)
            .setNegativeButton("Закрыть", null)
            .show()
    }

    private fun requestAddWidget() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            Toast.makeText(
                this,
                "Добавление виджета через приложение требует Android 8.0 или новее",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        val manager = AppWidgetManager.getInstance(this)

        if (!manager.isRequestPinAppWidgetSupported) {
            Toast.makeText(
                this,
                "Твой лаунчер не поддерживает добавление виджетов из приложения. Добавь NEXUS через меню виджетов рабочего стола.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        val provider = ComponentName(
            this,
            ScheduleWidgetProvider::class.java
        )

        val accepted = manager.requestPinAppWidget(
            provider,
            null,
            null
        )

        if (!accepted) {
            Toast.makeText(
                this,
                "Не удалось отправить запрос на добавление виджета",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun openWidgetConfiguration(widgetId: Int) {
        val intent = Intent(
            this,
            WidgetConfigActivity::class.java
        ).apply {
            putExtra(EXTRA_APPWIDGET_ID, widgetId)
        }

        try {
            startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(
                this,
                "Не удалось открыть настройки виджета",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    // =========================================================
    // РАЗРАБОТКА / О ПРИЛОЖЕНИИ
    // =========================================================

    private fun showDeveloperSection() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(12))
        }

        val author = createText(
            "DEVELOPED BY TIMXXAKA",
            17f,
            white,
            Typeface.DEFAULT_BOLD
        ).apply {
            gravity = Gravity.CENTER
        }

        layout.addView(author)
        addSpace(layout, 8)

        val subtitle = createText(
            "NEXUS — YOUR DAILY SYSTEM",
            10f,
            muted,
            Typeface.DEFAULT_BOLD
        ).apply {
            gravity = Gravity.CENTER
        }

        layout.addView(subtitle)
        addSpace(layout, 18)

        val mascotCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = roundedBackground(glassColor, 20)
        }

        val mascotView = NexusGifView(this)

        mascotCard.addView(
            mascotView,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(150)
            )
        )

        addSpace(mascotCard, 8)

        mascotCard.addView(
            createText(
                "NEXUS MASCOT",
                10f,
                muted,
                Typeface.DEFAULT_BOLD
            ).apply {
                gravity = Gravity.CENTER
                letterSpacing = 0.15f
            }
        )

        layout.addView(mascotCard)
        addSpace(layout, 18)

        layout.addView(
            createText(
                "О ПРОЕКТЕ",
                10f,
                muted,
                Typeface.DEFAULT_BOLD
            )
        )

        addSpace(layout, 6)

        layout.addView(
            createText(
                "NEXUS — персональная система расписания. Уроки, события и настройки виджетов хранятся локально на устройстве.",
                13f,
                white,
                Typeface.DEFAULT
            )
        )

        addSpace(layout, 16)

        layout.addView(
            createText(
                "ВОЗМОЖНОСТИ",
                10f,
                muted,
                Typeface.DEFAULT_BOLD
            )
        )

        addSpace(layout, 6)

        layout.addView(
            createText(
                "• Персональное расписание\n" +
                    "• Календарь и навигация по неделям\n" +
                    "• Разовые и повторяющиеся события\n" +
                    "• Виджеты разных размеров\n" +
                    "• Напоминания о разовых событиях\n" +
                    "• Локальное хранение данных\n" +
                    "• Резервное копирование и восстановление",
                13f,
                white,
                Typeface.DEFAULT
            )
        )

        addSpace(layout, 16)

        val faqButton =
            createDialogButton("FAQ / Частые вопросы")
        faqButton.setOnClickListener {
            showFaq()
        }

        val guideButton =
            createDialogButton("Как пользоваться NEXUS")
        guideButton.setOnClickListener {
            showGuide()
        }

        val backupButton =
            createDialogButton("Резервное копирование")
        backupButton.setOnClickListener {
            try {
                startActivity(
                    Intent(
                        this,
                        NexusBackupActivity::class.java
                    )
                )
            } catch (_: Exception) {
                Toast.makeText(
                    this,
                    "Не удалось открыть резервное копирование",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        // Новая кнопка документов
        val legalButton =
            createDialogButton("Документы NEXUS")
        legalButton.setOnClickListener {
            showLegalDocuments()
        }

        val contactButton =
            createDialogButton("Связаться с разработчиком")
        contactButton.setOnClickListener {
            openDeveloperTelegram()
        }

        layout.addView(faqButton)
        addSpace(layout, 7)

        layout.addView(guideButton)
        addSpace(layout, 7)

        layout.addView(backupButton)
        addSpace(layout, 7)

        layout.addView(legalButton)
        addSpace(layout, 7)

        layout.addView(contactButton)

        addSpace(layout, 14)

        layout.addView(
            createText(
                "Автор проекта: TIMXXAKA\nВерсия: Development build",
                10f,
                muted,
                Typeface.DEFAULT
            )
        )

        val scroll = ScrollView(this).apply {
            addView(layout)
        }

        AlertDialog.Builder(this)
            .setTitle("Разработка")
            .setView(scroll)
            .setPositiveButton("Закрыть", null)
            .show()
    }

    // =========================================================
    // ДОКУМЕНТЫ NEXUS
    // =========================================================

    private fun showLegalDocuments() {
        val documents = arrayOf(
            "Политика конфиденциальности",
            "Условия использования"
        )

        AlertDialog.Builder(this)
            .setTitle("Документы NEXUS")
            .setItems(documents) { _, which ->
                when (which) {
                    0 -> showLegalDocument(
                        "Политика конфиденциальности",
                        privacyPolicyText()
                    )

                    1 -> showLegalDocument(
                        "Условия использования",
                        termsOfUseText()
                    )
                }
            }
            .setNegativeButton("Закрыть", null)
            .show()
    }

    private fun showLegalDocument(
        title: String,
        content: String
    ) {
        val textView = createText(
            content,
            13f,
            white,
            Typeface.DEFAULT
        ).apply {
            setPadding(
                dp(18),
                dp(16),
                dp(18),
                dp(16)
            )
            setTextIsSelectable(true)
            setLineSpacing(dp(3).toFloat(), 1f)
        }

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(
                textView,
                ScrollView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
        }

        AlertDialog.Builder(this)
            .setTitle(title)
            .setView(scroll)
            .setPositiveButton("Понятно", null)
            .show()
    }

    private fun privacyPolicyText(): String {
        return """
            ПОЛИТИКА КОНФИДЕНЦИАЛЬНОСТИ NEXUS

            Дата редакции: 4 декабря 2026 года

            1. ОБЩАЯ ИНФОРМАЦИЯ

            NEXUS — персональное приложение для создания и просмотра расписания, планирования событий и использования виджетов.

            Разработчик проекта: TIMXXAKA.

            Эта политика объясняет, какие данные могут использоваться приложением и как пользователь может ими управлять.

            2. КАКИЕ ДАННЫЕ ИСПОЛЬЗУЮТСЯ

            Пользователь самостоятельно может вводить в приложение:
            • названия уроков;
            • дни недели и время занятий;
            • названия событий;
            • даты и время событий;
            • настройки виджетов.

            Не рекомендуется вводить в расписание пароли, платёжные данные, адреса проживания, медицинские сведения и другую конфиденциальную информацию.

            3. ХРАНЕНИЕ ДАННЫХ

            Согласно текущей архитектуре проекта, расписание, события и настройки приложения предназначены для локального хранения на устройстве пользователя.

            Перед публикацией приложения необходимо дополнительно проверить все используемые библиотеки, разрешения, сетевые обращения и сторонние компоненты, чтобы подтвердить фактический состав собираемых данных.

            4. УВЕДОМЛЕНИЯ

            NEXUS может использовать системные уведомления Android для напоминаний о событиях.

            Пользователь может управлять разрешением на уведомления в настройках Android. Если разрешение не предоставлено, уведомления могут не отображаться.

            5. РЕЗЕРВНЫЕ КОПИИ

            Если пользователь создаёт резервную копию, её файл может находиться вне внутреннего хранилища приложения.

            Безопасность такой копии зависит от места её сохранения и настроек устройства или выбранного пользователем сервиса.

            Пользователь самостоятельно отвечает за сохранность экспортированных файлов.

            6. УДАЛЕНИЕ ДАННЫХ

            Данные приложения могут быть удалены средствами Android при очистке данных приложения или его удалении.

            Резервные копии, сохранённые отдельно от приложения, автоматически при этом не удаляются. Их необходимо удалить самостоятельно.

            7. ИЗМЕНЕНИЕ ПОЛИТИКИ

            Политика может обновляться при изменении функций NEXUS, способов хранения данных или требований законодательства.

            Актуальная редакция должна предоставляться пользователю вместе с соответствующей версией приложения.

            8. КОНТАКТЫ

            По вопросам работы приложения и конфиденциальности можно связаться с разработчиком:

            Telegram: https://t.me/timxxaka

            Разработчик: TIMXXAKA

            ---
            Этот текст является информационным шаблоном проекта. Перед публичным выпуском его необходимо сверить с фактическим поведением приложения и применимыми требованиями законодательства.
        """.trimIndent()
    }

    private fun termsOfUseText(): String {
        return """
            УСЛОВИЯ ИСПОЛЬЗОВАНИЯ NEXUS

            Дата редакции: 4 декабря 2026 года

            1. ОБЩИЕ ПОЛОЖЕНИЯ

            NEXUS — приложение для персонального планирования расписания, создания событий, просмотра календаря и использования виджетов.

            Разработчик проекта: TIMXXAKA.

            Используя приложение, пользователь подтверждает, что ознакомился с настоящими условиями.

            2. НАЗНАЧЕНИЕ ПРИЛОЖЕНИЯ

            NEXUS предназначен для организации личного расписания.

            Приложение не является официальным источником расписания учебного заведения, работодателя или другой организации.

            Пользователь должен самостоятельно проверять правильность введённых дат, времени и названий событий.

            3. УВЕДОМЛЕНИЯ

            Работа уведомлений зависит от разрешений Android, настроек устройства, ограничений фоновой работы и других системных факторов.

            NEXUS не гарантирует доставку каждого уведомления в конкретную секунду.

            Не следует использовать приложение как единственный способ получения критически важных напоминаний.

            4. СОХРАННОСТЬ ДАННЫХ

            Пользователь самостоятельно отвечает за корректность введённой информации и создание резервных копий, если они необходимы.

            Разработчик не может гарантировать восстановление данных, утраченных вследствие удаления приложения, сбоя устройства, повреждения файлов или действий пользователя.

            5. ПРАВИЛА ИСПОЛЬЗОВАНИЯ

            Пользователь обязуется:
            • использовать приложение законным способом;
            • не пытаться нарушать работу приложения;
            • не использовать приложение для действий, нарушающих права других лиц;
            • не выдавать себя за разработчика проекта.

            6. ИНТЕЛЛЕКТУАЛЬНАЯ СОБСТВЕННОСТЬ

            Название NEXUS, оформление, элементы интерфейса, графические материалы и программная реализация проекта относятся к проекту NEXUS и его правообладателям в пределах принадлежащих им прав.

            Разработчик проекта: TIMXXAKA.

            Без разрешения правообладателя запрещается выдавать оригинальные материалы проекта за собственные или распространять их с нарушением применимых прав.

            7. ОБНОВЛЕНИЯ

            Функции, внешний вид и технические характеристики NEXUS могут изменяться в последующих версиях.

            Некоторые функции могут быть изменены, временно отключены или удалены.

            8. ОГРАНИЧЕНИЕ ГАРАНТИЙ

            Приложение предоставляется в текущем состоянии.

            Разработчик стремится поддерживать стабильную работу NEXUS, но не гарантирует полное отсутствие ошибок, сбоев или несовместимости со всеми устройствами Android.

            9. КОНТАКТЫ

            Связь с разработчиком:

            Telegram: https://t.me/timxxaka

            Разработчик: TIMXXAKA

            ---
            Этот текст является первоначальным шаблоном условий использования. Перед публичным выпуском необходимо проверить его юридическую корректность и соответствие фактическим функциям приложения.
        """.trimIndent()
    }

    // =========================================================
    // FAQ
    // =========================================================

    private fun showFaq() {
        val message = """
            Где хранятся мои данные?
            На устройстве, в локальном хранилище приложения.

            Будет ли моё расписание доступно другим пользователям?
            Нет. Личные записи не должны передаваться другим пользователям.

            Почему нет уведомлений об уроках?
            Напоминания предусмотрены только для созданных вручную разовых событий.

            Как добавить виджет?
            Открой «Мои виджеты» и нажми «Добавить виджет». Лаунчер попросит подтвердить добавление.

            Как изменить расписание?
            Открой меню и выбери «Мои уроки».
        """.trimIndent()

        AlertDialog.Builder(this)
            .setTitle("FAQ")
            .setMessage(message)
            .setPositiveButton("Понятно", null)
            .show()
    }

    private fun showGuide() {
        val message = """
            1. Выбери день в недельной панели или открой календарь.

            2. Нажми «+», чтобы открыть меню управления.

            3. Добавляй уроки, разовые события и повторяющиеся события.

            4. В разделе «Мои уроки» редактируй своё расписание.

            5. В разделе «Мои виджеты» добавляй виджеты на рабочий стол и настраивай их.

            6. Перемены между уроками формируются автоматически, если между уроками есть подходящий промежуток.

            7. Напоминания отправляются за 10 минут до начала разового события.
        """.trimIndent()

        AlertDialog.Builder(this)
            .setTitle("Руководство NEXUS")
            .setMessage(message)
            .setPositiveButton("Понятно", null)
            .show()
    }

    private fun openDeveloperTelegram() {
        try {
            startActivity(
                Intent(
                    Intent.ACTION_VIEW,
                    android.net.Uri.parse("https://t.me/timxxaka")
                )
            )
        } catch (_: Exception) {
            Toast.makeText(
                this,
                "Не удалось открыть Telegram",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    // =========================================================
    // ДОБАВЛЕНИЕ РАЗОВОГО СОБЫТИЯ
    // =========================================================

    private fun showAddEventDialog() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(12), dp(22), dp(8))
        }

        val titleInput = EditText(this).apply {
            hint = "Название события"
            setTextColor(white)
            setHintTextColor(muted)
            textSize = 15f
            background = roundedBackground(glassColor, 14)
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }

        var chosenDate = LocalDate.now()
        var startTime = "15:00"
        var endTime = "16:00"

        val dateButton =
            createDialogButton("Дата: ${formatDate(chosenDate)}")
        val startButton =
            createDialogButton("Начало: $startTime")
        val endButton =
            createDialogButton("Конец: $endTime")

        dateButton.setOnClickListener {
            showDatePicker(chosenDate) {
                chosenDate = it
                dateButton.text =
                    "Дата: ${formatDate(chosenDate)}"
            }
        }

        startButton.setOnClickListener {
            showTimePicker(startTime) {
                startTime = it
                startButton.text = "Начало: $startTime"
            }
        }

        endButton.setOnClickListener {
            showTimePicker(endTime) {
                endTime = it
                endButton.text = "Конец: $endTime"
            }
        }

        layout.addView(titleInput)
        addSpace(layout, 12)
        layout.addView(dateButton)
        addSpace(layout, 8)
        layout.addView(startButton)
        addSpace(layout, 8)
        layout.addView(endButton)

        val dialog = AlertDialog.Builder(this)
            .setTitle("Новое событие")
            .setView(layout)
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Добавить", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener {
                    val title =
                        titleInput.text.toString().trim()

                    if (title.isEmpty()) {
                        titleInput.error = "Введи название"
                        return@setOnClickListener
                    }

                    val start = parseTime(startTime)
                    val end = parseTime(endTime)

                    if (
                        start == null ||
                        end == null ||
                        end <= start
                    ) {
                        Toast.makeText(
                            this,
                            "Проверь время события",
                            Toast.LENGTH_SHORT
                        ).show()
                        return@setOnClickListener
                    }

                    val event = ScheduleEvent(
                        id = System.currentTimeMillis(),
                        title = title,
                        date = chosenDate.toString(),
                        startTime = startTime,
                        endTime = endTime
                    )

                    EventStorage.addEvent(this, event)
                    updateWidget()

                    dialog.dismiss()
                    renderMainScreen()

                    Toast.makeText(
                        this,
                        "Событие добавлено",
                        Toast.LENGTH_SHORT
                    ).show()
                }
        }

        dialog.show()
    }

    // =========================================================
    // ПОВТОРЯЮЩИЕСЯ СОБЫТИЯ
    // =========================================================

    private fun showRecurringEventsDialog() {
        val events = RecurringEventStorage.getEvents(this)
            .sortedBy { it.startTime }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(8), dp(18), dp(8))
        }

        val addButton =
            createDialogButton("+ Добавить постоянное событие")
        addButton.setTextColor(bgColor)
        addButton.background = roundedBackground(accent, 14)
        addButton.setOnClickListener {
            showRecurringEventEditor(null)
        }

        layout.addView(addButton)
        addSpace(layout, 14)

        if (events.isEmpty()) {
            val empty = createText(
                "Пока нет постоянных событий.\n\nДобавь событие, чтобы оно автоматически появлялось в выбранные дни недели.",
                14f,
                muted,
                Typeface.DEFAULT
            )

            empty.gravity = Gravity.CENTER
            empty.setPadding(dp(12), dp(24), dp(12), dp(24))
            layout.addView(empty)
        } else {
            events.forEach { event ->
                val eventCard = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(14), dp(12), dp(14), dp(12))
                    background = roundedBackground(glassColor, 16)
                }

                eventCard.addView(
                    createText(
                        event.title,
                        16f,
                        white,
                        Typeface.DEFAULT_BOLD
                    )
                )

                addSpace(eventCard, 5)

                eventCard.addView(
                    createText(
                        "${event.startTime} – ${event.endTime}",
                        13f,
                        accent,
                        Typeface.DEFAULT_BOLD
                    )
                )

                addSpace(eventCard, 5)

                val daysText = event.weekdays
                    .sorted()
                    .joinToString(" · ") {
                        weekdayLabels()[it - 1]
                    }

                eventCard.addView(
                    createText(
                        daysText,
                        11f,
                        muted,
                        Typeface.DEFAULT
                    )
                )

                val periodText =
                    if (event.endDate.isNullOrBlank()) {
                        "С ${formatDate(LocalDate.parse(event.startDate))} · без окончания"
                    } else {
                        "С ${formatDate(LocalDate.parse(event.startDate))} до ${formatDate(LocalDate.parse(event.endDate))}"
                    }

                eventCard.addView(
                    createText(
                        periodText,
                        10f,
                        muted,
                        Typeface.DEFAULT
                    )
                )

                addSpace(eventCard, 10)

                val actions = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                }

                val editButton = createDialogButton("Изменить")
                editButton.setOnClickListener {
                    showRecurringEventEditor(event)
                }

                val deleteButton = createDialogButton("Удалить")
                deleteButton.setTextColor(
                    Color.rgb(255, 135, 135)
                )
                deleteButton.setOnClickListener {
                    confirmDeleteRecurringEvent(event)
                }

                actions.addView(
                    editButton,
                    LinearLayout.LayoutParams(0, dp(44), 1f)
                )

                actions.addView(
                    View(this),
                    LinearLayout.LayoutParams(dp(8), 1)
                )

                actions.addView(
                    deleteButton,
                    LinearLayout.LayoutParams(0, dp(44), 1f)
                )

                eventCard.addView(actions)
                layout.addView(eventCard)
                addSpace(layout, 10)
            }
        }

        val scroll = ScrollView(this).apply {
            addView(layout)
        }

        AlertDialog.Builder(this)
            .setTitle("Постоянные события")
            .setView(scroll)
            .setNegativeButton("Закрыть", null)
            .show()
    }

    private fun weekdayLabels(): List<String> {
        return listOf("ПН", "ВТ", "СР", "ЧТ", "ПТ", "СБ", "ВС")
    }

    private fun confirmDeleteRecurringEvent(event: RecurringEvent) {
        AlertDialog.Builder(this)
            .setTitle("Удалить событие?")
            .setMessage(
                "«${event.title}» будет удалено из всех дней расписания."
            )
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Удалить") { _, _ ->
                RecurringEventStorage.deleteEvent(this, event.id)
                updateWidget()
                renderMainScreen()

                Toast.makeText(
                    this,
                    "Постоянное событие удалено",
                    Toast.LENGTH_SHORT
                ).show()

                showRecurringEventsDialog()
            }
            .show()
    }

    private fun showRecurringEventEditor(event: RecurringEvent?) {
        val isEditing = event != null

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(8))
        }

        val titleInput = EditText(this).apply {
            hint = "Название постоянного события"
            setTextColor(white)
            setHintTextColor(muted)
            textSize = 15f
            background = roundedBackground(glassColor, 14)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            if (event != null) setText(event.title)
        }

        layout.addView(titleInput)
        addSpace(layout, 16)

        layout.addView(
            createText(
                "ДНИ НЕДЕЛИ",
                10f,
                muted,
                Typeface.DEFAULT_BOLD
            )
        )

        addSpace(layout, 8)

        val weekdayChecks = mutableListOf<CheckBox>()

        val weekdayNames = listOf(
            "Понедельник",
            "Вторник",
            "Среда",
            "Четверг",
            "Пятница",
            "Суббота",
            "Воскресенье"
        )

        weekdayNames.forEachIndexed { index, label ->
            val check = CheckBox(this).apply {
                text = label
                textSize = 14f
                setTextColor(white)
                buttonTintList = ColorStateList.valueOf(accent)
                isChecked = if (event != null) {
                    index + 1 in event.weekdays
                } else {
                    index < 5
                }
            }

            weekdayChecks.add(check)
            layout.addView(check)
        }

        addSpace(layout, 12)

        var startTime = event?.startTime ?: "15:00"
        var endTime = event?.endTime ?: "16:00"

        var startDate = event?.let {
            LocalDate.parse(it.startDate)
        } ?: LocalDate.now()

        var endDate = event?.endDate?.let {
            LocalDate.parse(it)
        }

        val startTimeButton =
            createDialogButton("Начало: $startTime")
        val endTimeButton =
            createDialogButton("Конец: $endTime")

        val startDateButton = createDialogButton(
            "Дата начала: ${formatDate(startDate)}"
        )

        val endDateButton = createDialogButton(
            if (endDate == null) {
                "Дата окончания: без ограничений"
            } else {
                "Дата окончания: ${formatDate(endDate!!)}"
            }
        )

        startTimeButton.setOnClickListener {
            showTimePicker(startTime) {
                startTime = it
                startTimeButton.text = "Начало: $startTime"
            }
        }

        endTimeButton.setOnClickListener {
            showTimePicker(endTime) {
                endTime = it
                endTimeButton.text = "Конец: $endTime"
            }
        }

        startDateButton.setOnClickListener {
            showDatePicker(startDate) {
                startDate = it
                startDateButton.text =
                    "Дата начала: ${formatDate(startDate)}"

                if (endDate != null && endDate!! < startDate) {
                    endDate = null
                    endDateButton.text =
                        "Дата окончания: без ограничений"
                }
            }
        }

        endDateButton.setOnClickListener {
            val initialDate = endDate ?: startDate

            showDatePicker(initialDate, startDate) { selected ->
                endDate = selected
                endDateButton.text =
                    "Дата окончания: ${formatDate(selected)}"
            }
        }

        val clearEndDateButton =
            createDialogButton("Убрать дату окончания")

        clearEndDateButton.setOnClickListener {
            endDate = null
            endDateButton.text =
                "Дата окончания: без ограничений"
        }

        layout.addView(startTimeButton)
        addSpace(layout, 8)
        layout.addView(endTimeButton)
        addSpace(layout, 8)
        layout.addView(startDateButton)
        addSpace(layout, 8)
        layout.addView(endDateButton)
        addSpace(layout, 6)
        layout.addView(clearEndDateButton)

        val scroll = ScrollView(this).apply {
            addView(layout)
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle(
                if (isEditing) {
                    "Редактировать событие"
                } else {
                    "Новое постоянное событие"
                }
            )
            .setView(scroll)
            .setNegativeButton("Отмена", null)
            .setPositiveButton(
                if (isEditing) "Сохранить" else "Добавить",
                null
            )
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener {
                    val title =
                        titleInput.text.toString().trim()

                    if (title.isEmpty()) {
                        titleInput.error = "Введи название"
                        return@setOnClickListener
                    }

                    val selectedWeekdays = weekdayChecks
                        .mapIndexedNotNull { index, check ->
                            if (check.isChecked) index + 1 else null
                        }

                    if (selectedWeekdays.isEmpty()) {
                        Toast.makeText(
                            this,
                            "Выбери хотя бы один день недели",
                            Toast.LENGTH_SHORT
                        ).show()
                        return@setOnClickListener
                    }

                    val start = parseTime(startTime)
                    val end = parseTime(endTime)

                    if (
                        start == null ||
                        end == null ||
                        end <= start
                    ) {
                        Toast.makeText(
                            this,
                            "Проверь время события",
                            Toast.LENGTH_SHORT
                        ).show()
                        return@setOnClickListener
                    }

                    if (
                        endDate != null &&
                        endDate!! < startDate
                    ) {
                        Toast.makeText(
                            this,
                            "Проверь даты события",
                            Toast.LENGTH_SHORT
                        ).show()
                        return@setOnClickListener
                    }

                    val updatedEvent = RecurringEvent(
                        id = event?.id ?: System.currentTimeMillis(),
                        title = title,
                        weekdays = selectedWeekdays,
                        startTime = startTime,
                        endTime = endTime,
                        startDate = startDate.toString(),
                        endDate = endDate?.toString(),
                        description = event?.description ?: ""
                    )

                    val allEvents =
                        RecurringEventStorage.getEvents(this)

                    if (isEditing) {
                        val index = allEvents.indexOfFirst {
                            it.id == event!!.id
                        }

                        if (index >= 0) {
                            allEvents[index] = updatedEvent
                        } else {
                            allEvents.add(updatedEvent)
                        }

                        RecurringEventStorage.saveEvents(
                            this,
                            allEvents
                        )
                    } else {
                        RecurringEventStorage.addEvent(
                            this,
                            updatedEvent
                        )
                    }

                    updateWidget()
                    dialog.dismiss()
                    renderMainScreen()

                    Toast.makeText(
                        this,
                        if (isEditing) {
                            "Изменения сохранены"
                        } else {
                            "Постоянное событие добавлено"
                        },
                        Toast.LENGTH_SHORT
                    ).show()

                    showRecurringEventsDialog()
                }
        }

        dialog.show()
    }

    // =========================================================
    // КАЛЕНДАРЬ
    // =========================================================

    private fun showDatePicker(
        current: LocalDate,
        minDate: LocalDate? = null,
        onSelected: (LocalDate) -> Unit
    ) {
        val dialog = Dialog(this)
        var displayedMonth = current.withDayOfMonth(1)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(20))
            background = roundedBackground(
                Color.rgb(29, 29, 32),
                24
            )
        }

        root.addView(
            createText(
                "NEXUS / CALENDAR",
                10f,
                muted,
                Typeface.DEFAULT_BOLD
            )
        )

        addSpace(root, 14)

        val monthRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val previous = createText(
            "‹",
            30f,
            white,
            Typeface.DEFAULT
        ).apply {
            gravity = Gravity.CENTER
            setPadding(dp(12), 0, dp(12), 0)
        }

        val monthTitle = createText(
            "",
            18f,
            white,
            Typeface.DEFAULT_BOLD
        ).apply {
            gravity = Gravity.CENTER
        }

        val next = createText(
            "›",
            30f,
            white,
            Typeface.DEFAULT
        ).apply {
            gravity = Gravity.CENTER
            setPadding(dp(12), 0, dp(12), 0)
        }

        monthRow.addView(previous)

        monthRow.addView(
            monthTitle,
            LinearLayout.LayoutParams(0, dp(45), 1f)
        )

        monthRow.addView(next)
        root.addView(monthRow)
        addSpace(root, 10)

        val weekRow = GridLayout(this).apply {
            columnCount = 7
        }

        dayNames.forEach { day ->
            val label = createText(
                day,
                10f,
                muted,
                Typeface.DEFAULT_BOLD
            ).apply {
                gravity = Gravity.CENTER
            }

            weekRow.addView(
                label,
                GridLayout.LayoutParams().apply {
                    width = 0
                    height = dp(35)
                    columnSpec = GridLayout.spec(
                        GridLayout.UNDEFINED,
                        1f
                    )
                }
            )
        }

        root.addView(weekRow)

        val calendarGrid = GridLayout(this).apply {
            columnCount = 7
            rowCount = 6
        }

        root.addView(calendarGrid)
        addSpace(root, 14)

        val todayButton = createDialogButton("Сегодня")
        root.addView(todayButton)
        addSpace(root, 8)

        val closeButton = createDialogButton("Закрыть")
        root.addView(closeButton)

        fun drawCalendar() {
            monthTitle.text = displayedMonth.format(
                DateTimeFormatter.ofPattern(
                    "LLLL yyyy",
                    Locale("ru")
                )
            ).replaceFirstChar { it.uppercase() }

            calendarGrid.removeAllViews()

            val firstDayOffset =
                displayedMonth.dayOfWeek.value - 1
            val daysInMonth = displayedMonth.lengthOfMonth()

            for (position in 0 until 42) {
                val dayNumber =
                    position - firstDayOffset + 1

                val cell = TextView(this).apply {
                    gravity = Gravity.CENTER
                    textSize = 14f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(white)
                }

                if (dayNumber in 1..daysInMonth) {
                    val date =
                        displayedMonth.withDayOfMonth(dayNumber)
                    val isSelected = date == current
                    val isToday = date == LocalDate.now()
                    val isDisabled =
                        minDate != null && date < minDate

                    cell.text = dayNumber.toString()

                    if (isSelected) {
                        cell.setTextColor(bgColor)
                        cell.background =
                            roundedBackground(accent, 50)
                    } else if (isToday) {
                        cell.background = roundedBackground(
                            Color.rgb(75, 75, 80),
                            50
                        )
                    }

                    if (isDisabled) {
                        cell.setTextColor(
                            Color.rgb(85, 85, 90)
                        )
                    } else {
                        cell.setOnClickListener {
                            dialog.dismiss()
                            onSelected(date)
                        }
                    }
                }

                calendarGrid.addView(
                    cell,
                    GridLayout.LayoutParams().apply {
                        width = 0
                        height = dp(43)
                        columnSpec = GridLayout.spec(
                            GridLayout.UNDEFINED,
                            1f
                        )
                    }
                )
            }
        }

        previous.setOnClickListener {
            displayedMonth = displayedMonth.minusMonths(1)
            drawCalendar()
        }

        next.setOnClickListener {
            displayedMonth = displayedMonth.plusMonths(1)
            drawCalendar()
        }

        todayButton.setOnClickListener {
            val today = LocalDate.now()

            if (minDate == null || today >= minDate) {
                dialog.dismiss()
                onSelected(today)
            } else {
                Toast.makeText(
                    this,
                    "Выбери дату не раньше даты начала",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        closeButton.setOnClickListener {
            dialog.dismiss()
        }

        drawCalendar()

        dialog.setContentView(root)
        dialog.show()

        dialog.window?.apply {
            setBackgroundDrawableResource(
                android.R.color.transparent
            )
            setLayout(
                (resources.displayMetrics.widthPixels * 0.90f).toInt(),
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
    }

    // =========================================================
    // ВЫБОР ВРЕМЕНИ — ШАГ 1 МИНУТА
    // =========================================================

    private fun showTimePicker(
        current: String,
        onSelected: (String) -> Unit
    ) {
        val parts = current.split(":")
        var hour = parts.getOrNull(0)?.toIntOrNull() ?: 15
        var minute = parts.getOrNull(1)?.toIntOrNull() ?: 0

        val dialog = Dialog(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(22), dp(24), dp(22))
            background = roundedBackground(
                Color.rgb(29, 29, 32),
                24
            )
        }

        root.addView(
            createText(
                "NEXUS / TIME",
                10f,
                muted,
                Typeface.DEFAULT_BOLD
            )
        )

        addSpace(root, 22)

        val pickerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        val hourColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }

        val minuteColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }

        fun createControl(
            value: String,
            action: () -> Unit
        ): TextView {
            return createText(
                value,
                28f,
                white,
                Typeface.DEFAULT
            ).apply {
                gravity = Gravity.CENTER
                setPadding(dp(25), dp(8), dp(25), dp(8))
                background = roundedBackground(glassColor, 14)
                setOnClickListener { action() }
                addPressEffect(this)
            }
        }

        val hourValue = createText(
            "",
            38f,
            white,
            Typeface.DEFAULT_BOLD
        ).apply {
            gravity = Gravity.CENTER
        }

        val minuteValue = createText(
            "",
            38f,
            white,
            Typeface.DEFAULT_BOLD
        ).apply {
            gravity = Gravity.CENTER
        }

        fun updateTime() {
            hourValue.text =
                String.format(Locale.US, "%02d", hour)
            minuteValue.text =
                String.format(Locale.US, "%02d", minute)
        }

        hourColumn.addView(
            createControl("＋") {
                hour = (hour + 1) % 24
                updateTime()
            }
        )

        addSpace(hourColumn, 12)
        hourColumn.addView(hourValue)
        addSpace(hourColumn, 12)

        hourColumn.addView(
            createControl("−") {
                hour = (hour - 1 + 24) % 24
                updateTime()
            }
        )

        minuteColumn.addView(
            createControl("＋") {
                minute = (minute + 1) % 60
                updateTime()
            }
        )

        addSpace(minuteColumn, 12)
        minuteColumn.addView(minuteValue)
        addSpace(minuteColumn, 12)

        minuteColumn.addView(
            createControl("−") {
                minute = (minute - 1 + 60) % 60
                updateTime()
            }
        )

        pickerRow.addView(
            hourColumn,
            LinearLayout.LayoutParams(0, dp(180), 1f)
        )

        pickerRow.addView(
            createText(
                ":",
                35f,
                muted,
                Typeface.DEFAULT_BOLD
            )
        )

        pickerRow.addView(
            minuteColumn,
            LinearLayout.LayoutParams(0, dp(180), 1f)
        )

        root.addView(pickerRow)
        addSpace(root, 22)

        val confirmButton =
            createDialogButton("Подтвердить").apply {
                setTextColor(bgColor)
                background = roundedBackground(accent, 14)
                setOnClickListener {
                    dialog.dismiss()
                    onSelected(
                        String.format(
                            Locale.US,
                            "%02d:%02d",
                            hour,
                            minute
                        )
                    )
                }
            }

        root.addView(confirmButton)
        addSpace(root, 8)

        val cancelButton =
            createDialogButton("Отмена").apply {
                setOnClickListener {
                    dialog.dismiss()
                }
            }

        root.addView(cancelButton)

        updateTime()

        dialog.setContentView(root)
        dialog.show()

        dialog.window?.apply {
            setBackgroundDrawableResource(
                android.R.color.transparent
            )
            setLayout(
                (resources.displayMetrics.widthPixels * 0.88f).toInt(),
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
    }

    // =========================================================
    // УДАЛЕНИЕ РАЗОВЫХ СОБЫТИЙ
    // =========================================================

    private fun showCancelEventsDialog() {
        val events = EventStorage.getEvents(this)

        if (events.isEmpty()) {
            AlertDialog.Builder(this)
                .setTitle("События")
                .setMessage("Пока нет добавленных событий.")
                .setPositiveButton("Понятно", null)
                .show()
            return
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(8))
        }

        val checks =
            mutableListOf<Pair<CheckBox, ScheduleEvent>>()

        events.forEach { event ->
            val check = CheckBox(this).apply {
                text = "${event.title}\n${event.date} · ${event.startTime}–${event.endTime}"
                setTextColor(white)
                buttonTintList = ColorStateList.valueOf(accent)
            }

            layout.addView(check)
            checks.add(check to event)
        }

        val scroll = ScrollView(this).apply {
            addView(layout)
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle("Отменить событие")
            .setView(scroll)
            .setNegativeButton("Назад", null)
            .setPositiveButton("Удалить", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener {
                    val selected = checks
                        .filter { it.first.isChecked }
                        .map { it.second }

                    if (selected.isEmpty()) {
                        Toast.makeText(
                            this,
                            "Выбери события для удаления",
                            Toast.LENGTH_SHORT
                        ).show()
                        return@setOnClickListener
                    }

                    selected.forEach { event ->
                        EventStorage.deleteEvent(
                            this,
                            event.id
                        )
                    }

                    updateWidget()
                    dialog.dismiss()
                    renderMainScreen()

                    Toast.makeText(
                        this,
                        "События удалены",
                        Toast.LENGTH_SHORT
                    ).show()
                }
        }

        dialog.show()
    }

    // =========================================================
    // ВИДЖЕТЫ И УВЕДОМЛЕНИЯ
    // =========================================================

    private fun updateWidget() {
        sendBroadcast(
            Intent(
                this,
                ScheduleWidgetProvider::class.java
            ).apply {
                action = ScheduleWidgetProvider.ACTION_REFRESH
            }
        )

        NotificationScheduler.rescheduleAll(this)
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33) {
            if (
                checkSelfPermission(
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissions(
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    NOTIFICATION_PERMISSION_REQUEST
                )
            }
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(
            requestCode,
            permissions,
            grantResults
        )

        if (requestCode == NOTIFICATION_PERMISSION_REQUEST) {
            NotificationScheduler.rescheduleAll(this)
        }
    }

    // =========================================================
    // ВСПОМОГАТЕЛЬНЫЕ ФУНКЦИИ
    // =========================================================

    private fun createText(
        value: String,
        size: Float,
        color: Int,
        typeface: Typeface
    ): TextView {
        return TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            this.typeface = typeface
        }
    }

    private fun createDialogButton(value: String): Button {
        return Button(this).apply {
            text = value
            textSize = 13f
            isAllCaps = false
            setTextColor(white)
            background = roundedBackground(glassColor, 14)
            minHeight = dp(48)
        }
    }

    private fun roundedBackground(
        color: Int,
        radius: Int
    ): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
            setStroke(
                dp(1),
                Color.argb(35, 255, 255, 255)
            )
        }
    }

    private fun addSpace(
        parent: LinearLayout,
        height: Int
    ) {
        parent.addView(
            View(this),
            LinearLayout.LayoutParams(1, dp(height))
        )
    }

    private fun mondayOf(date: LocalDate): LocalDate {
        return date.minusDays(
            (date.dayOfWeek.value - 1).toLong()
        )
    }

    private fun formatTime(minutes: Int): String {
        return String.format(
            Locale.US,
            "%02d:%02d",
            minutes / 60,
            minutes % 60
        )
    }

    private fun parseTime(value: String): Int? {
        return try {
            val parts = value.split(":")
            if (parts.size != 2) return null

            val hour = parts[0].toInt()
            val minute = parts[1].toInt()

            if (hour !in 0..23 || minute !in 0..59) {
                return null
            }

            hour * 60 + minute
        } catch (_: Exception) {
            null
        }
    }

    private fun formatDate(date: LocalDate): String {
        return date.format(
            DateTimeFormatter.ofPattern("dd.MM.yyyy")
        )
    }

    private fun dp(value: Int): Int {
        return (
            value * resources.displayMetrics.density
        ).toInt()
    }
}

// =============================================================
// GIF-МАСКОТ NEXUS
// =============================================================

class NexusGifView(
    context: android.content.Context
) : View(context) {

    private var gif: Movie? = null
    private var startedAt = 0L

    private val paint = android.graphics.Paint(
        android.graphics.Paint.ANTI_ALIAS_FLAG
    )

    init {
        try {
            context.resources.openRawResource(
                R.raw.nexus_mascot
            ).use {
                gif = Movie.decodeStream(it)
            }
        } catch (_: Exception) {
            gif = null
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val movie = gif

        if (movie == null) {
            paint.color = Color.WHITE
            paint.textSize = 42f
            paint.textAlign = android.graphics.Paint.Align.CENTER

            canvas.drawText(
                "♡",
                width / 2f,
                height / 2f + 14f,
                paint
            )
            return
        }

        val movieWidth = movie.width()
        val movieHeight = movie.height()

        if (movieWidth <= 0 || movieHeight <= 0) return

        val duration = if (movie.duration() > 0) {
            movie.duration()
        } else {
            1000
        }

        if (startedAt == 0L) {
            startedAt = SystemClock.uptimeMillis()
        }

        val elapsed = (
            (SystemClock.uptimeMillis() - startedAt) % duration
        ).toInt()

        movie.setTime(elapsed)

        val scale = minOf(
            width.toFloat() / movieWidth,
            height.toFloat() / movieHeight
        )

        val scaledWidth = movieWidth * scale
        val scaledHeight = movieHeight * scale

        val saveCount = canvas.save()

        canvas.translate(
            (width - scaledWidth) / 2f,
            (height - scaledHeight) / 2f
        )

        canvas.scale(scale, scale)
        movie.draw(canvas, 0f, 0f)
        canvas.restoreToCount(saveCount)

        postInvalidateOnAnimation()
    }
}

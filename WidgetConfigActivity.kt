package com.example.timxxaka

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView

class WidgetConfigActivity : Activity() {

    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    private lateinit var showDate: Switch
    private lateinit var showTimer: Switch
    private lateinit var showProgress: Switch
    private lateinit var showNext: Switch

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setResult(
            RESULT_CANCELED,
            Intent().putExtra(
                AppWidgetManager.EXTRA_APPWIDGET_ID,
                intent.getIntExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID
                )
            )
        )

        widgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )

        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val prefs = getSharedPreferences(
            "nexus_widget_settings",
            MODE_PRIVATE
        )

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 28, 28, 28)
            gravity = Gravity.CENTER_HORIZONTAL
            setBackgroundColor(android.graphics.Color.rgb(23, 23, 25))
        }

        val title = TextView(this).apply {
            text = "NEXUS / WIDGET"
            textSize = 22f
            setTextColor(android.graphics.Color.WHITE)
            letterSpacing = 0.12f
            gravity = Gravity.CENTER
        }

        val subtitle = TextView(this).apply {
            text = "Настрой отображение информации"
            textSize = 14f
            setTextColor(android.graphics.Color.LTGRAY)
            gravity = Gravity.CENTER
            setPadding(0, 10, 0, 28)
        }

        showDate = createSwitch("Дата и день недели")
        showTimer = createSwitch("Таймер")
        showProgress = createSwitch("Полоса прогресса")
        showNext = createSwitch("Следующее занятие")

        showDate.isChecked = prefs.getBoolean(key("date"), true)
        showTimer.isChecked = prefs.getBoolean(key("timer"), true)
        showProgress.isChecked = prefs.getBoolean(key("progress"), true)
        showNext.isChecked = prefs.getBoolean(key("next"), true)

        val saveButton = Button(this).apply {
            text = "СОХРАНИТЬ"
            setOnClickListener {
                saveSettings()
            }
        }

        root.addView(
            title,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        root.addView(
            subtitle,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        listOf(
            showDate,
            showTimer,
            showProgress,
            showNext
        ).forEach { switch ->
            root.addView(
                switch,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    58
                )
            )
        }

        val buttonParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            54
        ).apply {
            topMargin = 28
        }

        root.addView(saveButton, buttonParams)

        setContentView(root)
    }

    private fun createSwitch(label: String): Switch {
        return Switch(this).apply {
            text = label
            textSize = 15f
            setTextColor(android.graphics.Color.WHITE)
            gravity = Gravity.CENTER_VERTICAL
        }
    }

    private fun key(name: String): String {
        return "${name}_$widgetId"
    }

    private fun saveSettings() {
        getSharedPreferences(
            "nexus_widget_settings",
            MODE_PRIVATE
        ).edit()
            .putBoolean(key("date"), showDate.isChecked)
            .putBoolean(key("timer"), showTimer.isChecked)
            .putBoolean(key("progress"), showProgress.isChecked)
            .putBoolean(key("next"), showNext.isChecked)
            .apply()

        val refreshIntent = Intent(
            this,
            ScheduleWidgetProvider::class.java
        ).apply {
            action = ScheduleWidgetProvider.ACTION_REFRESH
        }

        sendBroadcast(refreshIntent)

        val result = Intent().putExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            widgetId
        )

        setResult(RESULT_OK, result)
        finish()
    }
}
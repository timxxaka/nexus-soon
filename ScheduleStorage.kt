package com.example.timxxaka

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Универсальная модель урока.
 * weekday: 1 — понедельник, 7 — воскресенье.
 */
data class StoredLesson(
    val id: String,
    val title: String,
    val weekday: Int,
    val startTime: String,
    val endTime: String
)

object ScheduleStorage {

    private const val PREFS_NAME = "nexus_schedule"
    private const val KEY_LESSONS = "lessons"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * Получить все уроки.
     */
    fun getAllLessons(context: Context): List<StoredLesson> {
        val json = prefs(context).getString(KEY_LESSONS, "[]")
            ?: "[]"

        return try {
            val array = JSONArray(json)
            val result = mutableListOf<StoredLesson>()

            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)

                val lesson = StoredLesson(
                    id = item.optString("id"),
                    title = item.optString("title"),
                    weekday = item.optInt("weekday"),
                    startTime = item.optString("startTime"),
                    endTime = item.optString("endTime")
                )

                if (
                    lesson.id.isNotBlank() &&
                    lesson.title.isNotBlank() &&
                    lesson.weekday in 1..7 &&
                    isValidTime(lesson.startTime) &&
                    isValidTime(lesson.endTime) &&
                    (parseTime(lesson.endTime) ?: 0) >
                    (parseTime(lesson.startTime) ?: 0)
                ) {
                    result.add(lesson)
                }
            }

            result

        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * Получить уроки конкретного дня недели.
     */
    fun getLessons(
        context: Context,
        weekday: Int
    ): List<StoredLesson> {
        return getAllLessons(context)
            .filter { it.weekday == weekday }
            .sortedBy { parseTime(it.startTime) ?: 0 }
    }

    /**
     * Сохранить полный список уроков.
     */
    fun saveLessons(
        context: Context,
        lessons: List<StoredLesson>
    ) {
        val array = JSONArray()

        lessons.forEach { lesson ->
            val item = JSONObject().apply {
                put("id", lesson.id)
                put("title", lesson.title)
                put("weekday", lesson.weekday)
                put("startTime", lesson.startTime)
                put("endTime", lesson.endTime)
            }

            array.put(item)
        }

        prefs(context).edit()
            .putString(KEY_LESSONS, array.toString())
            .apply()
    }

    /**
     * Добавить урок.
     */
    fun addLesson(
        context: Context,
        lesson: StoredLesson
    ) {
        if (!isValidLesson(lesson)) return

        val lessons = getAllLessons(context).toMutableList()

        lessons.removeAll { it.id == lesson.id }
        lessons.add(lesson)

        saveLessons(context, lessons)
    }

    /**
     * Удалить урок по ID.
     */
    fun deleteLesson(
        context: Context,
        lessonId: String
    ) {
        val lessons = getAllLessons(context)
            .filterNot { it.id == lessonId }

        saveLessons(context, lessons)
    }

    /**
     * Удалить все уроки.
     */
    fun clear(context: Context) {
        prefs(context).edit()
            .remove(KEY_LESSONS)
            .apply()
    }

    private fun isValidLesson(lesson: StoredLesson): Boolean {
        val start = parseTime(lesson.startTime)
        val end = parseTime(lesson.endTime)

        return lesson.id.isNotBlank() &&
            lesson.title.isNotBlank() &&
            lesson.weekday in 1..7 &&
            start != null &&
            end != null &&
            end > start
    }

    private fun isValidTime(value: String): Boolean {
        return parseTime(value) != null
    }

    private fun parseTime(value: String): Int? {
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
}

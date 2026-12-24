package com.yourhmusician.app.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.core.content.edit
import com.yourhmusician.app.content.StudioContent

/**
 * Round-trip microphone/headphone alignment used only while the app scores a live performance.
 * Positive values expect the captured attack later than the nominal backing clock.
 */
object PracticeLatency {
    const val MinMs = -300
    const val MaxMs = 300
    const val StepMs = 10
    const val DefaultMs = 0

    fun clamp(valueMs: Int): Int = valueMs.coerceIn(MinMs, MaxMs)

    fun adjust(currentMs: Int, deltaMs: Int): Int = clamp(currentMs + deltaMs)

    /** Compact signed value for the settings control: −20 мс, 0 мс, +30 мс. */
    fun format(valueMs: Int): String {
        val value = clamp(valueMs)
        return when {
            value > 0 -> "+$value мс"
            value < 0 -> "−${-value} мс"
            else -> "0 мс"
        }
    }
}

data class SettingsData(
    val name: String = StudioContent.DefaultName,
    val weeklyGoalMinutes: Int = StudioContent.DefaultWeeklyGoalMinutes,
    val metroSound: Boolean = true,
    val remindersEnabled: Boolean = false,
    val reminderMinutes: Int = StudioContent.DefaultReminderMinutes,
    val autoRotate: Boolean = true,
    val noiseFloorDb: Double = -60.0,
    /** Added to the expected microphone-capture time of every assessed pluck/strum. */
    val latencyCompensationMs: Int = PracticeLatency.DefaultMs,
) {
    /** Threshold for accepting a microphone frame as a played signal rather than room noise. */
    val signalGateDb: Double get() = (noiseFloorDb + 10.0).coerceIn(-65.0, -25.0)
}

data class SessionRecord(
    val id: Long = 0,
    val itemId: String,
    val itemType: String,
    val itemTitle: String,
    val startedAt: Long,
    val durationMs: Long,
    val bpm: Int,
    val completed: Boolean,
    val totalExpected: Int = 0,
    val correct: Int = 0,
    val wrongPitch: Int = 0,
    val unclear: Int = 0,
    val timedCorrect: Int = 0,
    val timingSumMs: Double = 0.0,
    val timingSumSqMs: Double = 0.0,
    val timingCount: Int = 0,
) {
    val recognized: Int get() = correct + wrongPitch
    val isScored: Boolean get() = totalExpected > 0
}

/** Local-only persistence. SQLite keeps the practice journal; SharedPreferences keeps settings. */
class StudioStore(context: Context) {
    private val appContext = context.applicationContext
    private val db = StudioDatabase(appContext)
    private val prefs = appContext.getSharedPreferences("studio_settings", Context.MODE_PRIVATE)

    init {
        // Up to 0.7.0 guided accompaniment was credited without microphone evidence. Those
        // legacy rows keep their practice minutes but lose course/song completion. New guided
        // rows have total_expected > 0 because each strum is now measured.
        db.writableDatabase.execSQL(
            "UPDATE sessions SET completed = 0 WHERE completed = 1 AND total_expected = 0 " +
                "AND item_id IN ('lesson-02', 'lesson-04', 'song-first-snow')",
        )
    }

    /** The interactive first-launch guide is shown until the learner completes or skips it. */
    fun isGuideCompleted(): Boolean = prefs.getBoolean(KEY_GUIDE_COMPLETED, false)

    fun markGuideCompleted() {
        prefs.edit { putBoolean(KEY_GUIDE_COMPLETED, true) }
    }

    fun loadSettings(): SettingsData = SettingsData(
        name = prefs.getString(KEY_NAME, StudioContent.DefaultName)?.trim().orEmpty().ifEmpty { StudioContent.DefaultName },
        weeklyGoalMinutes = prefs.getInt(KEY_GOAL, StudioContent.DefaultWeeklyGoalMinutes)
            .coerceIn(StudioContent.MinWeeklyGoalMinutes, StudioContent.MaxWeeklyGoalMinutes),
        metroSound = prefs.getBoolean(KEY_METRONOME, true),
        remindersEnabled = prefs.getBoolean(KEY_REMINDERS, false),
        reminderMinutes = prefs.getInt(KEY_REMINDER_MINUTES, StudioContent.DefaultReminderMinutes)
            .coerceIn(0, 23 * 60 + 59),
        autoRotate = prefs.getBoolean(KEY_AUTO_ROTATE, true),
        noiseFloorDb = prefs.getFloat(KEY_NOISE_FLOOR, -60f).toDouble(),
        latencyCompensationMs = PracticeLatency.clamp(
            prefs.getInt(KEY_LATENCY_COMPENSATION_MS, PracticeLatency.DefaultMs),
        ),
    )

    fun saveSettings(settings: SettingsData) {
        prefs.edit()
            .putString(KEY_NAME, settings.name)
            .putInt(KEY_GOAL, settings.weeklyGoalMinutes)
            .putBoolean(KEY_METRONOME, settings.metroSound)
            .putBoolean(KEY_REMINDERS, settings.remindersEnabled)
            .putInt(KEY_REMINDER_MINUTES, settings.reminderMinutes)
            .putBoolean(KEY_AUTO_ROTATE, settings.autoRotate)
            .putFloat(KEY_NOISE_FLOOR, settings.noiseFloorDb.toFloat())
            .putInt(KEY_LATENCY_COMPENSATION_MS, PracticeLatency.clamp(settings.latencyCompensationMs))
            .apply()
    }

    fun insertSession(record: SessionRecord): SessionRecord {
        val values = ContentValues().apply {
            put("item_id", record.itemId)
            put("item_type", record.itemType)
            put("item_title", record.itemTitle)
            put("started_at", record.startedAt)
            put("duration_ms", record.durationMs)
            put("bpm", record.bpm)
            put("completed", if (record.completed) 1 else 0)
            put("total_expected", record.totalExpected)
            put("correct", record.correct)
            put("wrong_pitch", record.wrongPitch)
            put("unclear", record.unclear)
            put("timed_correct", record.timedCorrect)
            put("timing_sum_ms", record.timingSumMs)
            put("timing_sum_sq_ms", record.timingSumSqMs)
            put("timing_count", record.timingCount)
        }
        val id = db.writableDatabase.insert("sessions", null, values)
        return record.copy(id = id)
    }

    fun loadSessions(): List<SessionRecord> {
        val result = ArrayList<SessionRecord>()
        db.readableDatabase.query(
            "sessions",
            null,
            null,
            null,
            null,
            null,
            "started_at DESC",
        ).use { cursor ->
            while (cursor.moveToNext()) result += cursor.toRecord()
        }
        return result
    }

    /** Removes only the learning journal. Settings and calibration live in SharedPreferences. */
    fun clearSessions(): Int = db.writableDatabase.delete("sessions", null, null)

    fun hasPracticeBetween(startMs: Long, endMs: Long, minimumDurationMs: Long = 1_000L): Boolean {
        db.readableDatabase.rawQuery(
            "SELECT 1 FROM sessions WHERE started_at >= ? AND started_at < ? AND duration_ms >= ? LIMIT 1",
            arrayOf(startMs.toString(), endMs.toString(), minimumDurationMs.toString()),
        ).use { cursor -> return cursor.moveToFirst() }
    }

    private fun Cursor.toRecord(): SessionRecord = SessionRecord(
        id = getLong(getColumnIndexOrThrow("id")),
        itemId = getString(getColumnIndexOrThrow("item_id")),
        itemType = getString(getColumnIndexOrThrow("item_type")),
        itemTitle = getString(getColumnIndexOrThrow("item_title")),
        startedAt = getLong(getColumnIndexOrThrow("started_at")),
        durationMs = getLong(getColumnIndexOrThrow("duration_ms")),
        bpm = getInt(getColumnIndexOrThrow("bpm")),
        completed = getInt(getColumnIndexOrThrow("completed")) != 0,
        totalExpected = getInt(getColumnIndexOrThrow("total_expected")),
        correct = getInt(getColumnIndexOrThrow("correct")),
        wrongPitch = getInt(getColumnIndexOrThrow("wrong_pitch")),
        unclear = getInt(getColumnIndexOrThrow("unclear")),
        timedCorrect = getInt(getColumnIndexOrThrow("timed_correct")),
        timingSumMs = getDouble(getColumnIndexOrThrow("timing_sum_ms")),
        timingSumSqMs = getDouble(getColumnIndexOrThrow("timing_sum_sq_ms")),
        timingCount = getInt(getColumnIndexOrThrow("timing_count")),
    )

    private class StudioDatabase(context: Context) : SQLiteOpenHelper(context, "studio.db", null, 1) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE sessions (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    item_id TEXT NOT NULL,
                    item_type TEXT NOT NULL,
                    item_title TEXT NOT NULL,
                    started_at INTEGER NOT NULL,
                    duration_ms INTEGER NOT NULL,
                    bpm INTEGER NOT NULL,
                    completed INTEGER NOT NULL,
                    total_expected INTEGER NOT NULL,
                    correct INTEGER NOT NULL,
                    wrong_pitch INTEGER NOT NULL,
                    unclear INTEGER NOT NULL,
                    timed_correct INTEGER NOT NULL,
                    timing_sum_ms REAL NOT NULL,
                    timing_sum_sq_ms REAL NOT NULL,
                    timing_count INTEGER NOT NULL
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE INDEX idx_sessions_started ON sessions(started_at)")
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            // First release: migrations start at version 2.
        }
    }

    companion object {
        private const val KEY_NAME = "profile_name"
        private const val KEY_GOAL = "weekly_goal_minutes"
        private const val KEY_METRONOME = "metronome_sound"
        private const val KEY_REMINDERS = "reminders_enabled"
        private const val KEY_REMINDER_MINUTES = "reminder_minutes"
        private const val KEY_AUTO_ROTATE = "auto_rotate"
        private const val KEY_NOISE_FLOOR = "noise_floor_db"
        private const val KEY_LATENCY_COMPENSATION_MS = "latency_compensation_ms"
        private const val KEY_GUIDE_COMPLETED = "guide_completed_v1"
    }
}

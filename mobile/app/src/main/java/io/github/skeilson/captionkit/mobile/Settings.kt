package io.github.skeilson.captionkit.mobile

import android.content.Context
import androidx.core.content.edit

/** User preferences, stored privately on the device. */
class Settings(context: Context) {

    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var fontSizeSp: Int
        get() = prefs.getInt(KEY_FONT_SIZE, DEFAULT_FONT_SIZE).coerceIn(MIN_FONT_SIZE, MAX_FONT_SIZE)
        set(value) = prefs.edit { putInt(KEY_FONT_SIZE, value.coerceIn(MIN_FONT_SIZE, MAX_FONT_SIZE)) }

    /** The corrections list as the user typed it (see text/Corrections.kt for the format). */
    var corrections: String
        get() = prefs.getString(KEY_CORRECTIONS, "") ?: ""
        set(value) = prefs.edit { putString(KEY_CORRECTIONS, value) }

    /** CPU threads for the speech model. Takes effect the next time the model loads. */
    var threads: Int
        get() = prefs.getInt(KEY_THREADS, DEFAULT_THREADS).coerceIn(1, MAX_THREADS)
        set(value) = prefs.edit { putInt(KEY_THREADS, value.coerceIn(1, MAX_THREADS)) }

    companion object {
        const val MIN_FONT_SIZE = 18
        const val MAX_FONT_SIZE = 72
        const val DEFAULT_FONT_SIZE = 32
        const val DEFAULT_THREADS = 4
        const val MAX_THREADS = 8

        private const val KEY_FONT_SIZE = "font_size_sp"
        private const val KEY_CORRECTIONS = "corrections"
        private const val KEY_THREADS = "threads"
    }
}

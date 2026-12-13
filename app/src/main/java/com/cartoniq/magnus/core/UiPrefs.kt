package com.cartoniq.magnus.core

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Small comfort settings kept in their own file so they never touch the main preferences. */
object UiPrefs {
    private const val FILE = "magnus_ui"
    var textScale by mutableFloatStateOf(1.1f)   // 0.95 small, 1.1 medium (default), 1.3 large
    var keepScreenOn by mutableStateOf(false)

    fun load(c: Context) {
        val sp = c.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        textScale = sp.getFloat("textScale", 1.1f).coerceIn(0.9f, 1.4f)
        keepScreenOn = sp.getBoolean("keepOn", false)
    }
    fun save(c: Context) {
        c.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putFloat("textScale", textScale).putBoolean("keepOn", keepScreenOn).apply()
    }
}

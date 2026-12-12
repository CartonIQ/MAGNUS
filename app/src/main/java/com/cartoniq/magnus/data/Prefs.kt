package com.cartoniq.magnus.data

data class Prefs(
    val themeMode: Int = 1,        // 0 match phone, 1 light (default), 2 dark
    val onboarded: Boolean = false,
    val accent: Int = 0,
    val degrees: Boolean = true,
    val digits: Int = 12,
    val group: Boolean = false,
    val haptics: Boolean = true,
    val aiModel: String = "claude-sonnet-5-5",
    val favorites: List<String> = listOf("scientific", "finance", "converter"),
    val recents: List<String> = emptyList(),
)

/** Turns [Prefs] into plain key/value pairs and back. Pure Kotlin so the defaults and persistence rules can be unit-tested. */
object PrefsCodec {
    // "theme2" is new on purpose: the old "theme" key defaulted to "match phone" and was written by accident
    // whenever any other setting changed, so it can't tell us what the person actually chose.
    const val KEY_THEME = "theme2"
    const val KEY_ONBOARDED = "onboarded"

    fun toMap(p: Prefs): Map<String, Any> = mapOf(
        KEY_THEME to p.themeMode, KEY_ONBOARDED to p.onboarded, "accent" to p.accent, "deg" to p.degrees,
        "digits" to p.digits, "group" to p.group, "haptics" to p.haptics, "aiModel" to p.aiModel,
        "fav" to p.favorites.joinToString(","), "recent" to p.recents.joinToString(","),
    )

    fun fromMap(m: Map<String, Any?>): Prefs {
        val d = Prefs()
        fun int(k: String, def: Int) = (m[k] as? Int) ?: def
        fun bool(k: String, def: Boolean) = (m[k] as? Boolean) ?: def
        fun list(k: String, def: List<String>) = (m[k] as? String)?.split(',')?.filter { it.isNotBlank() } ?: def
        return Prefs(
            themeMode = int(KEY_THEME, d.themeMode).let { if (it in 0..2) it else d.themeMode }, onboarded = bool(KEY_ONBOARDED, false),
            accent = int("accent", d.accent).coerceIn(0, 3), degrees = bool("deg", d.degrees), digits = int("digits", d.digits),
            group = bool("group", d.group), haptics = bool("haptics", d.haptics),
            aiModel = (m["aiModel"] as? String)?.ifBlank { d.aiModel } ?: d.aiModel,
            favorites = list("fav", d.favorites), recents = list("recent", d.recents),
        )
    }
}

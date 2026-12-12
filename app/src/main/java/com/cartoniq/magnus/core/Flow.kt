package com.cartoniq.magnus.core

/** Small pure rules shared by the activity and the UI (and covered by unit tests). */
object Flow {
    const val THEME_SYSTEM = 0
    const val THEME_LIGHT = 1
    const val THEME_DARK = 2

    /** Light is the default; dark only when chosen, or when "match phone" is chosen and the phone is dark. */
    fun resolveDark(mode: Int, systemDark: Boolean): Boolean = when (mode) {
        THEME_DARK -> true
        THEME_SYSTEM -> systemDark
        else -> false
    }

    /** 0 = splash, 1 = onboarding (first launch only), 2 = the app. */
    fun stage(splashShowing: Boolean, onboarded: Boolean): Int = if (splashShowing) 0 else if (!onboarded) 1 else 2

    /** Onboarding has exactly [count] steps; the user moves one step at a time. */
    fun nextPage(page: Int, count: Int): Int = (page + 1).coerceAtMost(count - 1)
    fun prevPage(page: Int): Int = (page - 1).coerceAtLeast(0)
    fun isLastPage(page: Int, count: Int) = page >= count - 1
}

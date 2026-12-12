package com.cartoniq.magnus.ui.components

import androidx.compose.runtime.staticCompositionLocalOf

/** Lets a tool open another screen by route, e.g. "settings" or "tool/solver". */
val LocalNavigate = staticCompositionLocalOf<(String) -> Unit> { {} }

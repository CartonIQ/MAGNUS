package com.cartoniq.magnus

import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.cartoniq.magnus.core.Flow
import com.cartoniq.magnus.data.Store
import com.cartoniq.magnus.ui.MagnusApp
import com.cartoniq.magnus.viewmodel.AppViewModel

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Start AdMob off the main thread so it never delays startup.
        val appCtx = applicationContext
        Thread { com.google.android.gms.ads.MobileAds.initialize(appCtx) }.start()
        // Paint the window in the saved theme straight away (light by default) so there is no flash of the wrong colour.
        val mode = Store.themeModeNow(this)
        val systemDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val dark = Flow.resolveDark(mode, systemDark)
        window.setBackgroundDrawable(ColorDrawable(if (dark) 0xFF09070D.toInt() else 0xFFFFF4FC.toInt()))
        val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
        com.cartoniq.magnus.core.UiPrefs.load(this)
        if (com.cartoniq.magnus.core.UiPrefs.keepScreenOn) window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent { MagnusApp(vm) }
    }
}

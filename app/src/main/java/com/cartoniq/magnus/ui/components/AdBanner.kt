package com.cartoniq.magnus.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.cartoniq.magnus.core.Brand
import com.cartoniq.magnus.ui.theme.LocalMC
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView

/** One standard AdMob banner (320x50). Loads only when the phone is online and shows nothing otherwise. */
@Composable
fun AdBanner(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val c = LocalMC.current
    val adSize = remember { AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(ctx, (ctx.resources.displayMetrics.let { it.widthPixels / it.density }).toInt()) }
    val adView = remember {
        AdView(ctx).apply {
            setAdSize(adSize)
            adUnitId = Brand.AD_BANNER_UNIT_ID
            loadAd(AdRequest.Builder().build())
        }
    }
    DisposableEffect(adView) { onDispose { adView.destroy() } }
    AndroidView(factory = { adView }, modifier = modifier.fillMaxWidth().height(adSize.height.dp).background(c.bg).border(1.5.dp, c.ink.copy(alpha = 0.6f)))
}

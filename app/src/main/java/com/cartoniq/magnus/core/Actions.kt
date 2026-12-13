package com.cartoniq.magnus.core

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import com.cartoniq.magnus.BuildConfig

/** The one place for brand details and external actions. Only the supplied CartonIQ details are used. */
object Brand {
    const val APP_NAME = "MAGNUS"
    const val TAGLINE = "Beyond Calculation"
    const val FOUNDER = "Mohd Arsh"
    const val FOUNDER_TITLE = "Founder & Independent Android Developer"
    const val COMPANY = "CartonIQ"
    const val LOCATION = "New Delhi, India"
    const val EMAIL = "cartoniq.business@gmail.com"
    const val WEBSITE = "https://cartoniq.runs-at.dev"
    const val GITHUB = "https://github.com/CartonIQ"
    const val PRIVACY_URL = "https://cartoniq.runs-at.dev/Magnus_Privacy/"
    /** Google's TEST banner unit. Replace with your own AdMob banner unit id before publishing. */
    const val AD_BANNER_UNIT_ID = "ca-app-pub-9771662959477951/3114585516"
    const val RATES_PROVIDER_URL = "https://www.exchangerate-api.com"
}

object Actions {
    fun toast(ctx: Context, msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()

    fun copy(ctx: Context, label: String, text: String) {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        toast(ctx, "Copied")
    }

    private fun start(ctx: Context, intent: Intent, missing: String) {
        try { ctx.startActivity(intent) } catch (e: ActivityNotFoundException) { toast(ctx, missing) }
    }

    fun openUrl(ctx: Context, url: String) =
        start(ctx, Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), "No browser app found")

    fun email(ctx: Context, subject: String, body: String = "") {
        val i = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:")
            putExtra(Intent.EXTRA_EMAIL, arrayOf(Brand.EMAIL))
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        start(ctx, i, "No email app found. You can write to ${Brand.EMAIL}")
    }

    fun share(ctx: Context, text: String) {
        val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }
        start(ctx, Intent.createChooser(send, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), "Nothing to share with")
    }

    fun shareApp(ctx: Context) =
        share(ctx, "I use ${Brand.APP_NAME} (${Brand.TAGLINE}), one app with 20+ calculators, by ${Brand.COMPANY}: ${Brand.WEBSITE}")

    fun rate(ctx: Context) {
        val pkg = ctx.packageName
        try {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            openUrl(ctx, "https://play.google.com/store/apps/details?id=$pkg")
        }
    }

    fun reportBug(ctx: Context) {
        val body = "\n\n--- Please describe what happened above this line ---\n" +
            "App: ${Brand.APP_NAME} ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})\n" +
            "Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\n" +
            "Device: ${Build.MANUFACTURER} ${Build.MODEL}\n"
        email(ctx, "${Brand.APP_NAME} bug report", body)
    }

    fun contactSupport(ctx: Context) = email(ctx, "${Brand.APP_NAME} support")
}

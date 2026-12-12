package com.cartoniq.magnus

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews

/** A small home-screen shortcut: tap it to open MAGNUS. Shows nothing personal and makes no network calls. */
class MagnusWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
        for (id in ids) {
            val views = RemoteViews(context.packageName, R.layout.widget_quick)
            if (launch != null) {
                views.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(context, 0, launch, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            }
            manager.updateAppWidget(id, views)
        }
    }
}

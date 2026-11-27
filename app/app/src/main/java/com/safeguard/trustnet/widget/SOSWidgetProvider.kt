package com.safeguard.trustnet.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.safeguard.trustnet.R
import com.safeguard.trustnet.SOSCountdownActivity
import com.safeguard.trustnet.utils.LocaleHelper

/**
 * Home-screen SOS widget. Tapping it opens the same SOS countdown screen as the in-app button
 * (5-second countdown + Undo), so there is no second copy of the SOS logic.
 * Android only allows a tap on a widget to open a screen - that is why the countdown lives there.
 */
class SOSWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (id in appWidgetIds) {
            appWidgetManager.updateAppWidget(id, buildViews(context))
        }
    }

    private fun buildViews(context: Context): RemoteViews {
        val localized = LocaleHelper.wrap(context)
        val views = RemoteViews(context.packageName, R.layout.widget_sos)

        views.setTextViewText(R.id.widgetButton, localized.getString(R.string.widget_title))
        views.setTextViewText(R.id.widgetHint, localized.getString(R.string.widget_hint))

        val intent = Intent(context, SOSCountdownActivity::class.java).apply {
            action = SOSCountdownActivity.ACTION_FROM_WIDGET
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widgetRoot, pendingIntent)
        return views
    }
}

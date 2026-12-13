package id.mrobis.siobimonitor

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/** Widget homescreen: ringkasan status server tanpa membuka aplikasi. */
class StatusWidget : AppWidgetProvider() {
    override fun onUpdate(
        context: Context, manager: AppWidgetManager, ids: IntArray
    ) {
        ids.forEach { update(context, manager, it) }
    }

    companion object {
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, StatusWidget::class.java))
            ids.forEach { update(context, manager, it) }
        }

        private fun update(
            context: Context, manager: AppWidgetManager, id: Int
        ) {
            val prefs = context.getSharedPreferences(
                "widget", Context.MODE_PRIVATE)
            val views = RemoteViews(context.packageName,
                R.layout.widget_status)
            views.setTextViewText(R.id.widget_body,
                prefs.getString("body", "Buka aplikasi untuk memuat status."))
            views.setTextViewText(R.id.widget_time,
                prefs.getString("time", ""))
            val open = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.widget_title, open)
            views.setOnClickPendingIntent(R.id.widget_body, open)
            manager.updateAppWidget(id, views)
        }
    }
}

package com.sakura.agent

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/** Intent actions shared by the launcher shortcuts, the home-screen widget and MainActivity. */
object QuickActions {
    const val CHAT = "com.sakura.agent.CHAT"
    const val DICTATE = "com.sakura.agent.DICTATE"
    const val SEARCH = "com.sakura.agent.SEARCH"
    fun valid(action: String?): String? = action?.takeIf { it == CHAT || it == DICTATE || it == SEARCH }
}

/** Home-screen widget: three taps into Sakura. It holds no data and has no network access. */
class SakuraWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { manager.updateAppWidget(it, views(context)) }
    }

    private fun views(context: Context): RemoteViews = RemoteViews(context.packageName, R.layout.widget_sakura).apply {
        setOnClickPendingIntent(R.id.widget_avatar, open(context, QuickActions.CHAT, 1))
        setOnClickPendingIntent(R.id.widget_chat, open(context, QuickActions.CHAT, 2))
        setOnClickPendingIntent(R.id.widget_dictate, open(context, QuickActions.DICTATE, 3))
        setOnClickPendingIntent(R.id.widget_search, open(context, QuickActions.SEARCH, 4))
    }

    private fun open(context: Context, action: String, code: Int): PendingIntent = PendingIntent.getActivity(
        context, code,
        Intent(context, MainActivity::class.java).setAction(action)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
}

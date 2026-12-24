package com.example.prayertimes

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/** আজকের কাজের তালিকার উইজেট; তালিকায় ট্যাপ = আজকের দিনের ভিউ, ＋ = নতুন কাজ */
class TaskWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { update(context, manager, it) }
    }

    override fun onEnabled(context: Context) { PrayerWidgetProvider.schedule(context) }

    companion object {
        fun update(ctx: Context, mgr: AppWidgetManager, id: Int) {
            val views = RemoteViews(ctx.packageName, R.layout.task_widget)
            views.setImageViewBitmap(R.id.task_img, TaskWidgetRenderer.render(ctx))
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            val open = Intent(ctx, MainActivity::class.java).putExtra("mode", "day")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            val add = Intent(ctx, MainActivity::class.java).putExtra("mode", "day").putExtra("add", true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            views.setOnClickPendingIntent(R.id.task_img, PendingIntent.getActivity(ctx, 2000 + id * 2, open, flags))
            views.setOnClickPendingIntent(R.id.task_add, PendingIntent.getActivity(ctx, 2001 + id * 2, add, flags))
            mgr.updateAppWidget(id, views)
        }
    }
}

package com.example.prayertimes

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.RemoteViews

/** আজকের কাজের উইজেট: বড় ঘড়ি, তারিখ, স্ক্রলযোগ্য তালিকা (প্রতি সারিতে ✎ ও ✓), ＋ নতুন কাজ */
class TaskWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { update(context, manager, it) }
        PrayerWidgetProvider.schedule(context)
    }

    override fun onEnabled(context: Context) { PrayerWidgetProvider.schedule(context) }

    companion object {
        fun update(ctx: Context, mgr: AppWidgetManager, id: Int) {
            val s = WidgetRenderer.snap(ctx)
            val views = RemoteViews(ctx.packageName, R.layout.task_widget)
            views.setTextViewText(R.id.task_date, WidgetRenderer.bn("আজ ${s.d} ${WidgetRenderer.MONTHS[s.m - 1]}"))
            views.setTextViewText(R.id.task_next, "পরবর্তী: ${s.nextName} · ${WidgetRenderer.durShort(s.left)} বাকি")

            val svc = Intent(ctx, TaskListService::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            svc.data = Uri.parse(svc.toUri(Intent.URI_INTENT_SCHEME))
            views.setRemoteAdapter(R.id.task_list, svc)
            views.setEmptyView(R.id.task_list, R.id.task_empty)

            val mutable = if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
            val tmpl = Intent(ctx, TaskActionActivity::class.java)
            views.setPendingIntentTemplate(
                R.id.task_list,
                PendingIntent.getActivity(ctx, 3000 + id, tmpl, PendingIntent.FLAG_UPDATE_CURRENT or mutable)
            )

            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            val open = Intent(ctx, MainActivity::class.java).putExtra("mode", "day")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            val add = Intent(ctx, MainActivity::class.java).putExtra("mode", "day").putExtra("add", true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            views.setOnClickPendingIntent(R.id.task_head, PendingIntent.getActivity(ctx, 2000 + id * 2, open, flags))
            views.setOnClickPendingIntent(R.id.task_add, PendingIntent.getActivity(ctx, 2001 + id * 2, add, flags))

            mgr.updateAppWidget(id, views)
            mgr.notifyAppWidgetViewDataChanged(id, R.id.task_list)
        }
    }
}

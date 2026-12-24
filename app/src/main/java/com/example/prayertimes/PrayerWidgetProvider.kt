package com.example.prayertimes

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.widget.RemoteViews

/** নামাজ + কাজের সময়রেখার উইজেট; ট্যাপে সপ্তাহের ভিউ খোলে */
class PrayerWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { update(context, manager, it) }
    }

    override fun onEnabled(context: Context) { schedule(context) }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) refreshAll(context)
    }

    companion object {
        const val ACTION_REFRESH = "com.example.prayertimes.REFRESH"
        private const val EVERY_MS = 15 * 60 * 1000L

        private fun refreshIntent(ctx: Context): PendingIntent {
            val i = Intent(ctx, PrayerWidgetProvider::class.java).setAction(ACTION_REFRESH)
            return PendingIntent.getBroadcast(ctx, 0, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }

        fun schedule(ctx: Context) {
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.setInexactRepeating(AlarmManager.ELAPSED_REALTIME, SystemClock.elapsedRealtime() + EVERY_MS, EVERY_MS, refreshIntent(ctx))
        }

        /** দুই উইজেটই হালনাগাদ করে; কোনোটি না থাকলে টাইমার বন্ধ */
        fun refreshAll(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx)
            val p = mgr.getAppWidgetIds(ComponentName(ctx, PrayerWidgetProvider::class.java))
            val t = mgr.getAppWidgetIds(ComponentName(ctx, TaskWidgetProvider::class.java))
            p.forEach { update(ctx, mgr, it) }
            t.forEach { TaskWidgetProvider.update(ctx, mgr, it) }
            if (p.isEmpty() && t.isEmpty()) {
                (ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(refreshIntent(ctx))
            }
        }

        private fun update(ctx: Context, mgr: AppWidgetManager, id: Int) {
            val views = RemoteViews(ctx.packageName, R.layout.widget)
            views.setImageViewBitmap(R.id.widget_img, WidgetRenderer.render(ctx))
            val open = Intent(ctx, MainActivity::class.java).putExtra("mode", "week")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            val pi = PendingIntent.getActivity(ctx, 1000 + id, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.widget_img, pi)
            mgr.updateAppWidget(id, views)
        }
    }
}

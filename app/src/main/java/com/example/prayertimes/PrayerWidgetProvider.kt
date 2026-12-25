package com.example.prayertimes

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews

/** ছোট উইজেট: ঘড়ি + "এখন"-কে মাঝে রেখে ৪৮ ঘণ্টার নামাজ ও কাজের সময়রেখা; ‹ › দিয়ে সরানো যায় */
class PrayerWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { update(context, manager, it) }
        schedule(context)
    }

    override fun onEnabled(context: Context) { schedule(context) }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_SHIFT -> {
                if (intent.getBooleanExtra("reset", false)) Prefs.setShift(context, 0)
                else Prefs.setShift(context, Prefs.shift(context) + intent.getIntExtra("delta", 0))
                refreshAll(context)
            }
            ACTION_REFRESH, Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> refreshAll(context)
        }
    }

    companion object {
        const val ACTION_REFRESH = "com.example.prayertimes.REFRESH"
        const val ACTION_SHIFT = "com.example.prayertimes.SHIFT"

        private fun refreshIntent(ctx: Context): PendingIntent {
            val i = Intent(ctx, PrayerWidgetProvider::class.java).setAction(ACTION_REFRESH)
            return PendingIntent.getBroadcast(ctx, 0, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }

        /** পরের মিনিটের শুরুতে আবার হালনাগাদ; প্রতিবার নিজেকে পরের মিনিটের জন্য সাজায় */
        fun schedule(ctx: Context) {
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val at = (System.currentTimeMillis() / 60000L + 1) * 60000L
            val pi = refreshIntent(ctx)
            try {
                if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                    am.setAndAllowWhileIdle(AlarmManager.RTC, at, pi)
                } else {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC, at, pi)
                }
            } catch (e: SecurityException) {
                am.setAndAllowWhileIdle(AlarmManager.RTC, at, pi)
            }
        }

        /** দুই উইজেটই হালনাগাদ; কোনোটি না থাকলে টাইমার বন্ধ */
        fun refreshAll(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx)
            val p = mgr.getAppWidgetIds(ComponentName(ctx, PrayerWidgetProvider::class.java))
            val t = mgr.getAppWidgetIds(ComponentName(ctx, TaskWidgetProvider::class.java))
            p.forEach { update(ctx, mgr, it) }
            t.forEach { TaskWidgetProvider.update(ctx, mgr, it) }
            try { Reminders.cleanup(ctx); Reminders.reschedule(ctx) } catch (e: Exception) { }
            if (p.isEmpty() && t.isEmpty()) {
                (ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(refreshIntent(ctx))
            } else {
                schedule(ctx)
            }
        }

        private fun shiftPi(ctx: Context, code: Int, delta: Int, reset: Boolean): PendingIntent {
            val i = Intent(ctx, PrayerWidgetProvider::class.java).setAction(ACTION_SHIFT)
                .putExtra("delta", delta).putExtra("reset", reset)
            return PendingIntent.getBroadcast(ctx, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }

        private fun update(ctx: Context, mgr: AppWidgetManager, id: Int) {
            val s = WidgetRenderer.snap(ctx)
            val views = RemoteViews(ctx.packageName, R.layout.widget)
            views.setTextViewText(R.id.pw_date, WidgetRenderer.bn("আজ ${s.d} ${WidgetRenderer.MONTHS[s.m - 1]}"))
            views.setTextViewText(R.id.pw_info, "পরবর্তী: ${s.nextName} · ${WidgetRenderer.durShort(s.left)} বাকি")
            views.setImageViewBitmap(R.id.widget_img, WidgetRenderer.render(ctx))
            val open = Intent(ctx, MainActivity::class.java).putExtra("mode", "week")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            val pi = PendingIntent.getActivity(ctx, 1000 + id, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.widget_img, pi)
            views.setOnClickPendingIntent(R.id.pw_back, shiftPi(ctx, 4000 + id * 3, -6, false))
            views.setOnClickPendingIntent(R.id.pw_reset, shiftPi(ctx, 4001 + id * 3, 0, true))
            views.setOnClickPendingIntent(R.id.pw_fwd, shiftPi(ctx, 4002 + id * 3, 6, false))
            mgr.updateAppWidget(id, views)
        }
    }
}

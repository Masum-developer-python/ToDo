package com.example.prayertimes

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.RemoteViews

/** একত্রিত উইজেট (৫×৩): ঘড়ি, তারিখ, সময়রেখার গ্রাফ এবং নিচে কাজের তালিকা */
class TaskWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { update(context, manager, it) }
        PrayerWidgetProvider.schedule(context)
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, newOptions: android.os.Bundle) {
        update(context, manager, id)
    }

    override fun onEnabled(context: Context) { PrayerWidgetProvider.schedule(context) }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_SCROLL) {
            val n = TaskRows.build(context).size
            val np = (Prefs.listPos(context) + intent.getIntExtra("delta", 0)).coerceIn(0, Math.max(0, n - 1))
            Prefs.setListPos(context, np)
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, TaskWidgetProvider::class.java))
            val rv = RemoteViews(context.packageName, R.layout.task_widget)
            rv.setScrollPosition(R.id.task_list, np)
            mgr.partiallyUpdateAppWidget(ids, rv)
        }
    }

    companion object {
        const val ACTION_SCROLL = "com.example.prayertimes.LIST_SCROLL"

        private fun scrollPi(ctx: Context, code: Int, delta: Int): PendingIntent {
            val i = Intent(ctx, TaskWidgetProvider::class.java).setAction(ACTION_SCROLL).putExtra("delta", delta)
            return PendingIntent.getBroadcast(ctx, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }

        fun update(ctx: Context, mgr: AppWidgetManager, id: Int) {
            val s = WidgetRenderer.snap(ctx)
            val v = RemoteViews(ctx.packageName, R.layout.task_widget)
            v.setTextViewText(R.id.tw_day, WidgetRenderer.bn("${s.d} ${WidgetRenderer.MONTHS[s.m - 1]}"))
            v.setTextViewText(R.id.tw_wd, WidgetRenderer.weekday(s.iso))
            v.setTextViewText(R.id.tw_next, "পরবর্তী: ${s.nextName.replace(" (হানাফী)", " হা").replace(" (শাফিঈ)", " শা")} · ${WidgetRenderer.durShort(s.left)} বাকি")
            val nt = TaskRows.build(ctx).firstOrNull { it.task != null }?.task
            val nn = Planner.notes(ctx, s.iso).size
            v.setTextViewText(R.id.tw_task,
                (if (nn > 0) WidgetRenderer.bn("◆$nn · ") else "") +
                    (if (nt != null) "কাজ: " + WidgetRenderer.bn(nt.at) + " " +
                        WidgetRenderer.clip(nt.job.short.ifEmpty { nt.job.title }) else ""))
            val o = mgr.getAppWidgetOptions(id)
            val wDp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0).let { if (it <= 0) 330 else it }
            val hDp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0).let { if (it <= 0) 300 else it }
            // বড় করলে ঘড়ি বড় হয়; নিচের স্থির সারি ~৮০dp ও ▲▼ সারি ~৬৮dp বাদে বাকিটা গ্রাফ : তালিকা = ১ : ১.৬
            val f = Math.max(1.0, Math.min(1.3, Math.min(hDp / 300.0, wDp / 330.0)))
            val sp = android.util.TypedValue.COMPLEX_UNIT_SP
            v.setTextViewTextSize(R.id.tw_clock, sp, (64.0 * f).toFloat())
            v.setTextViewTextSize(R.id.tw_sec, sp, (30.0 * f).toFloat())
            v.setTextViewTextSize(R.id.tw_day, sp, (14.0 * f).toFloat())
            val avail = hDp - 12.0 - (14.0 + 64.0 * f) - 80.0 - 68.0
            val graphH = Math.max(60.0, avail * 0.385)
            val ratio = (graphH / (wDp - 12.0)).coerceIn(0.2, 0.9)
            v.setImageViewBitmap(R.id.tw_img, WidgetRenderer.render(ctx, 420, ratio))

            val svc = Intent(ctx, TaskListService::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            svc.data = Uri.parse(svc.toUri(Intent.URI_INTENT_SCHEME))
            v.setRemoteAdapter(R.id.task_list, svc)
            v.setEmptyView(R.id.task_list, R.id.task_empty)
            val mutable = if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
            v.setPendingIntentTemplate(
                R.id.task_list,
                PendingIntent.getActivity(ctx, 3000 + id, Intent(ctx, TaskActionActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or mutable)
            )
            val pos = Prefs.listPos(ctx)
            if (pos > 0) v.setScrollPosition(R.id.task_list, pos)

            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            val open = Intent(ctx, MainActivity::class.java).putExtra("mode", "day")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            val add = Intent(ctx, MainActivity::class.java).putExtra("mode", "day").putExtra("add", true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            v.setOnClickPendingIntent(R.id.tw_img, PendingIntent.getActivity(ctx, 2000 + id * 2, open, flags))
            v.setOnClickPendingIntent(R.id.tw_add, PendingIntent.getActivity(ctx, 2001 + id * 2, add, flags))
            v.setOnClickPendingIntent(R.id.tw_back, PrayerWidgetProvider.shiftPi(ctx, 5000 + id * 4, -6, false))
            v.setOnClickPendingIntent(R.id.tw_reset, PrayerWidgetProvider.shiftPi(ctx, 5001 + id * 4, 0, true))
            v.setOnClickPendingIntent(R.id.tw_clock, PrayerWidgetProvider.shiftPi(ctx, 5001 + id * 4, 0, true))
            v.setOnClickPendingIntent(R.id.tw_fwd, PrayerWidgetProvider.shiftPi(ctx, 5002 + id * 4, 6, false))
            v.setOnClickPendingIntent(R.id.tw_up, scrollPi(ctx, 6000 + id * 2, -2))
            v.setOnClickPendingIntent(R.id.tw_down, scrollPi(ctx, 6001 + id * 2, 2))

            // নিচের স্থির সারি: খরচ (আজ ও এ মাসের সারাংশসহ) · কাজ যোগ · ক্যালকুলেটর
            fun put(sb: android.text.SpannableStringBuilder, txt: String, dip: Int, bold: Boolean) {
                val st = sb.length
                sb.append(txt)
                sb.setSpan(android.text.style.AbsoluteSizeSpan(dip, true), st, sb.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                if (bold) sb.setSpan(android.text.style.StyleSpan(android.graphics.Typeface.BOLD), st, sb.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            val (_, outM, _) = Planner.fin(ctx, s.iso)
            val outD = Planner.outOn(ctx, s.iso)
            val cost = android.text.SpannableStringBuilder()
            put(cost, "💰 খরচ\n", 17, true)
            put(cost, "আজ " + WidgetRenderer.money(outD) + "\n", 15, true)
            put(cost, "এ মাসে " + WidgetRenderer.money(outM), 13, false)
            v.setTextViewText(R.id.tw_cost, cost)
            val addT = android.text.SpannableStringBuilder()
            put(addT, "＋\n", 30, true)
            put(addT, "কাজ যোগ", 15, true)
            v.setTextViewText(R.id.tw_add, addT)
            val calcT = android.text.SpannableStringBuilder()
            put(calcT, "🧮\n", 26, false)
            put(calcT, "ক্যালকুলেটর", 13, true)
            v.setTextViewText(R.id.tw_calc, calcT)
            // রানিং/থেমে থাকা ডকুমেন্ট: থাকলে বোতাম; চাপলে অ্যাপ খুলে ঠিক আগের জায়গা থেকে
            if (Prefs.docRun(ctx).isNotEmpty()) {
                v.setViewVisibility(R.id.tw_doc, android.view.View.VISIBLE)
                val docT = android.text.SpannableStringBuilder()
                put(docT, "📄⏸\n", 22, true)
                put(docT, "ডকুমেন্ট", 13, true)
                v.setTextViewText(R.id.tw_doc, docT)
                v.setOnClickPendingIntent(R.id.tw_doc, PendingIntent.getActivity(ctx, 2300 + id,
                    Intent(ctx, MainActivity::class.java).putExtra("mode", "day").putExtra("resume", true)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP), flags))
            } else v.setViewVisibility(R.id.tw_doc, android.view.View.GONE)
            fun quick(code: Int, q: String) = PendingIntent.getActivity(ctx, code,
                Intent(ctx, MainActivity::class.java).putExtra("mode", "day").putExtra("quick", q)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP), flags)
            v.setOnClickPendingIntent(R.id.tw_cost, quick(2101 + id * 2, "cost"))
            // ক্যালকুলেটর: হোম-স্ক্রিনের ওপর ভাসমান ছোট ডায়ালগ (পুরো অ্যাপ না খুলেই)
            v.setOnClickPendingIntent(R.id.tw_calc, PendingIntent.getActivity(ctx, 2200 + id,
                Intent(ctx, CalcActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), flags))

            mgr.updateAppWidget(id, v)
            mgr.notifyAppWidgetViewDataChanged(id, R.id.task_list)
        }
    }
}

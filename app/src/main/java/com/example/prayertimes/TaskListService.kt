package com.example.prayertimes

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService

/**
 * বড় উইজেটের তালিকা। প্রতি সারিতে বাঁ ৬০% নাম ও সময়, ডান ৪০%-এ বাম থেকে পরপর ৫টি স্থির ঘর:
 * - নামাজ: ১ ✓✓ মসজিদে, ২ ✓ জামাত, ৩ লাল ✓ একাকি, ৪ সবুজ ✗ কাজা, ৫ লাল ✗ পড়া হয়নি
 * - অন্য কাজ: ১ ✎ সম্পাদনা, ২ ডকুমেন্ট (শুধু কার্ড থাকলে), ৩ —, ৪ ✗ অনুপস্থিত/অফ, ৫ ✓ শেষ/উপস্থিত
 * - নমনীয় নোট: ১ ✎, ৩ ঘড়ি (মিনিট বাছাই), ৫ ✓ একবার শেষ
 * - মূল কাজে নামের আগে ▾/▸: ভেতরের ছোট কাজ দেখান/লুকান
 */
class TaskListService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        Factory(applicationContext, intent.getIntExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, 0))

    class Factory(private val ctx: Context, private val wid: Int) : RemoteViewsFactory {
        private var sc = 1.0f
        private var rows: List<TaskRows.Row> = emptyList()
        private var today = ""
        private var lidx: org.json.JSONObject? = null
        private var ldates: org.json.JSONObject? = null
        private var nowH = 0.0
        private val slots = intArrayOf(R.id.s1, R.id.s2, R.id.s3, R.id.s4, R.id.s5)

        override fun onCreate() {}

        override fun onDataSetChanged() {
            val sn = WidgetRenderer.snap(ctx)
            today = sn.iso
            // উইজেট বড় করলে তালিকার লেখা ও বোতামও বড় (১.০ – ১.৪ গুণ)
            try {
                val o = android.appwidget.AppWidgetManager.getInstance(ctx).getAppWidgetOptions(wid)
                val w = o.getInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0).let { if (it <= 0) 330 else it }
                val hh = o.getInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0).let { if (it <= 0) 230 else it }
                sc = Math.max(1.0, Math.min(1.4, Math.min(hh / 230.0, w / 330.0))).toFloat()
            } catch (e: Exception) { sc = 1.0f }
            nowH = sn.now
            lidx = Planner.lessonIdx(ctx)
            ldates = Planner.lessonDates(ctx)
            rows = TaskRows.build(ctx)
        }

        override fun onDestroy() {}

        override fun getCount(): Int = rows.size

        /** i-তম ঘরে আইকন (null হলে ফাঁকা কিন্তু জায়গা ধরে রাখে) */
        private fun slot(rv: RemoteViews, i: Int, icon: Int?, desc: String = "", fill: Intent? = null, tint: String? = null) {
            val id = slots[i]
            if (icon == null) {
                rv.setViewVisibility(id, View.INVISIBLE)
                return
            }
            rv.setViewVisibility(id, View.VISIBLE)
            rv.setImageViewResource(id, icon)
            rv.setContentDescription(id, desc)
            if (tint != null) rv.setInt(id, "setColorFilter", Color.parseColor(tint))
            if (fill != null) rv.setOnClickFillInIntent(id, fill)
        }

        private fun scaleRow(rv: RemoteViews) {
            if (sc <= 1.01f) return
            val sp = android.util.TypedValue.COMPLEX_UNIT_SP
            rv.setTextViewTextSize(R.id.item_title, sp, 15.5f * sc)
            rv.setTextViewTextSize(R.id.item_time, sp, 11.5f * sc)
            rv.setTextViewTextSize(R.id.item_dot, sp, 15f * sc)
            rv.setTextViewTextSize(R.id.item_arrow, sp, 17f * sc)
            if (android.os.Build.VERSION.SDK_INT >= 31) {
                for (id in slots) rv.setViewLayoutHeight(id, 36f * sc, android.util.TypedValue.COMPLEX_UNIT_DIP)
            }
        }

        private fun act(op: String, id: String = "", date: String = "", v: String = ""): Intent =
            Intent().putExtra("op", op).putExtra("id", id).putExtra("date", date).putExtra("v", v)

        /** ওই কাজের ওই তারিখের (বা তারিখহীন) ক্লাস কার্ড আছে কি */
        private fun hasCard(job: String, date: String): Boolean {
            val a = ldates?.optJSONArray(job)
            if (a != null) {
                for (i in 0 until a.length()) {
                    val v = a.optString(i)
                    if (v == "*" || v == date) return true
                }
                return false
            }
            return (lidx?.optInt(job, 0) ?: 0) > 0
        }

        private fun taskRow(): RemoteViews = RemoteViews(ctx.packageName, R.layout.task_item).apply {
            setViewVisibility(R.id.item_arrow, View.INVISIBLE)
            setTextViewText(R.id.item_arrow, "")
            setViewVisibility(R.id.item_indent, View.GONE)
        }

        override fun getViewAt(position: Int): RemoteViews {
            val r = rows[position]
            val pr = r.pray
            val tk = r.task
            val nt = r.note

            // ---- নৈমিত্তিক কাজ ----
            if (nt != null) {
                val key = nt.id + "|" + nt.a
                if (Prefs.noteOpen(ctx) == key) {
                    val rv = RemoteViews(ctx.packageName, R.layout.note_minutes)
                    rv.setTextViewText(R.id.nm_name, nt.text + " · মিনিট?")
                    fun m(id: Int, min: Int) = rv.setOnClickFillInIntent(id, act("note_min", nt.id, nt.a, min.toString()))
                    m(R.id.nm_5, 5); m(R.id.nm_10, 10); m(R.id.nm_15, 15); m(R.id.nm_30, 30)
                    rv.setOnClickFillInIntent(R.id.nm_x, act("note_close"))
                    return rv
                }
                val rv = taskRow()
                scaleRow(rv)
                rv.setTextViewText(R.id.item_dot, "◆")
                rv.setTextColor(R.id.item_dot, Color.parseColor("#00796b"))
                rv.setTextViewText(R.id.item_time, WidgetRenderer.bn("সময় নেই · ${nt.done}/${nt.times} বার · ${nt.part}/${nt.mins} মি"))
                rv.setTextViewText(R.id.item_title, nt.text)
                val q = act("quick", v = "note")
                slot(rv, 0, R.drawable.ic_edit, "ছোট নোট ফর্ম", q)
                slot(rv, 1, null)
                slot(rv, 2, R.drawable.ic_clock, "কত মিনিট করলেন", act("note_open", nt.id, nt.a))
                slot(rv, 3, null)
                slot(rv, 4, R.drawable.ic_check, "একবার শেষ", act("note_done", nt.id, nt.a))
                rv.setOnClickFillInIntent(R.id.item_text, q)
                return rv
            }

            // ---- নামাজ: পাঁচটি অপশন পরপর ----
            if (pr != null) {
                val rv = taskRow()
                scaleRow(rv)
                val day = if (pr.date == today) "" else " (গতকাল)"
                rv.setTextViewText(R.id.item_dot, "◉")
                rv.setTextColor(R.id.item_dot, pr.color)
                rv.setTextViewText(R.id.item_time, WidgetRenderer.h12(pr.a, false) + "–" + WidgetRenderer.h12(pr.b, false))
                rv.setTextViewText(R.id.item_title, pr.name + " নামাজ" + day)
                fun f(v: String) = act("pray_set", pr.key, pr.date, v)
                slot(rv, 0, R.drawable.ic_check2, "মসজিদে জামাত", f("m"))
                slot(rv, 1, R.drawable.ic_check, "কয়েকজনে জামাত", f("g"))
                slot(rv, 2, R.drawable.ic_tick_r, "একাকি", f("s"))
                slot(rv, 3, R.drawable.ic_cross_g, "কাজা পড়া হয়েছে", f("q"))
                slot(rv, 4, R.drawable.ic_cross_r, "পড়া হয়নি", f("x"))
                return rv
            }

            // ---- সময়ের কাজ: সাধারণ / মূল / ছোট ----
            val rv = taskRow()
            scaleRow(rv)
            val it = tk!!
            val time = it.at + (if (it.end.isNotEmpty()) "–" + it.end else "")
            val isParent = it.job.parent
            val isSub = r.parentTitle.isNotEmpty()
            rv.setTextViewText(R.id.item_dot, if (isParent) "■" else "●")
            rv.setTextColor(R.id.item_dot, it.job.color)
            rv.setTextViewText(R.id.item_time, WidgetRenderer.bn(time))
            // তালিকায় সংক্ষিপ্ত নামই (না থাকলে শিরোনাম) + দিনের ট্যাগ
            val tg = it.job.tags[it.date]
            val nm = it.job.short.ifEmpty { it.job.title } + (if (tg.isNullOrEmpty()) "" else " · $tg")
            rv.setTextViewText(R.id.item_title, nm + (if (isParent && it.status == "done") " ✓" else ""))
            if (isParent && r.hasVisibleChildren) {
                rv.setViewVisibility(R.id.item_arrow, View.VISIBLE)
                rv.setTextViewText(R.id.item_arrow, if (r.expanded) "▾" else "▸")
                rv.setOnClickFillInIntent(R.id.item_arrow, act("toggle", it.sid, today, if (r.expanded) "0" else "1"))
            }

            val edit = act("edit", it.job.id, it.date)
            slot(rv, 0, R.drawable.ic_edit, "সম্পাদনা", edit)
            // ডকুমেন্ট: কাজে ক্লাস কার্ড সেট থাকলেই; শুরুর ৫ মিনিট আগে থেকে কমলা
            if (hasCard(it.job.id, it.date)) {
                val endH = it.endH ?: (it.startH + 1.0)
                val hot = nowH >= it.startH - 5.0 / 60.0 && nowH <= endH
                slot(rv, 1, R.drawable.ic_doc, "ক্লাস কার্ড ও রেফারেন্স", act("lesson", it.job.id), if (hot) "#E65100" else "#5C6B8A")
            } else slot(rv, 1, null)
            slot(rv, 2, null)
            val canMark = !isSub || r.parentDone
            if (canMark) {
                slot(rv, 3, R.drawable.ic_cross_r, if (isParent) "অনুপস্থিত" else if (isSub) "অফ গেছে" else "বাদ", act("skip", it.sid, it.date))
            } else slot(rv, 3, null)
            if (canMark) {
                slot(rv, 4, R.drawable.ic_check, if (isParent) "উপস্থিত" else if (isSub) "হয়েছে" else "শেষ", act("done", it.sid, it.date))
            } else slot(rv, 4, null)
            rv.setOnClickFillInIntent(R.id.item_text, edit)
            return rv
        }

        override fun getLoadingView(): RemoteViews? = null
        override fun getViewTypeCount(): Int = 2
        override fun getItemId(position: Int): Long = position.toLong()
        override fun hasStableIds(): Boolean = false
    }
}

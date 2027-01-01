package com.example.prayertimes

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService

/**
 * উইজেটের তালিকা (বড় বোতাম, পুরো চওড়া সারি)।
 * চিহ্ন (গ্রাফের রঙে): রম্বস = নৈমিত্তিক, বৃত্ত = নিয়মিত কাজ, বর্গ = নামাজ।
 * - নামাজ: নামের নিচে আলাদা সারিতে ৫টি বোতাম (মসজিদে জামাত, জামাত, একাকি, কাজা, পড়া হয়নি)
 * - নিয়মিত কাজ: ডানে [📄 ক্লাস কার্ড, থাকলে] [✗ বাদ/অনুপস্থিত/অফ] [✓ শেষ/উপস্থিত/হয়েছে]; নামে চাপলে সম্পাদনা
 * - নৈমিত্তিক: "০/১০ মি · ০/২ বার"; ডানে [⏱ মিনিট বাছাই] [✓ একবার শেষ]; নামে চাপলে ফর্ম
 * - মূল কাজে নামের আগে ▾/▸: ভেতরের ছোট কাজ দেখান/লুকান
 * - আজকের বাকি কাজ ৫টির কম হলে (বা না থাকলে) সামনের দিনের সাধারণ কাজ "আগামীকাল · সময়" লেবেলে যোগ হয়; নামাজ শুধু আজকের
 */
class TaskListService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        Factory(applicationContext, intent.getIntExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, 0))

    class Factory(private val ctx: Context, private val wid: Int) : RemoteViewsFactory {
        private var rows: List<TaskRows.Row> = emptyList()
        private var today = ""
        private var lidx: org.json.JSONObject? = null
        private var ldates: org.json.JSONObject? = null
        private var nowH = 0.0
        private val slots = intArrayOf(R.id.s1, R.id.s2, R.id.s3)
        private val pslots = intArrayOf(R.id.p1, R.id.p2, R.id.p3, R.id.p4, R.id.p5)

        override fun onCreate() {}

        override fun onDataSetChanged() {
            val sn = WidgetRenderer.snap(ctx)
            today = sn.iso
            nowH = sn.now
            lidx = Planner.lessonIdx(ctx)
            ldates = Planner.lessonDates(ctx)
            rows = TaskRows.build(ctx)
        }

        override fun onDestroy() {}

        override fun getCount(): Int = rows.size

        /** বোতাম: সাদা আইকন + রঙিন পটভূমি */
        private fun btn(rv: RemoteViews, id: Int, icon: Int, bg: Int, desc: String, fill: Intent?) {
            rv.setViewVisibility(id, View.VISIBLE)
            rv.setImageViewResource(id, icon)
            rv.setInt(id, "setBackgroundResource", bg)
            rv.setContentDescription(id, desc)
            if (fill != null) rv.setOnClickFillInIntent(id, fill)
        }

        private fun mark(rv: RemoteViews, shape: Int, color: Int) {
            rv.setImageViewResource(R.id.item_mark, shape)
            rv.setInt(R.id.item_mark, "setColorFilter", color)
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

        /** সামনের দিনের লেবেল: আগামীকাল, নয়তো "বার + তারিখ" */
        private fun dayLabel(d: String): String =
            if (d == Planner.shiftDate(today, 1)) "আগামীকাল"
            else WidgetRenderer.weekday(d) + " " + WidgetRenderer.bn(d.substring(8, 10).toInt().toString())

        private fun taskRow(): RemoteViews = RemoteViews(ctx.packageName, R.layout.task_item).apply {
            setViewVisibility(R.id.item_arrow, View.GONE)
        }

        override fun getViewAt(position: Int): RemoteViews {
            val r = rows[position]
            val pr = r.pray
            val tk = r.task
            val nt = r.note

            // ---- নৈমিত্তিক কাজ (রম্বস) ----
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
                mark(rv, R.drawable.mk_rhombus, Color.parseColor("#00796b"))
                rv.setTextViewText(R.id.item_title, nt.text)
                // শুধু: কত মিনিটের মধ্যে কত মিনিট, কতবারের মধ্যে কতবার
                rv.setTextViewText(R.id.item_time, WidgetRenderer.bn("${nt.part}/${nt.mins} মি · ${nt.done}/${nt.times} বার" + (if (nt.pageGoal > 0) " · ${nt.pages}/${nt.pageGoal} পৃ" else "")))
                val q = act("quick", v = "note")
                rv.setOnClickFillInIntent(R.id.item_text, q)
                // ডকুমেন্ট/নোট যোগ করা থাকলে ডকুমেন্টের বোতাম (অ্যাপের 📄/🗒-এর মতো)
                if (nt.hasDocs) btn(rv, R.id.s1, R.drawable.w_doc, R.drawable.btn_doc, "ডকুমেন্ট ও নোট খুলুন", act("note_doc", nt.id))
                else rv.setViewVisibility(R.id.s1, View.GONE)
                btn(rv, R.id.s2, R.drawable.w_clock, R.drawable.btn_clock, "কত মিনিট করলেন", act("note_open", nt.id, nt.a))
                btn(rv, R.id.s3, R.drawable.w_check, R.drawable.btn_ok, "একবার শেষ", act("note_done", nt.id, nt.a))
                return rv
            }

            // ---- নামাজ (বর্গ): নামের নিচে ৫টি বড় বোতাম ----
            if (pr != null) {
                val rv = RemoteViews(ctx.packageName, R.layout.task_item_pray)
                mark(rv, R.drawable.mk_square, pr.color)
                val day = if (pr.date == today) "" else " (গতকাল)"
                rv.setTextViewText(R.id.item_title, pr.name + day)
                rv.setTextViewText(R.id.item_time, WidgetRenderer.h12(pr.a, false) + "–" + WidgetRenderer.h12(pr.b, false))
                fun f(v: String) = act("pray_set", pr.key, pr.date, v)
                btn(rv, pslots[0], R.drawable.w_check2, R.drawable.btn_m, "মসজিদে জামাত", f("m"))
                btn(rv, pslots[1], R.drawable.w_check, R.drawable.btn_g, "কয়েকজনে জামাত", f("g"))
                btn(rv, pslots[2], R.drawable.w_check, R.drawable.btn_s, "একাকি", f("s"))
                btn(rv, pslots[3], R.drawable.w_cross, R.drawable.btn_q, "কাজা পড়া হয়েছে", f("q"))
                btn(rv, pslots[4], R.drawable.w_cross, R.drawable.btn_x, "পড়া হয়নি", f("x"))
                return rv
            }

            // ---- সময়ের কাজ (বৃত্ত): সাধারণ / মূল / ছোট ----
            val rv = taskRow()
            val it = tk!!
            val time = it.at + (if (it.end.isNotEmpty()) "–" + it.end else "")
            val isParent = it.job.parent
            val isSub = r.parentTitle.isNotEmpty()
            mark(rv, R.drawable.mk_circle, it.job.color)
            rv.setTextViewText(R.id.item_time, WidgetRenderer.bn(time).let { t -> if (r.day.isEmpty()) t else dayLabel(r.day) + " · " + t + (if (isParent) " · মূল কাজ" else "") })
            // তালিকায় সংক্ষিপ্ত নামই (না থাকলে শিরোনাম) + দিনের ট্যাগ
            val tg = it.job.tags[it.date]
            val nm = it.job.short.ifEmpty { it.job.title } + (if (tg.isNullOrEmpty()) "" else " · $tg")
            rv.setTextViewText(R.id.item_title, nm + (if (isParent && it.status == "done") " ✓" else ""))
            if (isParent && r.hasVisibleChildren) {
                rv.setViewVisibility(R.id.item_arrow, View.VISIBLE)
                rv.setTextViewText(R.id.item_arrow, if (r.expanded) "▾" else "▸")
                rv.setOnClickFillInIntent(R.id.item_arrow, act("toggle", it.sid, today, if (r.expanded) "0" else "1"))
            }
            rv.setOnClickFillInIntent(R.id.item_text, act("edit", it.job.id, it.date))
            // ক্লাস কার্ড: কাজে কার্ড সেট থাকলেই; শুরুর ৫ মিনিট আগে থেকে কমলা
            if (hasCard(it.job.id, it.date)) {
                val endH = it.endH ?: (it.startH + 1.0)
                val hot = nowH >= it.startH - 5.0 / 60.0 && nowH <= endH
                btn(rv, R.id.s1, R.drawable.w_doc, if (hot) R.drawable.btn_doc_hot else R.drawable.btn_doc, "ক্লাস কার্ড ও রেফারেন্স", act("lesson", it.job.id))
            } else rv.setViewVisibility(R.id.s1, View.GONE)
            val canMark = (!isSub || r.parentDone) && r.day.isEmpty() // সামনের দিনের কাজে শেষ/বাদ বোতাম নেই (শুধু দেখা ও সম্পাদনা)
            if (canMark) {
                btn(rv, R.id.s2, R.drawable.w_cross, R.drawable.btn_no, if (isParent) "অনুপস্থিত" else if (isSub) "অফ গেছে" else "বাদ", act("skip", it.sid, it.date))
                btn(rv, R.id.s3, R.drawable.w_check, R.drawable.btn_ok, if (isParent) "উপস্থিত" else if (isSub) "হয়েছে" else "শেষ", act("done", it.sid, it.date))
            } else {
                rv.setViewVisibility(R.id.s2, View.GONE)
                rv.setViewVisibility(R.id.s3, View.GONE)
            }
            return rv
        }

        override fun getLoadingView(): RemoteViews? = null
        override fun getViewTypeCount(): Int = 3
        override fun getItemId(position: Int): Long = position.toLong()
        override fun hasStableIds(): Boolean = false
    }
}

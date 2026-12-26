package com.example.prayertimes

import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService

/**
 * বড় উইজেটের তালিকা:
 * - সাধারণ কাজ: ✎ ও ✓
 * - মূল কাজ (মাদ্রাসা/কোচিং): ✎, ✗ অনুপস্থিত, ✓ উপস্থিত
 * - ছোট কাজ: মূল কাজে উপস্থিত চিহ্নের পরেই আসে; ✗ অফ গেছে, ✓ হয়েছে
 * - নামাজ: ✓✓ দ্রুত, নামে চাপলে ৫ আইকন
 */
class TaskListService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory = Factory(applicationContext)

    class Factory(private val ctx: Context) : RemoteViewsFactory {
        private var rows: List<TaskRows.Row> = emptyList()
        private var today = ""
        private var lidx: org.json.JSONObject? = null
        private var nowH = 0.0

        override fun onCreate() {}

        override fun onDataSetChanged() {
            val sn = WidgetRenderer.snap(ctx)
            today = sn.iso
            nowH = sn.now
            lidx = Planner.lessonIdx(ctx)
            rows = TaskRows.build(ctx)
        }

        override fun onDestroy() {}

        override fun getCount(): Int = rows.size

        private fun hide(rv: RemoteViews) = rv.setViewVisibility(R.id.item_skip, android.view.View.GONE)

        override fun getViewAt(position: Int): RemoteViews {
            val r = rows[position]
            val pr = r.pray
            val tk = r.task
            val nt = r.note
            if (nt != null) {
                val rv = RemoteViews(ctx.packageName, R.layout.task_item)
                rv.setTextViewText(R.id.item_dot, "◆")
                rv.setTextColor(R.id.item_dot, android.graphics.Color.parseColor("#00796b"))
                rv.setTextViewText(R.id.item_time, WidgetRenderer.bn("সময় নেই · ${nt.done}/${nt.times} বার · ${nt.part}/${nt.mins} মি"))
                rv.setTextViewText(R.id.item_title, nt.text)
                rv.setImageViewResource(R.id.item_done, R.drawable.ic_check)
                rv.setContentDescription(R.id.item_done, "একবার শেষ")
                hide(rv)
                val q = Intent().putExtra("op", "quick").putExtra("v", "note")
                rv.setOnClickFillInIntent(R.id.item_done,
                    Intent().putExtra("op", "note_done").putExtra("id", nt.id).putExtra("date", nt.a))
                rv.setOnClickFillInIntent(R.id.item_edit, q)
                rv.setOnClickFillInIntent(R.id.item_text, q)
                return rv
            }
            if (pr != null) {
                val open = Prefs.prayOpen(ctx) == "${pr.key}@${pr.date}"
                val day = if (pr.date == today) "" else " (গতকাল)"
                if (open) {
                    val rv = RemoteViews(ctx.packageName, R.layout.pray_choose)
                    rv.setTextViewText(R.id.pc_name, pr.name + day)
                    rv.setTextColor(R.id.pc_name, pr.color)
                    fun fill(v: String) = Intent().putExtra("op", "pray_set").putExtra("id", pr.key)
                        .putExtra("date", pr.date).putExtra("v", v)
                    rv.setOnClickFillInIntent(R.id.pc_m, fill("m"))
                    rv.setOnClickFillInIntent(R.id.pc_g, fill("g"))
                    rv.setOnClickFillInIntent(R.id.pc_s, fill("s"))
                    rv.setOnClickFillInIntent(R.id.pc_q, fill("q"))
                    rv.setOnClickFillInIntent(R.id.pc_x, fill("x"))
                    rv.setOnClickFillInIntent(R.id.pc_name, Intent().putExtra("op", "pray_close"))
                    return rv
                }
                val rv = RemoteViews(ctx.packageName, R.layout.task_item)
                rv.setTextViewText(R.id.item_dot, "◉")
                rv.setTextColor(R.id.item_dot, pr.color)
                rv.setTextViewText(R.id.item_time, WidgetRenderer.h12(pr.a, false) + "–" + WidgetRenderer.h12(pr.b, false))
                rv.setTextViewText(R.id.item_title, pr.name + " নামাজ" + day)
                rv.setImageViewResource(R.id.item_done, R.drawable.ic_check2)
                rv.setContentDescription(R.id.item_done, "মসজিদে জামাত")
                hide(rv)
                fun fill(op: String) = Intent().putExtra("op", op).putExtra("id", pr.key).putExtra("date", pr.date)
                rv.setOnClickFillInIntent(R.id.item_done, fill("pray_m"))
                rv.setOnClickFillInIntent(R.id.item_edit, fill("pray_open"))
                rv.setOnClickFillInIntent(R.id.item_text, fill("pray_open"))
                return rv
            }
            val rv = RemoteViews(ctx.packageName, R.layout.task_item)
            val it = tk!!
            val time = it.at + (if (it.end.isNotEmpty()) "–" + it.end else "")
            val isParent = it.job.parent
            val isSub = r.parentTitle.isNotEmpty()
            rv.setTextViewText(R.id.item_dot, if (isParent) "■" else "●")
            rv.setTextColor(R.id.item_dot, it.job.color)
            rv.setTextViewText(R.id.item_time, WidgetRenderer.bn(time))
            rv.setTextViewText(R.id.item_title, if (isSub) r.parentTitle + " › " + it.label else it.label)
            rv.setImageViewResource(R.id.item_done, R.drawable.ic_check)
            rv.setContentDescription(R.id.item_done, if (isParent) "উপস্থিত" else if (isSub) "হয়েছে" else "শেষ")
            if (isParent || isSub) {
                rv.setViewVisibility(R.id.item_skip, android.view.View.VISIBLE)
                rv.setContentDescription(R.id.item_skip, if (isParent) "অনুপস্থিত" else "অফ গেছে")
            } else {
                hide(rv)
            }
            fun fill(op: String, id: String) = Intent().putExtra("op", op).putExtra("id", id).putExtra("date", it.date)
            rv.setOnClickFillInIntent(R.id.item_done, fill("done", it.sid))
            rv.setOnClickFillInIntent(R.id.item_skip, fill("skip", it.sid))
            // ক্লাস কার্ড/রেফারেন্স বোতাম: কাজে কার্ড থাকলে দেখায়; শুরুর ৫ মিনিট আগে থেকে শেষ পর্যন্ত কমলা
            if ((lidx?.optInt(it.job.id, 0) ?: 0) > 0) {
                val endH = it.endH ?: (it.startH + 1.0)
                val hot = nowH >= it.startH - 5.0 / 60.0 && nowH <= endH
                rv.setViewVisibility(R.id.item_ref, android.view.View.VISIBLE)
                rv.setInt(R.id.item_ref, "setColorFilter", android.graphics.Color.parseColor(if (hot) "#E65100" else "#5C6B8A"))
                rv.setOnClickFillInIntent(R.id.item_ref, fill("lesson", it.job.id))
            }
            rv.setOnClickFillInIntent(R.id.item_edit, fill("edit", it.job.id))
            rv.setOnClickFillInIntent(R.id.item_text, fill("edit", it.job.id))
            return rv
        }

        override fun getLoadingView(): RemoteViews? = null
        override fun getViewTypeCount(): Int = 2
        override fun getItemId(position: Int): Long = position.toLong()
        override fun hasStableIds(): Boolean = false
    }
}

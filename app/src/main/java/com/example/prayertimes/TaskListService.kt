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
        private class Row(val task: Planner.Item?, val pray: Planner.Pray?, val t: Double, val parentTitle: String = "")

        private var rows: List<Row> = emptyList()
        private var today = ""

        override fun onCreate() {}

        override fun onDataSetChanged() {
            val s = WidgetRenderer.snap(ctx)
            today = s.iso
            val all = Planner.today(ctx, s.iso)
            val parents = all.filter { it.job.parent }.associateBy { it.job.id }
            val tl = all.filter { it.status.isEmpty() }.filter {
                val p = parents[it.job.pid]
                p == null || p.status == "done"
            }.map { Row(it, null, it.startH, parents[it.job.pid]?.job?.title ?: "") }
            val prs = Planner.prayers(ctx, s.iso)
            val pl = ArrayList<Row>()
            prs.filter { it.status.isEmpty() && it.a <= s.now }.forEach { pl.add(Row(null, it, it.a)) }
            if (prs.isNotEmpty() && s.now < prs.first().a) {
                Planner.prayers(ctx, Planner.shiftDate(s.iso, -1)).lastOrNull()
                    ?.takeIf { it.status.isEmpty() }?.let { pl.add(Row(null, it, -1.0)) }
            }
            rows = (tl + pl).sortedBy { it.t }
        }

        override fun onDestroy() {}

        override fun getCount(): Int = rows.size

        private fun hide(rv: RemoteViews) = rv.setViewVisibility(R.id.item_skip, android.view.View.GONE)

        override fun getViewAt(position: Int): RemoteViews {
            val r = rows[position]
            val pr = r.pray
            val tk = r.task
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
            val time = it.job.at + (if (it.job.end.isNotEmpty()) "–" + it.job.end else "")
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
            fun fill(op: String) = Intent().putExtra("op", op).putExtra("id", it.job.id).putExtra("date", it.date)
            rv.setOnClickFillInIntent(R.id.item_done, fill("done"))
            rv.setOnClickFillInIntent(R.id.item_skip, fill("skip"))
            rv.setOnClickFillInIntent(R.id.item_edit, fill("edit"))
            rv.setOnClickFillInIntent(R.id.item_text, fill("edit"))
            return rv
        }

        override fun getLoadingView(): RemoteViews? = null
        override fun getViewTypeCount(): Int = 2
        override fun getItemId(position: Int): Long = position.toLong()
        override fun hasStableIds(): Boolean = false
    }
}

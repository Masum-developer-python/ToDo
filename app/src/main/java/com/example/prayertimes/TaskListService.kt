package com.example.prayertimes

import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService

/** উইজেটের স্ক্রলযোগ্য তালিকা: আজকের বাকি কাজ + শুরু হয়ে যাওয়া অচিহ্নিত নামাজ */
class TaskListService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory = Factory(applicationContext)

    class Factory(private val ctx: Context) : RemoteViewsFactory {
        private class Row(val task: Planner.Item?, val pray: Planner.Pray?, val t: Double)

        private var rows: List<Row> = emptyList()

        override fun onCreate() {}

        override fun onDataSetChanged() {
            val s = WidgetRenderer.snap(ctx)
            val tl = Planner.today(ctx, s.iso).filter { it.status.isEmpty() }.map { Row(it, null, it.startH) }
            val pl = Planner.prayers(ctx, s.iso).filter { it.status.isEmpty() && it.a <= s.now }.map { Row(null, it, it.a) }
            rows = (tl + pl).sortedBy { it.t }
        }

        override fun onDestroy() {}

        override fun getCount(): Int = rows.size

        override fun getViewAt(position: Int): RemoteViews {
            val r = rows[position]
            val rv = RemoteViews(ctx.packageName, R.layout.task_item)
            val pr = r.pray
            val tk = r.task
            if (pr != null) {
                rv.setTextViewText(R.id.item_dot, "◉")
                rv.setTextColor(R.id.item_dot, pr.color)
                rv.setTextViewText(R.id.item_time, WidgetRenderer.h12(pr.a, false) + "–" + WidgetRenderer.h12(pr.b, false))
                rv.setTextViewText(R.id.item_title, pr.name + " নামাজ")
                rv.setImageViewResource(R.id.item_done, R.drawable.ic_check2)
                rv.setContentDescription(R.id.item_done, "মসজিদে জামাত")
                fun fill(op: String) = Intent().putExtra("op", op).putExtra("id", pr.key).putExtra("date", pr.date)
                rv.setOnClickFillInIntent(R.id.item_done, fill("pray_m"))
                rv.setOnClickFillInIntent(R.id.item_edit, fill("pray_edit"))
                rv.setOnClickFillInIntent(R.id.item_text, fill("pray_edit"))
            } else if (tk != null) {
                val time = tk.job.at + (if (tk.job.end.isNotEmpty()) "–" + tk.job.end else "")
                rv.setTextViewText(R.id.item_dot, "●")
                rv.setTextColor(R.id.item_dot, tk.job.color)
                rv.setTextViewText(R.id.item_time, WidgetRenderer.bn(time))
                rv.setTextViewText(R.id.item_title, tk.label)
                rv.setImageViewResource(R.id.item_done, R.drawable.ic_check)
                rv.setContentDescription(R.id.item_done, "শেষ")
                fun fill(op: String) = Intent().putExtra("op", op).putExtra("id", tk.job.id).putExtra("date", tk.date)
                rv.setOnClickFillInIntent(R.id.item_done, fill("done"))
                rv.setOnClickFillInIntent(R.id.item_edit, fill("edit"))
                rv.setOnClickFillInIntent(R.id.item_text, fill("edit"))
            }
            return rv
        }

        override fun getLoadingView(): RemoteViews? = null
        override fun getViewTypeCount(): Int = 1
        override fun getItemId(position: Int): Long = position.toLong()
        override fun hasStableIds(): Boolean = false
    }
}

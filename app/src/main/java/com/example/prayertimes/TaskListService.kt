package com.example.prayertimes

import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService

/** উইজেটের স্ক্রলযোগ্য তালিকা: শুধু আজকের বাকি কাজ (শেষ/বাদ হলে সরে যায়) */
class TaskListService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory = Factory(applicationContext)

    class Factory(private val ctx: Context) : RemoteViewsFactory {
        private var items: List<Planner.Item> = emptyList()

        override fun onCreate() {}

        override fun onDataSetChanged() {
            val iso = WidgetRenderer.snap(ctx).iso
            items = Planner.today(ctx, iso).filter { it.status.isEmpty() }
        }

        override fun onDestroy() {}

        override fun getCount(): Int = items.size

        override fun getViewAt(position: Int): RemoteViews {
            val it = items[position]
            val rv = RemoteViews(ctx.packageName, R.layout.task_item)
            val time = it.job.at + (if (it.job.end.isNotEmpty()) "–" + it.job.end else "")
            rv.setTextViewText(R.id.item_time, WidgetRenderer.bn(time))
            rv.setTextViewText(R.id.item_title, it.label)
            rv.setTextColor(R.id.item_dot, it.job.color)
            fun fill(op: String) = Intent().putExtra("op", op).putExtra("id", it.job.id).putExtra("date", it.date)
            rv.setOnClickFillInIntent(R.id.item_done, fill("done"))
            rv.setOnClickFillInIntent(R.id.item_edit, fill("edit"))
            rv.setOnClickFillInIntent(R.id.item_text, fill("edit"))
            return rv
        }

        override fun getLoadingView(): RemoteViews? = null
        override fun getViewTypeCount(): Int = 1
        override fun getItemId(position: Int): Long = position.toLong()
        override fun hasStableIds(): Boolean = false
    }
}

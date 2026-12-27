package com.example.prayertimes

import android.content.Context

/** উইজেটের তালিকার সারিগুলো (নমনীয় কাজ, সময়ের কাজ, নামাজ); একত্রিত উইজেট ও স্ক্রল বোতাম একই হিসাব ব্যবহার করে */
object TaskRows {
    class Row(
        val task: Planner.Item?, val pray: Planner.Pray?, val t: Double,
        val parentTitle: String = "", val note: Planner.NoteInst? = null,
        val expanded: Boolean = false, val parentDone: Boolean = false
    )

    fun build(ctx: Context): List<Row> {
        val s = WidgetRenderer.snap(ctx)
        val all = Planner.today(ctx, s.iso)
        val parents = all.filter { it.job.parent }.associateBy { it.job.id }
        val tl = ArrayList<Row>()
        for (it in all) {
            val j = it.job
            if (j.parent) {
                // মূল কাজ: অনুপস্থিত না হলে সারি থাকে; ▾ খোলা থাকলে ভেতরের ছোট কাজ দেখায় (ডিফল্ট: উপস্থিত হলে খোলা)
                if (it.status == "skip") continue
                val st = Prefs.expState(ctx, j.id + "@" + s.iso)
                val ex = if (st >= 0) st == 1 else it.status == "done"
                tl.add(Row(it, null, it.startH, "", null, ex, false))
            } else {
                val p = parents[j.pid]
                if (p == null) {
                    if (it.status.isEmpty()) tl.add(Row(it, null, it.startH))
                } else {
                    if (p.status == "skip") continue
                    val st = Prefs.expState(ctx, p.job.id + "@" + s.iso)
                    val ex = if (st >= 0) st == 1 else p.status == "done"
                    if (ex && it.status.isEmpty()) tl.add(Row(it, null, it.startH, p.job.title, null, false, p.status == "done"))
                }
            }
        }
        val prs = Planner.prayers(ctx, s.iso)
        val pl = ArrayList<Row>()
        prs.filter { it.status.isEmpty() && it.a <= s.now }.forEach { pl.add(Row(null, it, it.a)) }
        if (prs.isNotEmpty() && s.now < prs.first().a) {
            Planner.prayers(ctx, Planner.shiftDate(s.iso, -1)).lastOrNull()
                ?.takeIf { it.status.isEmpty() }?.let { pl.add(Row(null, it, -1.0)) }
        }
        // নমনীয় কাজ (সময় নেই) সবসময় সবার ওপরে
        val nl = Planner.notes(ctx, s.iso).map { Row(null, null, -100.0, "", it) }
        return nl + (tl + pl).sortedBy { it.t }
    }
}

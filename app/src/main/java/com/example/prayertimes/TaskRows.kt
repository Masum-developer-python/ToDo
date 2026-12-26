package com.example.prayertimes

import android.content.Context

/** উইজেটের তালিকার সারিগুলো (কাজ + নামাজ), একত্রিত উইজেট ও স্ক্রল বোতাম একই হিসাব ব্যবহার করে */
object TaskRows {
    class Row(
        val task: Planner.Item?, val pray: Planner.Pray?, val t: Double,
        val parentTitle: String = "", val note: Planner.NoteInst? = null
    )

    fun build(ctx: Context): List<Row> {
        val s = WidgetRenderer.snap(ctx)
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
        // নমনীয় কাজ (সময় নেই) সবসময় সবার ওপরে
        val nl = Planner.notes(ctx, s.iso).map { Row(null, null, -100.0, "", it) }
        return nl + (tl + pl).sortedBy { it.t }
    }
}

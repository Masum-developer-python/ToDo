package com.example.prayertimes

import android.content.Context

/** উইজেটের তালিকার সারিগুলো (নৈমিত্তিক কাজ, সময়ের কাজ, নামাজ); একত্রিত উইজেট ও স্ক্রল বোতাম একই হিসাব ব্যবহার করে */
object TaskRows {
    /** তালিকায় কমপক্ষে এত কাজ (নামাজ বাদে) দেখাবে */
    const val MIN_TASKS = 5
    private const val LOOKAHEAD_DAYS = 14

    class Row(
        val task: Planner.Item?, val pray: Planner.Pray?, val t: Double,
        val parentTitle: String = "", val note: Planner.NoteInst? = null,
        val expanded: Boolean = false, val parentDone: Boolean = false, val hasVisibleChildren: Boolean = false,
        val day: String = "" // খালি = আজ; নইলে পরবর্তী দিনের তারিখ (আজকের কাজ কম পড়লে সামনের দিনের সাধারণ কাজ)
    )

    fun build(ctx: Context): List<Row> {
        val s = WidgetRenderer.snap(ctx)
        val all = Planner.today(ctx, s.iso)
        // একই মূল কাজের একাধিক সময় (স্লট) থাকতে পারে: ছোট কাজের সময়ের আগের সবচেয়ে কাছের স্লটই তার মূল
        fun parentItem(j: Planner.Job, startH: Double): Planner.Item? {
            val c = all.filter { it.job.parent && it.job.id == j.pid }
            if (c.isEmpty()) return null
            return c.filter { it.startH <= startH + 0.001 }.maxByOrNull { it.startH } ?: c.minByOrNull { it.startH }
        }
        val tl = ArrayList<Row>()
        for (it in all) {
            val j = it.job
            if (j.parent) {
                // মূল কাজ: অনুপস্থিত না হলে সারি থাকে (উপস্থিতি একবার); ▾ খোলা থাকলে ভেতরের ছোট কাজ দেখায়
                if (it.status == "skip") continue
                val hasChildren = all.any { child ->
                    !child.job.parent && child.job.pid == j.id &&
                        child.status.isEmpty() && parentItem(child.job, child.startH)?.sid == it.sid
                }
                if (it.status == "done" && !hasChildren) continue
                val st = Prefs.expState(ctx, it.sid + "@" + s.iso)
                val ex = if (st >= 0) st == 1 else it.status == "done"
                tl.add(Row(it, null, it.startH, "", null, ex, false, hasChildren))
            } else {
                val p = if (j.pid.isEmpty()) null else parentItem(j, it.startH)
                if (p == null) {
                    if (it.status.isEmpty()) tl.add(Row(it, null, it.startH))
                } else {
                    if (p.status == "skip") continue
                    val st = Prefs.expState(ctx, p.sid + "@" + s.iso)
                    val ex = if (st >= 0) st == 1 else p.status == "done"
                    // ছোট কাজ (ক্লাস) নিজে "হয়েছে/অফ" না হওয়া পর্যন্ত তালিকায় সামনে থাকে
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
        // নৈমিত্তিক কাজ (সময় নেই) সবসময় সবার ওপরে
        val nl = Planner.notes(ctx, s.iso).map { Row(null, null, -100.0, "", it) }
        // কমপক্ষে ৫টি কাজ: আজকের বাকি কাজ (নৈমিত্তিক সহ) ৫টির কম হলে সামনের দিনগুলোর সাধারণ কাজ যোগ হয়।
        // যোগ হয় সাধারণ কাজ ও মূল কাজ (যেমন মাদ্রাসা) — মূল কাজের ভেতরের ছোট কাজ/ক্লাস নয়।
        // আজ ৫টি বা বেশি থাকলে কিছুই যোগ হয় না (সবই স্ক্রলে)। নামাজ সবসময় শুধু আজকের।
        var need = MIN_TASKS - (tl.size + nl.size)
        val fut = ArrayList<Row>()
        var off = 1
        while (need > 0 && off <= LOOKAHEAD_DAYS) {
            val d = Planner.shiftDate(s.iso, off)
            val items = Planner.today(ctx, d)
                .filter { it.job.pid.isEmpty() && it.status.isEmpty() } // সাধারণ কাজ + মূল কাজ (ভেতরের ছোট কাজ/ক্লাস নয়)
                .sortedBy { it.startH }
            for (it in items) {
                if (need <= 0) break
                fut.add(Row(it, null, 24.0 * off + it.startH, "", null, false, false, false, d))
                need--
            }
            off++
        }
        return nl + (tl + pl + fut).sortedBy { it.t }
    }
}

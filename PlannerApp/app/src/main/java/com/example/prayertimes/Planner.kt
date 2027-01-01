package com.example.prayertimes

import android.content.Context
import android.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.TimeZone

/** প্ল্যানারের (HTML) JSON ডেটা থেকে আজকের কাজ বের করে — JS-এর occurs() এর Kotlin রূপ */
object Planner {
    class Job(
        val id: String, val title: String, val start: String, val until: String,
        val at: String, val end: String, val color: Int, val repeat: String,
        val week: Set<Int>, val month: Set<Int>, val dates: Set<String>, val tags: Map<String, String>,
        val parent: Boolean = false, val pid: String = "", val rem: String = "",
        val slots: List<Slot> = emptyList(), val short: String = "", val dayTimes: JSONObject? = null
    )

    /** একই কাজের আলাদা সময় (যেমন কিছু বারে ৬টায়, কিছু বারে ৯টায়) */
    class Slot(val at: String, val end: String, val days: Set<Int>)

    class Item(
        val job: Job, val date: String, val status: String,
        val at: String = job.at, val end: String = job.end, val sid: String = job.id
    ) {
        val label: String
            get() {
                val t = job.tags[date]
                return if (t.isNullOrEmpty()) job.title else job.title + " · " + t
            }
        val startH: Double get() = hours(at)
        val endH: Double? get() = if (end.isEmpty()) null else hours(end)
    }

    /** একটি ওয়াক্তের সময়সীমা [a, b] (ঘণ্টা) ও ট্র্যাকারের অবস্থা (m/g/s/q/x বা খালি) */
    class Pray(
        val key: String, val name: String, val date: String, val status: String,
        val a: Double, val b: Double, val color: Int
    )

    fun shiftDate(d: String, delta: Int): String {
        val c = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        c.clear()
        c.set(d.substring(0, 4).toInt(), d.substring(5, 7).toInt() - 1, d.substring(8, 10).toInt())
        c.add(Calendar.DAY_OF_MONTH, delta)
        return "%04d-%02d-%02d".format(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
    }

    /** ৫ ওয়াক্ত: ফজর→সূর্যোদয়, যোহর→আসর, আসর→মাগরিব, মাগরিব→ইশা, ইশা→পরের ফজর (বা মধ্যরাত) */
    fun prayers(ctx: Context, date: String): List<Pray> {
        val cfg = Prefs.load(ctx)
        fun comp(d: String) = PrayerCalc.compute(
            cfg.lat, cfg.lon, cfg.tz, cfg.method,
            d.substring(0, 4).toInt(), d.substring(5, 7).toInt(), d.substring(8, 10).toInt()
        )
        val t = comp(date)
        val n = comp(shiftDate(date, 1))
        val st = try { JSONObject(Prefs.db(ctx) ?: "{}").optJSONObject("pray") } catch (e: Exception) { null }
        val end = n["fajr"]?.let { Math.min(24.0, it + 24.0) } ?: 24.0
        fun mk(k: String, name: String, col: String, a: Double?, b: Double?): Pray? {
            if (a == null || b == null || b <= a) return null
            return Pray(k, name, date, st?.optString("$k@$date", "") ?: "", a, b, Color.parseColor(col))
        }
        return listOfNotNull(
            mk("fajr", "ফজর", "#3949ab", t["fajr"], t["sunrise"]),
            mk("dhuhr", "যোহর", "#a77500", t["dhuhr"], t["asrH"]),
            mk("asr", "আসর", "#00897b", t["asrH"], t["maghrib"]),
            mk("maghrib", "মাগরিব", "#d50000", t["maghrib"], t["isha"]),
            mk("isha", "ইশা", "#6a1b9a", t["isha"], end)
        )
    }

    fun hours(s: String): Double {
        val p = s.split(":")
        return (p.getOrNull(0)?.toIntOrNull() ?: 0) + (p.getOrNull(1)?.toIntOrNull() ?: 0) / 60.0
    }

    private fun ints(a: JSONArray?): Set<Int> {
        val r = HashSet<Int>()
        if (a != null) for (i in 0 until a.length()) r.add(a.optInt(i))
        return r
    }

    private fun strs(a: JSONArray?): Set<String> {
        val r = HashSet<String>()
        if (a != null) for (i in 0 until a.length()) r.add(a.optString(i))
        return r
    }

    private fun parseSlots(a: JSONArray?): List<Slot> {
        val out = ArrayList<Slot>()
        if (a != null) for (i in 0 until a.length()) {
            val o = a.optJSONObject(i) ?: continue
            out.add(Slot(o.optString("at", "00:00"), o.optString("end"), ints(o.optJSONArray("days"))))
        }
        return out
    }

    private fun expand(j: Job, date: String, st: JSONObject): List<Item> {
        fun item(sid: String, at: String, end: String): Item {
            val change = j.dayTimes?.optJSONObject("$date@$sid")
            val a = change?.optString("at", "") ?: ""
            val b = change?.optString("end", "") ?: ""
            val tm = Regex("(?:[01][0-9]|2[0-3]):[0-5][0-9]")
            val valid = tm.matches(a) && (b.isEmpty() || (tm.matches(b) && b > a))
            return Item(j, date, st.optString("$sid@$date", ""), if (valid) a else at, if (valid) b else end, sid)
        }
        if (j.slots.isEmpty()) return listOf(item(j.id, j.at, j.end))
        val wd = dow(date)
        val multi = j.repeat == "weekly" || j.repeat == "daily"
        val out = ArrayList<Item>()
        j.slots.forEachIndexed { i, sl ->
            if (!multi || sl.days.isEmpty() || wd in sl.days) {
                val sid = if (i == 0) j.id else j.id + "~" + i
                out.add(item(sid, sl.at, sl.end))
            }
        }
        return out
    }

    private fun load(ctx: Context): Pair<List<Job>, JSONObject> {
        val raw = Prefs.db(ctx) ?: return Pair(emptyList(), JSONObject())
        return try {
            val o = JSONObject(raw)
            val ja = o.optJSONArray("jobs") ?: JSONArray()
            val list = ArrayList<Job>()
            for (i in 0 until ja.length()) {
                val j = ja.optJSONObject(i) ?: continue
                val tags = HashMap<String, String>()
                val tj = j.optJSONObject("tags")
                if (tj != null) {
                    val ks = tj.keys()
                    while (ks.hasNext()) { val k = ks.next(); tags[k] = tj.optString(k) }
                }
                val color = try { Color.parseColor(j.optString("color", "#4161bd")) } catch (e: Exception) { Color.parseColor("#4161bd") }
                list.add(Job(
                    j.optString("id"), j.optString("title"), j.optString("start"), j.optString("until"),
                    j.optString("at", "00:00"), j.optString("end"), color, j.optString("repeat", "once"),
                    ints(j.optJSONArray("week")), ints(j.optJSONArray("month")), strs(j.optJSONArray("dates")), tags,
                    j.optBoolean("parent", false), j.optString("pid", ""), j.optString("rem", ""),
                    parseSlots(j.optJSONArray("slots")), j.optString("short", ""), j.optJSONObject("dayTimes")
                ))
            }
            Pair(list, o.optJSONObject("status") ?: JSONObject())
        } catch (e: Exception) {
            Pair(emptyList(), JSONObject())
        }
    }

    private fun dow(d: String): Int {
        val c = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        c.clear()
        c.set(d.substring(0, 4).toInt(), d.substring(5, 7).toInt() - 1, d.substring(8, 10).toInt())
        return c.get(Calendar.DAY_OF_WEEK) - 1 // রবি = 0 (JS-এর মতো)
    }

    fun occurs(j: Job, d: String): Boolean {
        if (j.repeat == "dates") return d in j.dates
        if (j.start.isEmpty() || d < j.start) return false
        if (j.until.isNotEmpty() && d > j.until) return false
        return when (j.repeat) {
            "daily" -> true
            "once" -> d == j.start
            "weekly" -> dow(d) in j.week
            "monthly" -> d.substring(8, 10).toInt() in j.month
            else -> false
        }
    }

    class Hol(val from: String, val to: String, val scope: String)

    private fun holidays(ctx: Context): List<Hol> {
        val out = ArrayList<Hol>()
        try {
            val a = JSONObject(Prefs.db(ctx) ?: "{}").optJSONArray("holidays") ?: return out
            for (i in 0 until a.length()) {
                val o = a.optJSONObject(i) ?: continue
                out.add(Hol(o.optString("from"), o.optString("to"), o.optString("scope", "all")))
            }
        } catch (e: Exception) { }
        return out
    }

    /** আজকের কাজ; ছুটির দিনের মূল কাজ ও তার ছোট কাজ বাদ */
    fun today(ctx: Context, date: String): List<Item> {
        val (jobs, st) = load(ctx)
        val hol = holidays(ctx)
        fun covers(j: Job) = hol.any { date >= it.from && date <= it.to && (it.scope == "all" || it.scope == j.id || it.scope == j.pid) }
        fun off(j: Job): Boolean {
            if (!j.parent && j.pid.isEmpty()) return false
            if (st.optString(j.id + "@" + date, "") == "off" || covers(j)) return true
            val p = jobs.firstOrNull { it.id == j.pid && it.parent } ?: return false
            return st.optString(p.id + "@" + date, "") == "off" || covers(p)
        }
        return jobs.filter { occurs(it, date) && !off(it) }.flatMap { expand(it, date, st) }.sortedBy { it.at }
    }

    /** উইজেট থেকে কাজ শেষ চিহ্নিত: স্থানীয় কপি বদলায় এবং প্ল্যানারের জন্য অপেক্ষমাণ তালিকায় রাখে */
    fun setStatus(ctx: Context, id: String, date: String, value: String) {
        val raw = Prefs.db(ctx)
        if (raw != null) {
            try {
                val o = JSONObject(raw)
                val st = o.optJSONObject("status") ?: JSONObject().also { o.put("status", it) }
                st.put("$id@$date", value)
                Prefs.saveDb(ctx, o.toString())
            } catch (e: Exception) { }
        }
        Prefs.addOp(ctx, "$id@$date", value)
    }

    /** উইজেট থেকে নামাজের অবস্থা (m = মসজিদে জামাত ...) সংরক্ষণ */
    fun setPray(ctx: Context, key: String, date: String, value: String) {
        val raw = Prefs.db(ctx)
        if (raw != null) {
            try {
                val o = JSONObject(raw)
                val st = o.optJSONObject("pray") ?: JSONObject().also { o.put("pray", it) }
                st.put("$key@$date", value)
                Prefs.saveDb(ctx, o.toString())
            } catch (e: Exception) { }
        }
        Prefs.addOp(ctx, "p:$key@$date", value)
    }

    // ---------- নৈমিত্তিক কাজ (ফিক্সড সময় নেই), শেষের চিহ্ন, আয়-খরচ ----------
    class NoteInst(
        val id: String, val text: String, val mins: Int, val times: Int,
        val period: String, val a: String, val done: Int, val part: Int,
        val hasDocs: Boolean = false, val pageGoal: Int = 0, val pages: Int = 0
    )
    class Mark(val atMs: Long, val text: String)

    private fun dbObj(ctx: Context): JSONObject? {
        val raw = Prefs.db(ctx) ?: return null
        return try { JSONObject(raw) } catch (e: Exception) { null }
    }

    private fun isoFmt() = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US)
        .apply { timeZone = TimeZone.getTimeZone("UTC") }

    private fun epochDay(d: String): Long {
        val c = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        c.clear()
        c.set(d.substring(0, 4).toInt(), d.substring(5, 7).toInt() - 1, d.substring(8, 10).toInt())
        return Math.floorDiv(c.timeInMillis, 86400000L)
    }

    private fun nextMonthFirst(d: String): String {
        var y = d.substring(0, 4).toInt()
        var m = d.substring(5, 7).toInt() + 1
        if (m > 12) { m = 1; y++ }
        return "%04d-%02d-01".format(y, m)
    }

    /** JS-এর noteWin-এর মতো: তারিখ s-এর পিরিয়ড-উইন্ডোর শুরু (না থাকলে null) */
    private fun noteWin(period: String, start: String, until: String, every: Int, repeat: Boolean, s: String): String? {
        if (start.length != 10 || s < start || (until.isNotEmpty() && s > until)) return null
        val a: String = when (period) {
            "once" -> start
            "day" -> s
            "month" -> s.substring(0, 7) + "-01"
            "week", "days" -> {
                val len = if (period == "week") 7 else Math.max(1, every)
                val k = Math.floorDiv(epochDay(s) - epochDay(start), len.toLong())
                shiftDate(start, (k * len).toInt())
            }
            else -> return null
        }
        val first = if (period == "month") start.substring(0, 7) + "-01" else start
        if (!repeat && period != "once" && a != first) return null
        return a
    }

    /** আজকের অসম্পূর্ণ নৈমিত্তিক কাজ */
    fun notes(ctx: Context, date: String): List<NoteInst> {
        val o = dbObj(ctx) ?: return emptyList()
        val na = o.optJSONArray("notes") ?: return emptyList()
        val la = o.optJSONArray("noteLog") ?: JSONArray()
        val out = ArrayList<NoteInst>()
        for (i in 0 until na.length()) {
            val n = na.optJSONObject(i) ?: continue
            val period = n.optString("period")
            if (period.isEmpty()) continue
            val id = n.optString("id")
            val a = noteWin(period, n.optString("start"), n.optString("until"),
                n.optInt("every", 7), n.optBoolean("repeat", false), date) ?: continue
            var done = 0
            var part = 0
            var pg = 0
            for (k in 0 until la.length()) {
                val x = la.optJSONObject(k) ?: continue
                if (x.optString("n") != id || x.optString("p") != a) continue
                when (x.optString("t")) {
                    "done" -> { done++; part = 0 }
                    "pg" -> pg += x.optInt("m", 0)
                    else -> part += x.optInt("m", 0)
                }
            }
            val times = Math.max(1, n.optInt("times", 1))
            if (done >= times) continue
            val dj = n.optJSONArray("docs")
            val hasDocs = (dj != null && dj.length() > 0) || n.optString("memo").isNotEmpty()
            out.add(NoteInst(id, n.optString("text"), n.optInt("mins", 10), times, period, a, done, part, hasDocs, n.optInt("pages", 0) * times, pg))
        }
        return out
    }

    /** "একবার শেষ": noteLog-এ done যোগ + অপেক্ষমাণ তালিকায় */
    fun noteDone(ctx: Context, id: String, pa: String) {
        val raw = Prefs.db(ctx) ?: return
        val at = isoFmt().format(java.util.Date())
        try {
            val o = JSONObject(raw)
            val la = o.optJSONArray("noteLog") ?: JSONArray().also { o.put("noteLog", it) }
            la.put(JSONObject().put("n", id).put("p", pa).put("t", "done").put("m", 0).put("at", at))
            Prefs.saveDb(ctx, o.toString())
        } catch (e: Exception) { return }
        Prefs.addOp(ctx, "n:$id|$pa|$at", "done")
    }

    /** সময়রেখায় ◆ চিহ্নের জন্য সব সম্পন্ন-ঘটনা */
    fun doneMarks(ctx: Context): List<Mark> {
        val o = dbObj(ctx) ?: return emptyList()
        val na = o.optJSONArray("notes") ?: return emptyList()
        val la = o.optJSONArray("noteLog") ?: return emptyList()
        val names = HashMap<String, String>()
        for (i in 0 until na.length()) {
            val n = na.optJSONObject(i) ?: continue
            names[n.optString("id")] = n.optString("text")
        }
        val f = isoFmt()
        val out = ArrayList<Mark>()
        for (k in 0 until la.length()) {
            val x = la.optJSONObject(k) ?: continue
            if (x.optString("t") != "done") continue
            val text = names[x.optString("n")] ?: continue
            val ms = try { f.parse(x.optString("at"))!!.time } catch (e: Exception) { continue }
            out.add(Mark(ms, text))
        }
        return out
    }

    /**
     * টাকার হিসাব: (এই মাসে হাতে এলো, এই মাসে হাত থেকে গেল, মোট হাতে আছে)।
     * এলো = আয় + ঋণ নিলাম + ঋণের টাকা ফেরত পেলাম; গেল = খরচ + ঋণ দিলাম + ঋণ পরিশোধ।
     */
    fun fin(ctx: Context, date: String): Triple<Double, Double, Double> {
        val o = dbObj(ctx) ?: return Triple(0.0, 0.0, 0.0)
        val ea = o.optJSONArray("expenses") ?: return Triple(0.0, 0.0, 0.0)
        val ym = date.substring(0, 7)
        var inc = 0.0
        var out = 0.0
        var hand = 0.0
        for (i in 0 until ea.length()) {
            val x = ea.optJSONObject(i) ?: continue
            val amt = x.optDouble("amount", 0.0)
            val isIn = when (x.optString("type")) { "in", "lb", "rg" -> true; else -> false }
            hand += if (isIn) amt else -amt
            if (x.optString("day").startsWith(ym)) { if (isIn) inc += amt else out += amt }
        }
        return Triple(inc, out, hand)
    }

    /** ওই তারিখে হাত থেকে গেল (খরচ + ঋণ দিলাম + ঋণ পরিশোধ) */
    fun outOn(ctx: Context, date: String): Double {
        val ea = dbObj(ctx)?.optJSONArray("expenses") ?: return 0.0
        var out = 0.0
        for (i in 0 until ea.length()) {
            val x = ea.optJSONObject(i) ?: continue
            val isIn = when (x.optString("type")) { "in", "lb", "rg" -> true; else -> false }
            if (!isIn && x.optString("day") == date) out += x.optDouble("amount", 0.0)
        }
        return out
    }

    /** ঘড়ি-বাটনে বাছা মিনিট যোগ; মোট পূর্ণ হলে একবার সম্পন্ন */
    fun noteAddMinutes(ctx: Context, id: String, pa: String, m: Int) {
        val inst = notes(ctx, WidgetRenderer.snap(ctx).iso).firstOrNull { it.id == id && it.a == pa } ?: return
        val add = Math.max(1, Math.min(m, Math.max(1, inst.mins - inst.part)))
        val raw = Prefs.db(ctx) ?: return
        val f = isoFmt()
        val now = System.currentTimeMillis()
        val at1 = f.format(java.util.Date(now))
        val at2 = f.format(java.util.Date(now + 1))
        try {
            val o = JSONObject(raw)
            val la = o.optJSONArray("noteLog") ?: JSONArray().also { o.put("noteLog", it) }
            la.put(JSONObject().put("n", id).put("p", pa).put("t", "part").put("m", add).put("at", at1))
            val full = inst.part + add >= inst.mins
            if (full) la.put(JSONObject().put("n", id).put("p", pa).put("t", "done").put("m", 0).put("at", at2))
            Prefs.saveDb(ctx, o.toString())
            Prefs.addOp(ctx, "n:$id|$pa|$at1", "p$add")
            if (full) Prefs.addOp(ctx, "n:$id|$pa|$at2", "done")
        } catch (e: Exception) { }
    }

    /** কোন কাজের কতগুলো ক্লাস কার্ড আছে: {jobId: সংখ্যা} (অ্যাপ থেকে সিঙ্ক করা) */
    fun lessonIdx(ctx: Context): JSONObject? = dbObj(ctx)?.optJSONObject("lessonIdx")

    /** কোন কাজের কোন তারিখে ক্লাস কার্ড আছে: {jobId: ["২০২৬-..", "*" (তারিখহীন)]} */
    fun lessonDates(ctx: Context): JSONObject? = dbObj(ctx)?.optJSONObject("lessonDates")
}

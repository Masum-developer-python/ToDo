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
        val week: Set<Int>, val month: Set<Int>, val dates: Set<String>, val tags: Map<String, String>
    )

    class Item(val job: Job, val date: String, val status: String) {
        val label: String
            get() {
                val t = job.tags[date]
                return if (t.isNullOrEmpty()) job.title else job.title + " · " + t
            }
        val startH: Double get() = hours(job.at)
        val endH: Double? get() = if (job.end.isEmpty()) null else hours(job.end)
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
                    ints(j.optJSONArray("week")), ints(j.optJSONArray("month")), strs(j.optJSONArray("dates")), tags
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

    fun today(ctx: Context, date: String): List<Item> {
        val (jobs, st) = load(ctx)
        return jobs.filter { occurs(it, date) }.sortedBy { it.at }
            .map { Item(it, date, st.optString(it.id + "@" + date, "")) }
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
}

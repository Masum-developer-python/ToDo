package com.example.prayertimes

import android.content.Context

object Prefs {
    private const val NAME = "prayer_prefs"

    data class Cfg(val lat: Double, val lon: Double, val tz: Double, val method: String)

    private fun sp(c: Context) = c.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun load(c: Context): Cfg {
        val s = sp(c)
        return Cfg(
            s.getString("lat", null)?.toDoubleOrNull() ?: 22.8109787,
            s.getString("lon", null)?.toDoubleOrNull() ?: 89.548567653,
            s.getString("tz", null)?.toDoubleOrNull() ?: 6.0,
            s.getString("method", null) ?: "Karachi"
        )
    }

    fun save(c: Context, lat: String, lon: String, tz: String, method: String) {
        sp(c).edit().putString("lat", lat).putString("lon", lon)
            .putString("tz", tz).putString("method", method).apply()
    }

    fun saveDb(c: Context, json: String) { sp(c).edit().putString("db", json).apply() }

    /** উইজেট থেকে করা পরিবর্তন (শেষ চিহ্ন) যা প্ল্যানারকে পরে জানাতে হবে */
    fun addOp(c: Context, k: String, v: String) {
        val a = try { org.json.JSONArray(sp(c).getString("ops", "[]")) } catch (e: Exception) { org.json.JSONArray() }
        a.put(org.json.JSONObject().put("k", k).put("v", v))
        sp(c).edit().putString("ops", a.toString()).apply()
    }

    fun takeOps(c: Context): String {
        val s = sp(c).getString("ops", "[]") ?: "[]"
        sp(c).edit().remove("ops").apply()
        return s
    }

    /** ছোট উইজেটের সময়রেখার সরানো (ঘণ্টা, -১২..১২); ৫ মিনিট পর আপনাআপনি "এখন"-এ ফেরে */
    fun shift(c: Context): Int {
        val s = sp(c)
        return if (System.currentTimeMillis() - s.getLong("shiftAt", 0L) > 5 * 60_000L) 0 else s.getInt("shift", 0)
    }

    fun setShift(c: Context, v: Int) {
        sp(c).edit().putInt("shift", v.coerceIn(-12, 12)).putLong("shiftAt", System.currentTimeMillis()).apply()
    }

    /** উইজেটে কোন নামাজের সারি ৫-আইকন মোডে খোলা (৯০ সেকেন্ড পর নিজে বন্ধ) */
    fun prayOpen(c: Context): String {
        val s = sp(c)
        return if (System.currentTimeMillis() - s.getLong("openAt", 0L) > 90_000L) "" else (s.getString("open", "") ?: "")
    }

    fun setPrayOpen(c: Context, k: String) {
        sp(c).edit().putString("open", k).putLong("openAt", System.currentTimeMillis()).apply()
    }

    /** পাঠানো রিমাইন্ডারের চাবি (দ্বিতীয়বার না পাঠাতে) */
    fun fired(c: Context): Set<String> {
        val a = try { org.json.JSONArray(sp(c).getString("fired", "[]")) } catch (e: Exception) { org.json.JSONArray() }
        return (0 until a.length()).map { a.optString(it) }.toSet()
    }

    fun setFired(c: Context, s: Set<String>) {
        val a = org.json.JSONArray()
        s.forEach { a.put(it) }
        sp(c).edit().putString("fired", a.toString()).apply()
    }

    /** একত্রিত উইজেটের কাজের তালিকা কোথা থেকে দেখাবে (২ মিনিট পর শুরুতে ফেরে) */
    fun listPos(c: Context): Int {
        val s = sp(c)
        return if (System.currentTimeMillis() - s.getLong("listAt", 0L) > 120_000L) 0 else s.getInt("listPos", 0)
    }

    fun setListPos(c: Context, v: Int) {
        sp(c).edit().putInt("listPos", v).putLong("listAt", System.currentTimeMillis()).apply()
    }

    /** উইজেটে কোন নোটের মিনিট-বাছাই সারি খোলা (৯০ সেকেন্ড) */
    fun noteOpen(c: Context): String {
        val s = sp(c)
        return if (System.currentTimeMillis() - s.getLong("nOpenAt", 0L) > 90_000L) "" else (s.getString("nOpen", "") ?: "")
    }

    fun setNoteOpen(c: Context, k: String) {
        sp(c).edit().putString("nOpen", k).putLong("nOpenAt", System.currentTimeMillis()).apply()
    }

    /** মূল কাজের ▾/▸ অবস্থা ("কাজের id@তারিখ" → ১ খোলা / ০ বন্ধ); না থাকলে -১ */
    fun expState(c: Context, key: String): Int {
        val o = try { org.json.JSONObject(sp(c).getString("exp", "{}")) } catch (e: Exception) { org.json.JSONObject() }
        return if (o.has(key)) o.optInt(key, -1) else -1
    }

    fun setExp(c: Context, key: String, v: Int) {
        var o = try { org.json.JSONObject(sp(c).getString("exp", "{}")) } catch (e: Exception) { org.json.JSONObject() }
        if (o.length() > 150) o = org.json.JSONObject()
        o.put(key, v)
        sp(c).edit().putString("exp", o.toString()).apply()
    }

    /** "জেনেছি" চাপা নামাজ: "ওয়াক্ত-কী@তারিখ" (৩ দিন পর মুছে যায়) */
    fun acks(c: Context): Set<String> {
        val a = try { org.json.JSONArray(sp(c).getString("acks", "[]")) } catch (e: Exception) { org.json.JSONArray() }
        val out = HashSet<String>()
        val now = System.currentTimeMillis()
        for (i in 0 until a.length()) {
            val s = a.optString(i)
            val ts = s.substringAfterLast('|').toLongOrNull() ?: 0L
            if (now - ts < 3 * 86_400_000L) out.add(s.substringBeforeLast('|'))
        }
        return out
    }

    fun addAck(c: Context, k: String) {
        val a = try { org.json.JSONArray(sp(c).getString("acks", "[]")) } catch (e: Exception) { org.json.JSONArray() }
        val now = System.currentTimeMillis()
        val keep = org.json.JSONArray()
        for (i in 0 until a.length()) {
            val s = a.optString(i)
            if (now - (s.substringAfterLast('|').toLongOrNull() ?: 0L) < 3 * 86_400_000L) keep.put(s)
        }
        keep.put("$k|$now")
        sp(c).edit().putString("acks", keep.toString()).apply()
    }

    // ---- অ্যাপ আপডেট ----
    fun updMode(c: Context): String = sp(c).getString("updMode", "ask") ?: "ask"
    fun setUpdMode(c: Context, v: String) { sp(c).edit().putString("updMode", if (v in listOf("off", "ask", "auto")) v else "ask").apply() }
    /** রোজ কখন নতুন সংস্করণ খুঁজবে (HH:MM, ডিফল্ট ০৬:৩০) */
    fun updTime(c: Context): String = sp(c).getString("updTime", "06:30") ?: "06:30"
    fun setUpdTime(c: Context, v: String) { sp(c).edit().putString("updTime", if (Regex("([01]\\d|2[0-3]):[0-5]\\d").matches(v)) v else "06:30").apply() }
    /** কতক্ষণ পর পর খুঁজবে (মিনিট; ০ = বন্ধ; অন্যথায় ১৫–১৪৪০) */
    fun updEvery(c: Context): Int = sp(c).getInt("updEvery", 0)
    fun setUpdEvery(c: Context, m: Int) { sp(c).edit().putInt("updEvery", if (m <= 0) 0 else m.coerceIn(15, 1440)).apply() }
    /** শেষ ইনস্টল-ত্রুটি (সেটিংসে দেখানো) ও স্বয়ংক্রিয় পুনরায়-চেষ্টার গণনা */
    fun updErr(c: Context): String = sp(c).getString("updErr", "") ?: ""
    fun setUpdErr(c: Context, v: String) { sp(c).edit().putString("updErr", v).apply() }
    fun updRetry(c: Context): Int = sp(c).getInt("updRetry", 0)
    fun setUpdRetry(c: Context, v: Int) { sp(c).edit().putInt("updRetry", v).apply() }
    /** চলমান/থেমে থাকা ডকুমেন্টের নাম (খালি = নেই) — উইজেটের নিচের সারিতে বোতাম দেখাতে */
    fun docRun(c: Context): String = sp(c).getString("docRun", "") ?: ""
    fun setDocRun(c: Context, v: String) { sp(c).edit().putString("docRun", v).apply() }
    fun updLast(c: Context): Long = sp(c).getLong("updLast", 0L)
    fun setUpdLast(c: Context, t: Long) { sp(c).edit().putLong("updLast", t).apply() }
    fun updNotified(c: Context): String = sp(c).getString("updNotified", "") ?: ""
    fun setUpdNotified(c: Context, t: String) { sp(c).edit().putString("updNotified", t).apply() }
    fun updInteractive(c: Context): Boolean = System.currentTimeMillis() - sp(c).getLong("updUi", 0L) < 120_000L
    fun setUpdInteractive(c: Context) { sp(c).edit().putLong("updUi", System.currentTimeMillis()).apply() }

    fun db(c: Context): String? = sp(c).getString("db", null)

    /** ক্লাস মোডের পিডিএফ-ফোল্ডারের (SAF tree) URI */
    fun pdfTree(c: Context): String? = sp(c).getString("pdfTree", null)
    fun setPdfTree(c: Context, v: String) { sp(c).edit().putString("pdfTree", v).apply() }
}

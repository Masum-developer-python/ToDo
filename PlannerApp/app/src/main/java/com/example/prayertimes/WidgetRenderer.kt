package com.example.prayertimes

import android.content.Context
import android.graphics.*
import java.util.Calendar
import java.util.TimeZone

/** হোম-স্ক্রিনের প্রথম উইজেট: আজকের ২৪ ঘণ্টার সময়রেখা (নামাজ + কাজের বার) */
object WidgetRenderer {
    const val DANGER = "#8b0000"

    /** "এখন"-এর সময় ৩০ সেকেন্ড পিছিয়ে দেখানো (গ্রাফের এখন-রেখা, সময়ের বক্স ও পরবর্তী-গণনা) */
    const val NOW_LAG_MS = 30_000L

    val MONTHS = arrayOf("জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন",
        "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর")

    class Ev(val key: String, val name: String, val color: Int, val t: Double)

    private val META = listOf(
        Triple("fajr", "ফজর", "#3949ab"), Triple("sunrise", "সূর্যোদয়", "#ff6d00"),
        Triple("dhuhr", "যোহর", "#c79100"), Triple("asr", "আসর (শাফিঈ)", "#e65100"),
        Triple("asrH", "আসর (হানাফী)", "#00897b"), Triple("maghrib", "মাগরিব", "#d50000"),
        Triple("isha", "ইশা", "#6a1b9a")
    )

    private val SKY = listOf(
        0.0 to "#d3d8f0", 4.5 to "#dde1f5", 5.5 to "#fbd9cf", 6.5 to "#ffe9bf", 8.0 to "#fff4cf",
        12.0 to "#fffbe0", 15.5 to "#fff4cf", 17.0 to "#ffe0c4", 18.3 to "#f6d3dc",
        19.5 to "#dcd5ee", 21.0 to "#d3d8f0", 24.0 to "#d3d8f0"
    )

    class Snap(
        val iso: String, val d: Int, val m: Int, val now: Double,
        val evs: List<Ev>, val nextName: String, val left: Double
    )

    fun bn(s: String): String = s.map { if (it in '0'..'9') "০১২৩৪৫৬৭৮৯"[it - '0'] else it }.joinToString("")

    fun weekday(iso: String): String {
        val c = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        c.clear()
        c.set(iso.substring(0, 4).toInt(), iso.substring(5, 7).toInt() - 1, iso.substring(8, 10).toInt())
        return listOf("রবিবার", "সোমবার", "মঙ্গলবার", "বুধবার", "বৃহস্পতিবার", "শুক্রবার", "শনিবার")[c.get(Calendar.DAY_OF_WEEK) - 1]
    }

    fun hhmm(h: Double): String {
        var hh = Math.floor(h).toInt()
        var mm = Math.round((h - hh) * 60).toInt()
        if (mm == 60) { mm = 0; hh = (hh + 1) % 24 }
        return "%02d:%02d".format(hh, mm)
    }

    fun durShort(h: Double): String {
        val tot = Math.max(0, Math.round(h * 60).toInt())
        val hh = tot / 60
        val mm = tot % 60
        return bn((if (hh > 0) "$hh ঘ " else "") + "$mm মি")
    }

    fun paint(color: Int, size: Float, bold: Boolean = false, align: Paint.Align = Paint.Align.LEFT) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color; textSize = size; textAlign = align
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }

    fun snap(ctx: Context): Snap {
        val cfg = Prefs.load(ctx)
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.timeInMillis = System.currentTimeMillis() - NOW_LAG_MS + (cfg.tz * 3600000).toLong()
        val y = cal.get(Calendar.YEAR); val m = cal.get(Calendar.MONTH) + 1; val d = cal.get(Calendar.DAY_OF_MONTH)
        val now = cal.get(Calendar.HOUR_OF_DAY) + cal.get(Calendar.MINUTE) / 60.0 + cal.get(Calendar.SECOND) / 3600.0
        val today = PrayerCalc.compute(cfg.lat, cfg.lon, cfg.tz, cfg.method, y, m, d)
        val tm = cal.clone() as Calendar
        tm.add(Calendar.DAY_OF_MONTH, 1)
        val tomorrow = PrayerCalc.compute(cfg.lat, cfg.lon, cfg.tz, cfg.method,
            tm.get(Calendar.YEAR), tm.get(Calendar.MONTH) + 1, tm.get(Calendar.DAY_OF_MONTH))
        val evs = META.mapNotNull { (k, n, c) -> today[k]?.let { Ev(k, n, Color.parseColor(c), it) } }.sortedBy { it.t }
        val up = evs.firstOrNull { it.t > now }
        val name = up?.name ?: "ফজর"
        val left = if (up != null) up.t - now else (24 - now) + (tomorrow["fajr"] ?: 0.0)
        return Snap("%04d-%02d-%02d".format(y, m, d), d, m, now, evs, name, left)
    }

    private const val TW = 560
    private const val TH = 166

    /** ১২ ঘণ্টার সময় (h:mm), ap=true হলে AM/PM সহ */
    /** লেখা n অক্ষর-গুচ্ছে (যুক্তাক্ষর না ভেঙে) ছেঁটে শেষে ".." বসায় */
    fun clip(s: String, n: Int = 7): String {
        val bi = java.text.BreakIterator.getCharacterInstance()
        bi.setText(s)
        var count = 0
        var end = bi.next()
        var cut = -1
        var start = 0
        while (end != java.text.BreakIterator.DONE) {
            count++
            if (count == n) cut = end
            start = end
            end = bi.next()
        }
        return if (count <= n || cut < 0) s else s.substring(0, cut) + ".."
    }

    /** ছোট আকারে টাকার অঙ্ক (বাংলা অঙ্কে) */
    fun money(v: Double): String {
        val a = Math.abs(v)
        val s = if (a >= 100000) java.lang.String.format(java.util.Locale.US, "%.1fলা", a / 100000)
        else if (a == Math.floor(a)) java.lang.String.format(java.util.Locale.US, "%.0f", a)
        else java.lang.String.format(java.util.Locale.US, "%.1f", a)
        return (if (v < 0) "-" else "") + "৳" + bn(s)
    }

    fun h12(h: Double, ap: Boolean): String {
        val m = (Math.round(((h % 24) + 24) % 24 * 60).toInt()) % 1440
        val hh = m / 60
        val mm = m % 60
        var x = hh % 12
        if (x == 0) x = 12
        return bn("%d:%02d".format(x, mm)) + if (ap) (if (hh < 12) " AM" else " PM") else ""
    }

    private class Pe(val name: String, val color: Int, val h: Double)
    private class Tb(val item: Planner.Item, val s: Double, val e: Double)

    /** ছোট উইজেটের সময়রেখা: "এখন"-কে মাঝে রেখে আগের ১২ ও পরের ১২ ঘণ্টা (সরালে মোট ৪৮ ঘণ্টা) */
    fun render(ctx: Context, bw: Int = TW, ratio: Double = 0.0): Bitmap {
        val cfg = Prefs.load(ctx)
        val dayMs = 86400000L
        val nowMs = System.currentTimeMillis() - NOW_LAG_MS + (cfg.tz * 3600000).toLong()
        val mid0 = Math.floorDiv(nowMs, dayMs) * dayMs
        val nowH = (nowMs - mid0) / 3600000.0
        val centerH = nowH + Prefs.shift(ctx)
        val ws = centerH - 12.0
        val we = centerH + 12.0
        // ratio > 0 হলে গ্রাফের উচ্চতা উইজেটের জায়গার সঙ্গে মিলিয়ে বাড়ে (লম্বা উইজেটে বড় গ্রাফ)
        val vf = if (ratio > 0) (((bw * ratio) - 86.0) / 84.0).coerceIn(1.0, 2.6).toFloat() else 1f
        val step = 16f * vf
        val barTop = 40f + 3 * step + 12f
        val barBottom = barTop + 36f * vf
        val th = Math.round(barBottom + 34f)
        val w = bw.toFloat(); val hgt = th.toFloat()
        fun xs(h: Double) = ((h - ws) / 24.0 * bw).toFloat()

        val bmp = Bitmap.createBitmap(bw, th, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val d0 = Math.floor(ws / 24.0).toInt()
        val d1 = Math.floor(we / 24.0).toInt()

        // আকাশের রঙ (প্রতিটি দিনের জন্য আলাদা অংশ, ধারাবাহিক)
        c.save()
        c.clipPath(Path().apply { addRoundRect(RectF(0f, 0f, w, hgt), 22f, 22f, Path.Direction.CW) })
        for (di in d0..d1) {
            for (i in 0 until SKY.size - 1) {
                val a = di * 24.0 + SKY[i].first
                val b = di * 24.0 + SKY[i + 1].first
                if (b <= ws || a >= we || b <= a) continue
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(xs(a), 0f, xs(b), 0f,
                        Color.parseColor(SKY[i].second), Color.parseColor(SKY[i + 1].second), Shader.TileMode.CLAMP)
                }
                c.drawRect(xs(Math.max(a, ws)), 0f, xs(Math.min(b, we)), hgt, p)
            }
        }
        c.drawRect(0f, 0f, w, hgt, Paint().apply { color = Color.argb(60, 255, 255, 255) })
        c.restore()

        // দিন অনুযায়ী নামাজ ও কাজ জড়ো করা
        val prayers = ArrayList<Pe>()
        val tasks = ArrayList<Tb>()
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        for (di in d0..d1) {
            cal.timeInMillis = mid0 + di * dayMs
            val y = cal.get(Calendar.YEAR); val m = cal.get(Calendar.MONTH) + 1; val d = cal.get(Calendar.DAY_OF_MONTH)
            val t = PrayerCalc.compute(cfg.lat, cfg.lon, cfg.tz, cfg.method, y, m, d)
            META.forEach { (k, n, col) -> t[k]?.let { prayers.add(Pe(n, Color.parseColor(col), di * 24.0 + it)) } }
            val iso = "%04d-%02d-%02d".format(y, m, d)
            Planner.today(ctx, iso).forEach {
                tasks.add(Tb(it, di * 24.0 + it.startH, di * 24.0 + (it.endH ?: (it.startH + 0.3))))
            }
        }


        // মধ্যরাতের দাগ ও তারিখ
        val dateP = paint(Color.parseColor("#172444"), 12f, true)
        val midLine = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(150, 60, 70, 100); strokeWidth = 1.5f }
        var firstMidX = Float.MAX_VALUE
        for (di in d0..d1 + 1) {
            val ah = di * 24.0
            if (ah < ws || ah > we) continue
            val x = xs(ah)
            if (x < firstMidX) firstMidX = x
            c.drawLine(x, 0f, x, barBottom, midLine)
            cal.timeInMillis = mid0 + di * dayMs
            c.drawText(bn("${cal.get(Calendar.DAY_OF_MONTH)} ${MONTHS[cal.get(Calendar.MONTH)]}"), x + 4f, 14f, dateP)
        }
        if (firstMidX > 110f) {
            cal.timeInMillis = mid0 + d0 * dayMs
            c.drawText(bn("${cal.get(Calendar.DAY_OF_MONTH)} ${MONTHS[cal.get(Calendar.MONTH)]}"), 8f, 14f, dateP)
        }

        // সময়রেখার ব্যান্ড
        c.drawRect(0f, barTop, w, barBottom, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(110, 255, 255, 255) })
        c.drawRect(0f, barTop, w, barBottom, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 1.5f; color = Color.parseColor("#333333")
        })

        // কাজের বার (সর্বোচ্চ ৩ সারি)
        val laneEnd = doubleArrayOf(-1e9, -1e9, -1e9)
        val labelEnd = floatArrayOf(-1e9f, -1e9f, -1e9f)
        val laneH = (barBottom - barTop - 4f) / 3f
        tasks.sortedBy { it.s }.forEach { tb ->
            var l = laneEnd.indexOfFirst { it <= tb.s + 1e-6 }
            if (l < 0) l = 2
            laneEnd[l] = Math.max(laneEnd[l], tb.e)
            if (tb.e <= ws || tb.s >= we) return@forEach
            val x1 = Math.max(0f, xs(tb.s))
            val x2 = Math.min(w, Math.max(xs(tb.e), xs(tb.s) + 3f))
            val top = barTop + 2f + l * laneH
            val rect = RectF(x1, top + 1f, x2, top + laneH - 1f)
            val st = tb.item.status
            c.drawRoundRect(rect, 3f, 3f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = tb.item.job.color; alpha = if (st.isNotEmpty()) 90 else 235
            })
            if (x2 - x1 >= 56f && x1 >= labelEnd[l]) {
                labelEnd[l] = x2
                val tp = android.text.TextPaint(paint(Color.WHITE, 10f, true))
                val txt = android.text.TextUtils.ellipsize(tb.item.label, tp, x2 - x1 - 6f, android.text.TextUtils.TruncateAt.END).toString()
                c.drawText(txt, x1 + 3f, top + laneH - 3f, tp)
            }
        }

        // নামাজের রেখা: প্রতিটির পাশে ৯০° ঘোরানো (খাড়া) লেখা — "নাম সময়", বাঁ দিক থেকে ওপরে পড়া যায়।
        // লেখা শুধু নিজের রেখার গায়ে থাকে, তাই একটির ওপর আরেকটি চাপে না। জায়গা কম হলে অক্ষর ছোট হয়
        val zoneTop = 26f
        val zoneBot = barTop - 4f
        val sorted = prayers.filter { it.h >= ws - 0.05 && it.h <= we + 0.05 }.sortedBy { it.h }
        sorted.forEach { e ->
            val xx = xs(e.h)
            c.drawLine(xx, zoneTop, xx, barBottom, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = e.color; strokeWidth = 2.5f })
        }
        sorted.forEach { e ->
            val xx = xs(e.h)
            val label = bn(e.name.replace(" (শাফিঈ)", " শা").replace(" (হানাফী)", " হা")) + " " + h12(e.h, false)
            var size = 11.5f
            var pt = paint(e.color, size, true)
            var len = pt.measureText(label)
            val avail = zoneBot - zoneTop
            if (len > avail) {
                size = Math.max(8.5f, size * avail / len)
                pt = paint(e.color, size, true)
                len = pt.measureText(label)
            }
            // বাঁ পাশে বসে; একেবারে বাঁ কিনারায় হলে ডান পাশে
            val px = if (xx - 4f - size >= 0f) xx - 4f else xx + 4f + size
            val halo = paint(Color.WHITE, size, true).apply { style = Paint.Style.STROKE; strokeWidth = 3f }
            c.save()
            c.rotate(-90f, px, zoneBot)
            c.drawText(label, px, zoneBot, halo)
            c.drawText(label, px, zoneBot, pt)
            c.restore()
        }

        // নৈমিত্তিক কাজ শেষের চিহ্ন (◆), শেষ হওয়ার সময়ে
        Planner.doneMarks(ctx).forEach { m ->
            val hh = (m.atMs + (cfg.tz * 3600000).toLong() - mid0) / 3600000.0
            if (hh < ws || hh > we) return@forEach
            val mx = xs(hh)
            val my = barBottom - 10f * Math.min(vf, 1.6f)
            val r = 7f
            val dp = Path().apply { moveTo(mx, my - r); lineTo(mx + r, my); lineTo(mx, my + r); lineTo(mx - r, my); close() }
            c.drawPath(dp, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#00796b") })
            c.drawPath(dp, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2f; color = Color.WHITE })
        }

        // ঘণ্টার দাগ ও ১২ ঘণ্টার লেবেল
        val tick = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#222222"); strokeWidth = 1.5f }
        val hl = paint(Color.parseColor("#111111"), 12f, false, Paint.Align.CENTER)
        val hlL = paint(Color.parseColor("#111111"), 12f, false, Paint.Align.LEFT)
        val hlR = paint(Color.parseColor("#111111"), 12f, false, Paint.Align.RIGHT)
        // ঘণ্টার সংখ্যা: শুধু জোড় (০, ২, ৪ … ২৪)। ২৪-এর পরে ০ নয় ("২৪০" হয়ে যায়) —
        // মাঝরাত ভেতরে পড়লে শুধু "২৪"; একদম বাম কিনারায় এলে তবেই "০"
        for (k in Math.ceil(ws).toInt()..Math.floor(we).toInt()) {
            val hh = ((k % 24) + 24) % 24
            val x = xs(k.toDouble())
            c.drawLine(x, barBottom, x, barBottom + if (hh % 2 == 0) 9f else 5f, tick)
            if (hh % 2 == 0) {
                val num = if (hh == 0) (if (x <= 14f) 0 else 24) else hh
                val p = if (x < 12f) hlL else if (x > w - 12f) hlR else hl
                c.drawText(bn(num.toString()), x, barBottom + 24f, p)
            }
        }

        // এখন: ছোট তীর + রেখা + সময়ের বক্স
        val nx = xs(nowH)
        if (nx in 0f..w) {
            val red = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(DANGER); strokeWidth = 3.5f }
            c.drawLine(nx, 30f, nx, barBottom + 6f, red)
            val tri = Path().apply { moveTo(nx - 7f, 21f); lineTo(nx + 7f, 21f); lineTo(nx, 33f); close() }
            c.drawPath(tri, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(DANGER) })
            val nt = h12(nowH, false)
            val np = paint(Color.WHITE, 11.5f, true)
            val nw = np.measureText(nt) + 14f
            val bx = (nx - nw / 2).coerceIn(2f, w - nw - 2f)
            c.drawRoundRect(RectF(bx, 1f, bx + nw, 21f), 7f, 7f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(DANGER) })
            c.drawText(nt, bx + 7f, 16f, np)
        }
        return bmp
    }
}

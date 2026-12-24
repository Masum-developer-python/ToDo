package com.example.prayertimes

import android.content.Context
import android.graphics.*
import java.util.Calendar
import java.util.TimeZone

/** হোম-স্ক্রিনের প্রথম উইজেট: আজকের ২৪ ঘণ্টার সময়রেখা (নামাজ + কাজের বার) */
object WidgetRenderer {
    const val W = 560
    const val H = 290
    const val DANGER = "#8b0000"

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
        cal.timeInMillis = System.currentTimeMillis() + (cfg.tz * 3600000).toLong()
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

    fun render(ctx: Context): Bitmap {
        val s = snap(ctx)
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val padX = 22f
        val x0 = padX; val x1 = W - padX
        val colors = SKY.map { Color.parseColor(it.second) }.toIntArray()
        val pos = SKY.map { (it.first / 24.0).toFloat() }.toFloatArray()
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(0f, 0f, W.toFloat(), 0f, colors, pos, Shader.TileMode.CLAMP) }
        c.drawRoundRect(RectF(0f, 0f, W.toFloat(), H.toFloat()), 28f, 28f, bg)
        c.drawRoundRect(RectF(0f, 0f, W.toFloat(), H.toFloat()), 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(70, 255, 255, 255) })

        fun xs(h: Double) = (x0 + (h / 24.0) * (x1 - x0)).toFloat()

        c.drawText(bn("আজ ${s.d} ${MONTHS[s.m - 1]}"), padX, 38f, paint(Color.parseColor("#111111"), 28f, true))
        c.drawText("পরবর্তী: ${s.nextName} · বাকি ${durShort(s.left)}", padX, 70f, paint(Color.parseColor(DANGER), 22f, true))

        val barTop = 182f; val barBottom = 212f
        c.drawRect(x0, barTop, x1, barBottom, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(x0, 0f, x1, 0f, colors, pos, Shader.TileMode.CLAMP)
        })

        // আজকের কাজ: রঙিন বার (নামাজের রেখা এর উপরে আঁকা হয়)
        val items = Planner.today(ctx, s.iso)
        val half = (barBottom - barTop - 6f)
        items.forEachIndexed { i, it ->
            val a = it.startH
            val e = it.endH ?: (a + 0.25)
            val laneH = half / 2f
            val top = barTop + 3f + (i % 2) * laneH
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = it.job.color; alpha = if (it.status.isNotEmpty()) 110 else 230 }
            c.drawRoundRect(RectF(xs(a), top, Math.max(xs(a) + 4f, xs(e)), top + laneH - 1f), 3f, 3f, p)
        }
        c.drawRect(x0, barTop, x1, barBottom, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 2f; color = Color.parseColor("#222222")
        })

        val tick = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#222222"); strokeWidth = 1.5f }
        val halfP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(110, 40, 50, 70); strokeWidth = 1f }
        for (hr in 0..24) {
            val xx = xs(hr.toDouble())
            c.drawLine(xx, barBottom, xx, barBottom + if (hr % 2 == 0) 9f else 5f, tick)
            if (hr < 24) { val xm = xs(hr + 0.5); c.drawLine(xm, barBottom, xm, barBottom + 3f, halfP) }
        }
        val lab = paint(Color.parseColor("#111111"), 17f, false, Paint.Align.CENTER)
        for (hr in listOf(0, 6, 12, 18, 24)) c.drawText(bn("%02d:00".format(hr)), xs(hr.toDouble()), barBottom + 30f, lab)

        val levels = floatArrayOf(110f, 132f, 154f, 176f)
        s.evs.forEachIndexed { i, e ->
            val xx = xs(e.t)
            val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = e.color; strokeWidth = 3f }
            val ly = levels[i % 4]
            c.drawLine(xx, ly + 4f, xx, barBottom, line)
            val text = bn("${e.name} ${hhmm(e.t)}")
            val p = paint(e.color, 15f, true)
            val tw = p.measureText(text)
            c.drawText(text, (xx - tw / 2).coerceIn(6f, W - tw - 6f), ly, p)
        }

        val nx = xs(s.now)
        val red = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(DANGER); strokeWidth = 4f }
        c.drawLine(nx, 84f, nx, barBottom + 12f, red)
        c.drawCircle(nx, (barTop + barBottom) / 2, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
        c.drawCircle(nx, (barTop + barBottom) / 2, 6f, red)
        val nowText = bn("এখন ${hhmm(s.now)}")
        val np = paint(Color.WHITE, 16f, true)
        val nw = np.measureText(nowText) + 16f
        val bx = (nx - nw / 2).coerceIn(6f, W - nw - 6f)
        c.drawRoundRect(RectF(bx, 248f, bx + nw, 274f), 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(DANGER) })
        c.drawText(nowText, bx + 8f, 267f, np)
        return bmp
    }
}

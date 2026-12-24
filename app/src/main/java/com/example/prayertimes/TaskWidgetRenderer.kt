package com.example.prayertimes

import android.content.Context
import android.graphics.*
import android.text.TextPaint
import android.text.TextUtils

/** দ্বিতীয় উইজেট: আজকের কাজের তালিকা */
object TaskWidgetRenderer {
    private const val W = 480
    private const val H = 360
    private const val MAX_ROWS = 6

    fun render(ctx: Context): Bitmap {
        val s = WidgetRenderer.snap(ctx)
        val items = Planner.today(ctx, s.iso)
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val box = RectF(1f, 1f, W - 1f, H - 1f)
        c.drawRoundRect(box, 26f, 26f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#f7f9fd") })
        c.drawRoundRect(box, 26f, 26f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 2f; color = Color.parseColor("#cdd7e3")
        })
        c.drawText(WidgetRenderer.bn("আজ ${s.d} ${WidgetRenderer.MONTHS[s.m - 1]} · কাজ ${items.size}টি"),
            20f, 40f, WidgetRenderer.paint(Color.parseColor("#172444"), 26f, true))
        c.drawText("পরবর্তী নামাজ: ${s.nextName} · ${WidgetRenderer.durShort(s.left)} বাকি",
            20f, 70f, WidgetRenderer.paint(Color.parseColor(WidgetRenderer.DANGER), 19f, true))

        if (items.isEmpty()) {
            c.drawText("আজ কোনো কাজ নেই", W / 2f, 190f, WidgetRenderer.paint(Color.parseColor("#667788"), 24f, false, Paint.Align.CENTER))
            return bmp
        }

        // এখন চলমান বা সবচেয়ে কাছের পরবর্তী কাজ চিহ্নিত
        val focus = items.indexOfFirst { it.status.isEmpty() && (it.endH ?: (it.startH + 0.25)) > s.now }
        val shown = if (items.size > MAX_ROWS) MAX_ROWS - 1 else items.size
        var y = 92f
        for (i in 0 until shown) {
            val it = items[i]
            if (i == focus) {
                c.drawRoundRect(RectF(10f, y, W - 10f, y + 38f), 10f,10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(60, 36, 57, 108) })
            }
            c.drawCircle(28f, y + 19f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = it.job.color })
            val time = WidgetRenderer.bn(it.job.at + (if (it.job.end.isNotEmpty()) "–" + it.job.end else ""))
            val done = it.status == "done"
            val skip = it.status == "skip"
            val tp = WidgetRenderer.paint(Color.parseColor("#172444"), 17f, true)
            c.drawText(time, 46f, y + 26f, tp)
            val tx = 46f + tp.measureText(time) + 10f
            val p = TextPaint(WidgetRenderer.paint(if (done || skip) Color.parseColor("#889") else Color.parseColor("#172444"), 20f, false))
            if (done || skip) p.flags = p.flags or Paint.STRIKE_THRU_TEXT_FLAG
            val txt = TextUtils.ellipsize(it.label, p, W - tx - 16f, TextUtils.TruncateAt.END).toString()
            c.drawText(txt, tx, y + 27f, p)
            y += 42f
        }
        if (items.size > MAX_ROWS) {
            c.drawText(WidgetRenderer.bn("+ আরও ${items.size - shown}টি কাজ"), 46f, y + 26f,
                WidgetRenderer.paint(Color.parseColor("#556"), 18f, true))
        }
        return bmp
    }
}

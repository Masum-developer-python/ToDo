package com.example.prayertimes

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.cos
import kotlin.math.sin

/**
 * রিমাইন্ডার পপআপের চেহারা — একই ভিউ দুই জায়গায় ব্যবহার হয়:
 *  (ক) ReminderPopupActivity — লক/স্ক্রিন-বন্ধ অবস্থায় (full-screen intent)
 *  (খ) ReminderOverlay — আনলক অবস্থায় (অন্য অ্যাপের ওপর ভাসমান উইন্ডো)
 * মাঝে ছোট বার্তা, চারপাশে গোল বোতাম; পর্দার নিচের দিকে (এক হাতে নাগালে)।
 */
object PopupView {
    private class Btn(val sym: String, val label: String, val fill: Int, val op: String, val v: String = "")

    private fun dp(ctx: Context, v: Float): Int = (v * ctx.resources.displayMetrics.density).toInt()

    private fun oval(ctx: Context, fill: Int, stroke: Int = 0, strokeDp: Float = 0f) = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(fill)
        if (strokeDp > 0f) setStroke(dp(ctx, strokeDp), stroke)
    }

    private fun buttonsFor(i: Intent): List<Btn> {
        val kind = i.getStringExtra("kind") ?: ""
        val role = i.getStringExtra("role") ?: ""
        if (!kind.startsWith("t")) {
            val l = arrayListOf(
                Btn("✓✓", "মসজিদে", Color.parseColor("#1B8A3A"), "pray", "m"),
                Btn("✓", "জামাত", Color.parseColor("#43A047"), "pray", "g"),
                Btn("✓", "একাকি", Color.parseColor("#F57C00"), "pray", "s"),
                Btn("✗", "কাজা", Color.parseColor("#5C6BC0"), "pray", "q"),
                Btn("✗", "হয়নি", Color.parseColor("#D32F2F"), "pray", "x")
            )
            if (kind != "pf") l.add(Btn("✔", "জেনেছি", Color.parseColor("#24396C"), "ack"))
            l.add(Btn("✕", "বন্ধ", Color.parseColor("#B71C1C"), "stop_pray"))
            return l
        }
        val (a, b) = when (role) {
            "parent" -> "উপস্থিত" to "অনুপস্থিত"
            "sub" -> "হয়েছে" to "অফ গেছে"
            else -> "শেষ" to "বাদ"
        }
        return listOf(
            Btn("✓", a, Color.parseColor("#1B8A3A"), "done"),
            Btn("✗", b, Color.parseColor("#D32F2F"), "skip"),
            Btn("⏰", "স্নুজ", Color.parseColor("#F57C00"), "snooze"),
            Btn("✕", "পরে", Color.parseColor("#607D8B"), "close")
        )
    }

    /** ভিউ বানায়; কাজ আগেই শেষ হয়ে থাকলে null। বোতাম চাপলে onClose() ডাকে। */
    fun create(ctx: Context, i: Intent, onClose: () -> Unit): View? {
        val kind = i.getStringExtra("kind") ?: ""
        val id = i.getStringExtra("id") ?: ""
        val date = i.getStringExtra("date") ?: ""
        if (Reminders.isDone(ctx, kind, id, date)) return null
        val accent = i.getIntExtra("color", Color.parseColor("#24396C"))

        val root = FrameLayout(ctx)
        root.setBackgroundColor(Color.argb(110, 0, 0, 0))
        root.isClickable = true

        val r = dp(ctx, 112f)
        val bs = dp(ctx, 64f)
        val size = 2 * r + bs
        val box = FrameLayout(ctx)
        box.setOnClickListener { }
        root.addView(
            box,
            FrameLayout.LayoutParams(size, size, Gravity.CENTER_HORIZONTAL or Gravity.BOTTOM).apply { bottomMargin = dp(ctx, 96f) }
        )

        val ring = View(ctx)
        ring.background = oval(ctx, Color.argb(244, 255, 255, 255), accent, 3f)
        ring.elevation = dp(ctx, 6f).toFloat()
        box.addView(ring, FrameLayout.LayoutParams(2 * r, 2 * r, Gravity.CENTER))

        val msg = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(ctx, 6f), 0, dp(ctx, 6f), 0)
        }
        msg.addView(TextView(ctx).apply {
            text = i.getStringExtra("title") ?: ""
            textSize = 15f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#1A2438"))
            gravity = Gravity.CENTER
            maxLines = 2
        })
        msg.addView(TextView(ctx).apply {
            text = i.getStringExtra("text") ?: ""
            textSize = 12f
            setTextColor(Color.parseColor("#44506A"))
            gravity = Gravity.CENTER
            maxLines = 3
        })
        msg.elevation = dp(ctx, 7f).toFloat()
        box.addView(msg, FrameLayout.LayoutParams(2 * r - dp(ctx, 76f), 2 * r - dp(ctx, 76f), Gravity.CENTER))

        val items = buttonsFor(i)
        items.forEachIndexed { k, b ->
            val ang = Math.toRadians(-90.0 + 360.0 * k / items.size)
            val cx = size / 2 + (r * cos(ang)).toInt()
            val cy = size / 2 + (r * sin(ang)).toInt()
            val v = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = oval(ctx, b.fill)
                elevation = dp(ctx, 8f).toFloat()
                contentDescription = b.label
                setOnClickListener { act(ctx, i, b); onClose() }
            }
            v.addView(TextView(ctx).apply {
                text = b.sym
                textSize = 20f
                includeFontPadding = false
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
            })
            v.addView(TextView(ctx).apply {
                text = b.label
                textSize = 9f
                includeFontPadding = false
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                maxLines = 1
            })
            box.addView(v, FrameLayout.LayoutParams(bs, bs, Gravity.TOP or Gravity.START).apply {
                leftMargin = cx - bs / 2
                topMargin = cy - bs / 2
            })
        }
        return root
    }

    private fun act(ctx: Context, i: Intent, b: Btn) {
        if (b.op == "close") return
        val x = Intent(ctx, ReminderReceiver::class.java).setAction(Reminders.ACTION_DO)
            .putExtra("op", b.op).putExtra("v", b.v)
            .putExtra("kind", i.getStringExtra("kind")).putExtra("id", i.getStringExtra("id"))
            .putExtra("date", i.getStringExtra("date")).putExtra("nid", i.getIntExtra("nid", 0))
            .putExtra("title", i.getStringExtra("title")).putExtra("text", i.getStringExtra("text"))
            .putExtra("color", i.getIntExtra("color", Color.BLUE)).putExtra("style", i.getStringExtra("style"))
            .putExtra("role", i.getStringExtra("role")).putExtra("vol", i.getIntExtra("vol", 0))
        ctx.sendBroadcast(x)
    }
}

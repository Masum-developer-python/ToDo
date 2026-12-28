package com.example.prayertimes

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.cos
import kotlin.math.sin

/** বাইরে চাপলে সরে না; পিছনের বোতামে পপআপ সরে নোটিফিকেশন বারে থাকে। ভাসমান রিমাইন্ডার: মাঝে ছোট বার্তা, চারপাশে গোল বোতাম। পর্দার নিচের দিকে (এক হাতে নাগালে) */
class ReminderPopupActivity : Activity() {
    private class Btn(val sym: String, val label: String, val fill: Int, val op: String, val v: String = "")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        build(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        build(intent)
    }

    private fun dp(v: Float): Int = (v * resources.displayMetrics.density).toInt()

    private fun oval(fill: Int, stroke: Int = 0, strokeDp: Float = 0f) = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(fill)
        if (strokeDp > 0f) setStroke(dp(strokeDp), stroke)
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

    private fun build(i: Intent) {
        val kind = i.getStringExtra("kind") ?: ""
        val id = i.getStringExtra("id") ?: ""
        val date = i.getStringExtra("date") ?: ""
        if (Reminders.isDone(this, kind, id, date)) { finish(); return }
        val accent = i.getIntExtra("color", Color.parseColor("#24396C"))

        val root = FrameLayout(this)
        root.setBackgroundColor(Color.argb(110, 0, 0, 0))

        val r = dp(112f)
        val bs = dp(64f)
        val size = 2 * r + bs
        val box = FrameLayout(this)
        box.setOnClickListener { }
        root.addView(
            box,
            FrameLayout.LayoutParams(size, size, Gravity.CENTER_HORIZONTAL or Gravity.BOTTOM).apply { bottomMargin = dp(96f) }
        )

        val ring = View(this)
        ring.background = oval(Color.argb(244, 255, 255, 255), accent, 3f)
        ring.elevation = dp(6f).toFloat()
        box.addView(ring, FrameLayout.LayoutParams(2 * r, 2 * r, Gravity.CENTER))

        val msg = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(6f), 0, dp(6f), 0)
        }
        msg.addView(TextView(this).apply {
            text = i.getStringExtra("title") ?: ""
            textSize = 15f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(Color.parseColor("#1A2438"))
            gravity = Gravity.CENTER
            maxLines = 2
        })
        msg.addView(TextView(this).apply {
            text = i.getStringExtra("text") ?: ""
            textSize = 12f
            setTextColor(Color.parseColor("#44506A"))
            gravity = Gravity.CENTER
            maxLines = 3
        })
        msg.elevation = dp(7f).toFloat()
        box.addView(msg, FrameLayout.LayoutParams(2 * r - dp(76f), 2 * r - dp(76f), Gravity.CENTER))

        val items = buttonsFor(i)
        items.forEachIndexed { k, b ->
            val ang = Math.toRadians(-90.0 + 360.0 * k / items.size)
            val cx = size / 2 + (r * cos(ang)).toInt()
            val cy = size / 2 + (r * sin(ang)).toInt()
            val v = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = oval(b.fill)
                elevation = dp(8f).toFloat()
                contentDescription = b.label
                setOnClickListener { act(i, b) }
            }
            v.addView(TextView(this).apply {
                text = b.sym
                textSize = 20f
                includeFontPadding = false
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
            })
            v.addView(TextView(this).apply {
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
        setContentView(root)
    }

    private fun act(i: Intent, b: Btn) {
        if (b.op != "close") {
            val x = Intent(this, ReminderReceiver::class.java).setAction(Reminders.ACTION_DO)
                .putExtra("op", b.op).putExtra("v", b.v)
                .putExtra("kind", i.getStringExtra("kind")).putExtra("id", i.getStringExtra("id"))
                .putExtra("date", i.getStringExtra("date")).putExtra("nid", i.getIntExtra("nid", 0))
                .putExtra("title", i.getStringExtra("title")).putExtra("text", i.getStringExtra("text"))
                .putExtra("color", i.getIntExtra("color", Color.BLUE)).putExtra("style", i.getStringExtra("style"))
                .putExtra("role", i.getStringExtra("role")).putExtra("vol", i.getIntExtra("vol", 0))
            sendBroadcast(x)
        }
        finish()
    }
}

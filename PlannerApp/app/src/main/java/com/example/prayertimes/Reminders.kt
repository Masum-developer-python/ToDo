package com.example.prayertimes

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.Icon
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.widget.RemoteViews
import org.json.JSONObject
import java.util.Calendar
import java.util.TimeZone

/**
 * কাজ ও নামাজের রিমাইন্ডার।
 * কাজ: (ক) কত আগে সাধারণ নোটিফিকেশন (ডিফল্ট ৩০ মিনিট, ফোনের সাউন্ড/ভাইব্রেট/সাইলেন্ট মোড মানে),
 *       (খ) শুরুর ১-৫ মিনিট আগে স্ক্রিন-জাগানো সতর্কতা (ডিফল্ট ২ মিনিট)।
 * নামাজ: ওয়াক্ত শুরুতে আযানের অংশ (res/raw/azan_hayya থাকলে), শেষের আগে "সালাত, সালাত" (res/raw/salat_salat থাকলে);
 *       নোটিফিকেশনে ৫টি অবস্থা-বোতাম।
 */
object Reminders {
    const val ACTION_FIRE = "com.example.prayertimes.REMIND_FIRE"
    const val ACTION_DO = "com.example.prayertimes.REMIND_DO"
    const val ACTION_SNOOZE_FIRE = "com.example.prayertimes.REMIND_SNOOZE_FIRE"
    private const val CH_N = "tasks_n3"
    private const val CH_A = "tasks_a3"
    private const val CH_S = "start3"
    private const val CH_PR = "pray3"
    private val OLD_CH = listOf("tasks_n", "tasks_a", "prayer", "pray_start2", "pray_start2a", "pray_end2", "pray_end2s")

    class Ev(
        val kind: String, val id: String, val date: String, val whenMs: Long,
        val title: String, val text: String, val color: Int, val style: String, val role: String,
        val vol: Int = 0
    ) {
        val key: String get() = "$kind|$id|$date|$whenMs"
        val nid: Int get() = ("$kind|$id|$date").hashCode() and 0x7FFFFF
    }

    class Cfg(
        val on: Boolean, val lead: Int, val warn: Int, val style: String, val snooze: Int, val pray: Boolean, val prayEnd: Boolean,
        val azanOn: Boolean = true, val azanVol: Int = 45, val mid: Boolean = true, val parts: Int = 6,
        val v0: Int = 45, val vstep: Int = 10, val vmax: Int = 65, val finalMin: Int = 30, val ringSec: Int = 30,
        val silentVol: Int = 25
    )

    fun settings(ctx: Context): Cfg {
        val o = try { JSONObject(Prefs.db(ctx) ?: "{}").optJSONObject("rem") } catch (e: Exception) { null }
        return Cfg(
            o?.optBoolean("on", true) ?: true, o?.optInt("lead", 30) ?: 30, o?.optInt("warn", 2) ?: 2,
            o?.optString("style", "n") ?: "n", o?.optInt("snooze", 10) ?: 10,
            o?.optBoolean("pray", true) ?: true, o?.optBoolean("prayEnd", true) ?: true,
            o?.optBoolean("azanOn", true) ?: true, (o?.optInt("azanVol", 45) ?: 45).coerceIn(0, 100),
            o?.optBoolean("mid", true) ?: true, (o?.optInt("parts", 6) ?: 6).coerceIn(2, 12),
            (o?.optInt("v0", 45) ?: 45).coerceIn(0, 100), (o?.optInt("vstep", 10) ?: 10).coerceIn(0, 50),
            (o?.optInt("vmax", 65) ?: 65).coerceIn(0, 100), (o?.optInt("finalMin", 30) ?: 30).coerceIn(5, 120),
            (o?.optInt("ringSec", 30) ?: 30).coerceIn(5, 300), (o?.optInt("silentVol", 25) ?: 25).coerceIn(0, 100)
        )
    }

    private fun epoch(date: String, h: Double, tz: Double): Long {
        val c = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        c.clear()
        c.set(date.substring(0, 4).toInt(), date.substring(5, 7).toInt() - 1, date.substring(8, 10).toInt())
        return c.timeInMillis + (h * 3600000).toLong() - (tz * 3600000).toLong()
    }

    /** আজ ও পরের দুই দিনের সব সম্ভাব্য রিমাইন্ডার */
    fun events(ctx: Context): List<Ev> {
        val cfg = settings(ctx)
        if (!cfg.on) return emptyList()
        val tz = Prefs.load(ctx).tz
        val iso = WidgetRenderer.snap(ctx).iso
        val out = ArrayList<Ev>()
        for (k in 0..2) {
            val date = Planner.shiftDate(iso, k)
            val items = if (BuildConfig.PRAYER_ONLY) emptyList() else Planner.today(ctx, date)
            // ছোট কাজের মূল = তার সময়ের আগের সবচেয়ে কাছের মূল-কাজ-স্লট
            fun parentOf(j: Planner.Job, startH: Double): Planner.Item? {
                val c = items.filter { it.job.parent && it.job.id == j.pid }
                if (c.isEmpty()) return null
                return c.filter { it.startH <= startH + 0.001 }.maxByOrNull { it.startH } ?: c.minByOrNull { it.startH }
            }
            for (it in items) {
                if (it.status.isNotEmpty()) continue
                val j = it.job
                if (j.rem == "off") continue
                val p = if (j.pid.isEmpty()) null else parentOf(j, it.startH)
                val role = if (j.parent) "parent" else if (p != null) "sub" else "normal"
                if (role == "sub" && p!!.status != "done") continue
                val style = if (j.rem == "n" || j.rem == "a") j.rem else cfg.style
                val range = WidgetRenderer.bn(it.at + (if (it.end.isNotEmpty()) "–" + it.end else ""))
                val title = (if (role == "sub") p!!.job.title + " › " else "") + it.label
                val startMs = epoch(date, it.startH, tz)
                fun txt(m: Int) = if (m > 0) WidgetRenderer.bn("$m") + " মিনিট পরে শুরু · " + range else "এখন শুরু · $range"
                if (role == "sub") {
                    out.add(Ev("ts", it.sid, date, startMs, title, txt(0), j.color, style, role))
                    val ending = it.endH?.let { epoch(date, it, tz) - 300_000L }
                    if (ending != null && ending > startMs) {
                        out.add(Ev("te", it.sid, date, ending, title, "ক্লাস শেষ হতে ৫ মিনিট বাকি · $range", j.color, "n", role))
                    }
                    continue
                }
                if (cfg.lead > 0) {
                    // আগাম সতর্কতা সবসময় সাধারণ নোটিফিকেশন (ফোনের মোড মানে)
                    out.add(Ev("t", it.sid, date, startMs - cfg.lead * 60_000L, title, txt(cfg.lead), j.color, "n", role))
                }
                if (cfg.warn > 0 && cfg.warn != cfg.lead) {
                    out.add(Ev("ts", it.sid, date, startMs - cfg.warn * 60_000L, title, txt(cfg.warn), j.color, style, role))
                } else if (cfg.lead == 0 && cfg.warn == 0) {
                    out.add(Ev("t", it.sid, date, startMs, title, txt(0), j.color, style, role))
                }
            }
            if (cfg.pray) {
                val acked = Prefs.acks(ctx)
                for (pr in Planner.prayers(ctx, date)) {
                    if (prayerCompleted(pr.status) || "stop:${pr.key}@$date" in acked) continue
                    val range = WidgetRenderer.h12(pr.a, false) + "–" + WidgetRenderer.h12(pr.b, false)
                    val a0 = epoch(date, pr.a, tz)
                    val b0 = epoch(date, pr.b, tz)
                    out.add(Ev("p", pr.key, date, a0, pr.name + "-এর ওয়াক্ত শুরু", "ওয়াক্ত $range", pr.color, "n", "prayer", cfg.azanVol))
                    val finalAt = b0 - cfg.finalMin * 60_000L
                    val isAck = (pr.key + "@" + date) in acked
                    // মাঝের রিমাইন্ডার: ওয়াক্তকে সমান ভাগ করে প্রতি ভাগের শেষে, ভলিউম ধাপে ধাপে বাড়ে। "জেনেছি" চাপলে বাদ
                    if (cfg.mid && !isAck) {
                        val n = cfg.parts
                        var idx = 0
                        for (k in 1 until n) {
                            val t = a0 + (b0 - a0) * k / n
                            if (t >= finalAt - 5 * 60_000L) break
                            val v = Math.min(cfg.vmax, cfg.v0 + cfg.vstep * idx)
                            out.add(Ev("pm", pr.key, date, t, "নামাজ, নামাজ — " + pr.name,
                                "ওয়াক্ত " + WidgetRenderer.bn("$k/$n") + " ভাগ গেছে · এখনো চিহ্ন দেওয়া হয়নি", pr.color, "n", "prayer", v))
                            idx++
                        }
                    }
                    // শেষ রিমাইন্ডার
                    if (cfg.prayEnd && finalAt > a0 + 5 * 60_000L) {
                        out.add(Ev("pf", pr.key, date, finalAt, "সালাত, সালাত — " + pr.name,
                            "ওয়াক্ত শেষ হতে " + WidgetRenderer.bn("${cfg.finalMin}") + " মিনিট বাকি", pr.color, "n", "prayer", cfg.vmax))
                    }
                }
            }
        }
        return out
    }

    private fun firePi(ctx: Context): PendingIntent {
        val i = Intent(ctx, ReminderReceiver::class.java).setAction(ACTION_FIRE)
        return PendingIntent.getBroadcast(ctx, 77, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun setExact(ctx: Context, at: Long, pi: PendingIntent) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        try {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    /** পরের অপেক্ষমাণ রিমাইন্ডারের সময়ে একটি অ্যালার্ম বসায় */
    fun reschedule(ctx: Context) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val now = System.currentTimeMillis()
        val fired = Prefs.fired(ctx)
        val evs = events(ctx).filter { it.key !in fired }
        val due = evs.any { it.whenMs <= now + 20_000 && it.whenMs >= now - 15 * 60_000L }
        if (due) { setExact(ctx, now + 1500, firePi(ctx)); return }
        val next = evs.filter { it.whenMs > now + 20_000 }.minByOrNull { it.whenMs }
        if (next == null) am.cancel(firePi(ctx)) else setExact(ctx, next.whenMs, firePi(ctx))
    }

    /** সময় হয়ে যাওয়া রিমাইন্ডারগুলো দেখায় */
    fun fireDue(ctx: Context) {
        val now = System.currentTimeMillis()
        val fired = Prefs.fired(ctx).toMutableSet()
        events(ctx).filter { it.whenMs <= now + 20_000 && it.whenMs >= now - 15 * 60_000L && it.key !in fired }
            .sortedBy { it.whenMs }.forEach { show(ctx, it); fired.add(it.key) }
        val keep = fired.filter { (it.substringAfterLast('|').toLongOrNull() ?: 0L) > now - 2 * 86_400_000L }.toSet()
        Prefs.setFired(ctx, keep)
        reschedule(ctx)
    }

    /** res/raw-এ আপনার দেওয়া অডিও থাকলে তার Uri, নইলে null */
    private fun rawUri(ctx: Context, name: String): Uri? {
        val id = ctx.resources.getIdentifier(name, "raw", ctx.packageName)
        return if (id != 0) Uri.parse("android.resource://${ctx.packageName}/$id") else null
    }

    private fun hasRaw(ctx: Context, name: String) = ctx.resources.getIdentifier(name, "raw", ctx.packageName) != 0
    /** অডিও ফাইল থাকলে নোটিফিকেশন নিজে নিঃশব্দ (শব্দ AudioService বাজায়, নিজস্ব ভলিউমে); না থাকলে ফোনের সাধারণ শব্দ */
    private fun prayCh(ctx: Context) = CH_PR + (if (hasRaw(ctx, "salat_salat") && hasRaw(ctx, "azan_hayya")) "" else "d")

    /**
     * চ্যানেলের নতুন নাম (v2): আগের তৈরি "সাইলেন্ট" চ্যানেল পুরনো নামে আটকে ছিল, নতুন নামে শব্দ ও ভাইব্রেশন আবার চালু হয়।
     * শব্দ USAGE_NOTIFICATION — ফোনের সাইলেন্ট/ভাইব্রেট/সাউন্ড মোড মেনে চলে।
     */
    fun ensureChannels(ctx: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        OLD_CH.forEach { try { nm.deleteNotificationChannel(it) } catch (e: Exception) { } }
        val aaN = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        val aaA = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        val notifUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM) ?: notifUri
        fun ch(id: String, name: String, desc: String, color: Int, pattern: LongArray, uri: Uri?, aa: AudioAttributes) {
            val c = NotificationChannel(id, name, NotificationManager.IMPORTANCE_HIGH)
            c.description = desc
            c.enableLights(true)
            c.lightColor = color
            c.enableVibration(true)
            c.vibrationPattern = pattern
            if (uri == null) c.setSound(null, null) else c.setSound(uri, aa)
            c.lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            nm.createNotificationChannel(c)
        }
        val vib = longArrayOf(0, 300, 200, 300)
        ch(CH_N, "কাজের আগাম রিমাইন্ডার", "কাজ শুরুর আগে সাধারণ নোটিফিকেশন", Color.BLUE, vib, null, aaN)
        ch(CH_S, "কাজ শুরুর সতর্কতা", "শুরুর ঠিক আগে — স্ক্রিন জ্বলে", Color.BLUE, longArrayOf(0, 400, 200, 400), null, aaN)
        ch(CH_A, "অ্যালার্ম", "জোরালো অ্যালার্মের মতো রিমাইন্ডার", Color.RED, longArrayOf(0, 700, 300, 700, 300, 700), null, aaA)
        ch(prayCh(ctx), "নামাজের রিমাইন্ডার", "ওয়াক্ত শুরু, মাঝের ও শেষের রিমাইন্ডার — ভাইব্রেশনসহ", Color.GREEN, vib,
            if (prayCh(ctx).endsWith("d")) notifUri else null, aaN)
    }

    private fun prayerCompleted(status: String?) = status == "m" || status == "g" || status == "s"

    fun isDone(ctx: Context, kind: String, id: String, date: String): Boolean {
        if (id == "test") return false
        return try {
            if (kind.startsWith("t")) {
                val it = Planner.today(ctx, date).firstOrNull { x -> x.sid == id }
                it == null || it.status.isNotEmpty()
            } else {
                val a = Prefs.acks(ctx)
                val key = "$id@$date"
                "stop:$key" in a || (kind == "pm" && key in a) ||
                    prayerCompleted(Planner.prayers(ctx, date).firstOrNull { it.key == id }?.status)
            }
        } catch (e: Exception) { false }
    }

    /** ইতিমধ্যে শেষ/চিহ্নিত কাজের নোটিফিকেশন সরায় (অ্যাপ বা উইজেট থেকে করা হলেও) */
    fun cleanup(ctx: Context) {
        if (Build.VERSION.SDK_INT < 23) return
        try {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            for (sbn in nm.activeNotifications) {
                val ex = sbn.notification.extras
                val k = ex.getString("rkind") ?: continue
                if (isDone(ctx, k, ex.getString("rid") ?: "", ex.getString("rdate") ?: "")) nm.cancel(sbn.id)
            }
        } catch (e: Exception) { }
    }

    fun evFrom(i: Intent): Ev = Ev(
        i.getStringExtra("kind") ?: "t", i.getStringExtra("id") ?: "", i.getStringExtra("date") ?: "",
        System.currentTimeMillis(), i.getStringExtra("title") ?: "", i.getStringExtra("text") ?: "",
        i.getIntExtra("color", Color.BLUE), i.getStringExtra("style") ?: "n", i.getStringExtra("role") ?: "normal",
        i.getIntExtra("vol", 0)
    )

    /** স্নুজ: কয়েক মিনিট পরে একই রিমাইন্ডার আবার */
    fun snooze(ctx: Context, e: Ev) {
        val mins = settings(ctx).snooze
        val i = Intent(ctx, ReminderReceiver::class.java).setAction(ACTION_SNOOZE_FIRE)
            .putExtra("kind", e.kind).putExtra("id", e.id).putExtra("date", e.date)
            .putExtra("title", e.title).putExtra("text", e.text).putExtra("color", e.color)
            .putExtra("style", e.style).putExtra("role", e.role).putExtra("vol", e.vol)
        val pi = PendingIntent.getBroadcast(ctx, 10_000_000 + e.nid, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        setExact(ctx, System.currentTimeMillis() + mins * 60_000L, pi)
    }

    fun test(ctx: Context) {
        ensureChannels(ctx)
        val st = settings(ctx).style
        show(ctx, Ev("ts", "test", "", System.currentTimeMillis(), "পরীক্ষা: কাজের রিমাইন্ডার",
            "এভাবে নোটিফিকেশন আসবে — শব্দ ও ভাইব্রেশন ফোনের মোড অনুযায়ী", Color.parseColor("#24396C"), st, "normal"))
        show(ctx, Ev("pm", "test", "", System.currentTimeMillis(), "পরীক্ষা: নামাজ, নামাজ",
            "ভলিউম ${settings(ctx).v0}% · নিচে ৫টি বোতাম ও \"জেনেছি\"", Color.parseColor("#1B8A3A"), "n", "prayer", settings(ctx).v0))
    }

    /** নির্দিষ্ট ধরনের পরীক্ষা: delaySec সেকেন্ড পরে (স্ক্রিন বন্ধ রেখে লকস্ক্রিনও দেখা যায়); ০ হলে এখনই */
    fun testKind(ctx: Context, kind: String, delaySec: Int) {
        ensureChannels(ctx)
        val c = settings(ctx)
        val g = Color.parseColor("#1B8A3A")
        val b = Color.parseColor("#24396C")
        val now = System.currentTimeMillis()
        val e = when (kind) {
            "azan" -> Ev("p", "test", "", now, "পরীক্ষা: ওয়াক্ত শুরু", "আযানের অংশ · ভলিউম ${c.azanVol}%", g, "n", "prayer", c.azanVol)
            "pm1" -> Ev("pm", "test", "", now, "পরীক্ষা: নামাজ, নামাজ (১ম)", "ভলিউম ${c.v0}%", g, "n", "prayer", c.v0)
            "pm2" -> Ev("pm", "test", "", now, "পরীক্ষা: নামাজ, নামাজ (শেষ ধাপ)", "ভলিউম ${c.vmax}%", g, "n", "prayer", c.vmax)
            "pf" -> Ev("pf", "test", "", now, "পরীক্ষা: সালাত, সালাত — শেষ রিমাইন্ডার", "ওয়াক্ত শেষ হতে ${c.finalMin} মিনিট বাকি", g, "n", "prayer", c.vmax)
            "lead" -> Ev("t", "test", "", now, "পরীক্ষা: আগাম রিমাইন্ডার", "${c.lead} মিনিট পরে শুরু", b, "n", "normal")
            "warn" -> Ev("ts", "test", "", now, "পরীক্ষা: শুরুর সতর্কতা", "${c.warn} মিনিট পরে শুরু (স্ক্রিন জ্বলবে)", b, c.style, "normal")
            else -> Ev("ts", "test", "", now, "পরীক্ষা: অ্যালার্ম", "${c.ringSec} সেকেন্ড বাজবে", b, "a", "normal")
        }
        if (delaySec <= 0) { show(ctx, e); return }
        val i = Intent(ctx, ReminderReceiver::class.java).setAction(ACTION_SNOOZE_FIRE)
            .putExtra("kind", e.kind).putExtra("id", e.id).putExtra("date", e.date)
            .putExtra("title", e.title).putExtra("text", e.text).putExtra("color", e.color)
            .putExtra("style", e.style).putExtra("role", e.role).putExtra("vol", e.vol)
        val pi = PendingIntent.getBroadcast(ctx, 20_000_000 + (kind.hashCode() and 0xFFFF), i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        setExact(ctx, now + delaySec * 1000L, pi)
    }

    /** স্ক্রিন জ্বালায় (বন্ধ থাকলে) — সময় হলে নোটিফিকেশন চোখে পড়ার জন্য */
    @Suppress("DEPRECATION")
    private fun wake(ctx: Context) {
        try {
            val pm = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
            val wl = pm.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP or PowerManager.ON_AFTER_RELEASE,
                "planner:reminder"
            )
            wl.acquire(8_000L)
        } catch (e: Exception) { }
    }

    /** ভাসমান পপআপ: "অন্য অ্যাপের ওপর দেখানো" অনুমতি থাকলে ও সেটিংস চালু থাকলে */
    fun popupWanted(ctx: Context): Boolean =
        try { JSONObject(Prefs.db(ctx) ?: "{}").optJSONObject("rem")?.optBoolean("popup", true) ?: true } catch (x: Exception) { true }

    /** লক স্ক্রিনে পপআপ খুলতে "full-screen intent" অনুমতি লাগে (Android 14+ এ ব্যবহারকারীকে দিতে হতে পারে) */
    fun canFsi(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 34 || ctx.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()

    fun popupOn(ctx: Context): Boolean =
        popupWanted(ctx) && (android.provider.Settings.canDrawOverlays(ctx) || canFsi(ctx))

    fun popupIntent(ctx: Context, e: Ev): Intent = Intent(ctx, ReminderPopupActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        .putExtra("kind", e.kind).putExtra("id", e.id).putExtra("date", e.date).putExtra("nid", e.nid)
        .putExtra("title", e.title).putExtra("text", e.text).putExtra("color", e.color)
        .putExtra("style", e.style).putExtra("role", e.role).putExtra("vol", e.vol)

    private fun launchPopup(ctx: Context, e: Ev) {
        try { ctx.startActivity(popupIntent(ctx, e)) } catch (x: Exception) { }
    }

    fun show(ctx: Context, e: Ev) {
        if (isDone(ctx, e.kind, e.id, e.date)) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (!nm.areNotificationsEnabled()) return
        ensureChannels(ctx)
        val isTask = e.kind.startsWith("t")
        val alarm = isTask && e.style == "a"
        val chan = when {
            !isTask -> prayCh(ctx)
            alarm -> CH_A
            e.kind == "ts" -> CH_S
            else -> CH_N
        }
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(ctx, chan) else Notification.Builder(ctx)
        b.setSmallIcon(R.drawable.ic_notif)
            .setContentTitle(e.title).setContentText(e.text)
            .setColor(e.color).setAutoCancel(false).setShowWhen(true)
            .setCategory(if (alarm) Notification.CATEGORY_ALARM else Notification.CATEGORY_REMINDER)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
        if (Build.VERSION.SDK_INT < 26) {
            b.setPriority(Notification.PRIORITY_HIGH).setDefaults(Notification.DEFAULT_VIBRATE or Notification.DEFAULT_LIGHTS)
        }
        val ex = Bundle()
        ex.putString("rkind", e.kind); ex.putString("rid", e.id); ex.putString("rdate", e.date)
        b.addExtras(ex)

        val open = Intent(ctx, MainActivity::class.java).putExtra("mode", "day").putExtra("date", e.date)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        if (!isTask) open.putExtra("pray", "${e.id}@${e.date}")
        val openPi = PendingIntent.getActivity(ctx, e.nid, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val popup = popupOn(ctx)
        val popupPi = if (popup) PendingIntent.getActivity(ctx, e.nid + 1, popupIntent(ctx, e), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE) else null
        b.setContentIntent(popupPi ?: openPi)

        fun actPi(idx: Int, op: String, v: String = ""): PendingIntent {
            val i = Intent(ctx, ReminderReceiver::class.java).setAction(ACTION_DO)
                .putExtra("op", op).putExtra("v", v).putExtra("kind", e.kind).putExtra("id", e.id)
                .putExtra("date", e.date).putExtra("nid", e.nid).putExtra("title", e.title)
                .putExtra("text", e.text).putExtra("color", e.color).putExtra("style", e.style).putExtra("role", e.role)
                .putExtra("vol", e.vol)
            return PendingIntent.getBroadcast(ctx, (e.nid and 0xFFFFF) * 8 + idx, i,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }
        fun act(idx: Int, label: String, op: String, v: String = ""): Notification.Action =
            Notification.Action.Builder(Icon.createWithResource(ctx, R.drawable.ic_notif), label, actPi(idx, op, v)).build()

        if (popup && !isTask) {
            // পপআপ সরে গেলেও নোটিফিকেশন বার থেকে শব্দ/রিমাইন্ডার বন্ধ করা যায়
            b.setStyle(Notification.BigTextStyle().bigText(e.text))
            if (e.kind != "pf") b.addAction(act(5, "✔ জেনেছি", "ack"))
            b.addAction(act(6, "✕ বন্ধ", "stop_pray"))
        } else if (!isTask) {
            // নামাজ: ৫টি অবস্থা-বোতাম (ছোট ও বড় দুই রূপেই দেখা যায়)
            val rv = RemoteViews(ctx.packageName, R.layout.notif_pray)
            val shortName = when {
                e.title.contains("— ") -> e.title.substringAfter("— ")
                e.title.contains("-এর") -> e.title.substringBefore("-এর")
                else -> e.title
            }
            val volText = if (e.vol > 0 && e.kind != "pf") " " + WidgetRenderer.bn("(${e.vol}%)") else ""
            rv.setTextViewText(R.id.np_title, shortName + volText)
            rv.setTextViewText(R.id.np_text, "")
            fun btn(id: Int, idx: Int, v: String, sym: String, label: String) {
                val s = SpannableString("$sym\n$label")
                s.setSpan(RelativeSizeSpan(1.7f), 0, sym.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                rv.setTextViewText(id, s)
                rv.setOnClickPendingIntent(id, actPi(idx, "pray", v))
            }
            btn(R.id.np_m, 0, "m", "✓✓", "মসজিদে")
            btn(R.id.np_g, 1, "g", "✓", "জামাত")
            btn(R.id.np_s, 2, "s", "✓", "একাকি")
            btn(R.id.np_q, 3, "q", "✗", "কাজা")
            btn(R.id.np_x, 4, "x", "✗", "হয়নি")
            rv.setOnClickPendingIntent(R.id.np_stop, actPi(6, "stop_pray"))
            if (e.kind == "pf") rv.setViewVisibility(R.id.np_ack, android.view.View.GONE)
            else rv.setOnClickPendingIntent(R.id.np_ack, actPi(5, "ack"))
            b.setStyle(Notification.DecoratedCustomViewStyle())
            b.setCustomContentView(rv)
            b.setCustomBigContentView(rv)
        } else {
            b.setStyle(Notification.BigTextStyle().bigText(e.text))
            when (e.role) {
                "parent" -> {
                    b.addAction(act(0, "✓ উপস্থিত", "done"))
                    b.addAction(act(1, "✗ অনুপস্থিত", "skip"))
                    b.addAction(act(2, "⏰ স্নুজ", "snooze"))
                }
                "sub" -> {
                    b.addAction(act(0, "✓ হয়েছে", "done"))
                    b.addAction(act(1, "✗ অফ গেছে", "skip"))
                    b.addAction(act(2, "⏰ স্নুজ", "snooze"))
                }
                else -> {
                    b.addAction(act(0, "✓ শেষ", "done"))
                    b.addAction(act(1, "✗ বাদ", "skip"))
                    b.addAction(act(2, "⏰ স্নুজ", "snooze"))
                }
            }
        }
        if (alarm) {
            b.setFullScreenIntent(popupPi ?: openPi, true)
            if (Build.VERSION.SDK_INT >= 26) b.setTimeoutAfter(settings(ctx).ringSec * 1000L)
            if (Build.VERSION.SDK_INT < 26) {
                b.setVibrate(longArrayOf(0, 700, 300, 700, 300, 700))
            }
        }
        if (!alarm && popupPi != null && canFsi(ctx)) b.setFullScreenIntent(popupPi, true)
        val n = b.build()
        if (alarm) n.flags = n.flags or Notification.FLAG_INSISTENT
        // শুরুর সতর্কতা, ওয়াক্ত শুরু ও অ্যালার্মে স্ক্রিন জ্বলে ওঠে
        if (e.kind == "ts" || e.kind == "te" || !isTask || alarm) wake(ctx)
        nm.notify(e.nid, n)
        // ওভারলে-অনুমতি না থাকলেও চেষ্টা (MIUI "ব্যাকগ্রাউন্ড পপ-আপ" অনুমতিতে চলতে পারে); ব্যর্থ হলে launchPopup নিজে ধরে নেয়
        if (popupWanted(ctx)) {
            // আনলক অবস্থা: full-screen intent চলে না, ব্যাকগ্রাউন্ড অ্যাক্টিভিটিও আটকায় — তাই সরাসরি ভাসমান ওভারলে।
            // লক/স্ক্রিন-বন্ধ: full-screen intent-এর অ্যাক্টিভিটি। ওভারলে ব্যর্থ হলেও অ্যাক্টিভিটিতে ফিরে যায়।
            val autoMs = if (alarm) settings(ctx).ringSec * 1000L else 15 * 60_000L
            val shown = ReminderOverlay.isUnlocked(ctx) && ReminderOverlay.show(ctx, popupIntent(ctx, e), autoMs)
            if (!shown) launchPopup(ctx, e)
        }
        if (isTask) {
            AudioService.play(ctx, if (alarm) "system_alarm" else "system_notification",
                if (e.kind == "te") 50 else if (alarm) 75 else 60, false, 100)
        }
        if (!isTask && hasRaw(ctx, "salat_salat") && hasRaw(ctx, "azan_hayya")) {
            // নিজস্ব ভলিউমে শব্দ: ওয়াক্ত শুরুতে আযান, তারপর "আসসালাত" রিমাইন্ডার
            val cf = settings(ctx)
            if (e.kind == "p") { if (cf.azanOn) AudioService.play(ctx, "azan_hayya", e.vol, false, cf.silentVol) }
            else AudioService.play(ctx, "salat_salat", e.vol, false, cf.silentVol)
        }
    }
}

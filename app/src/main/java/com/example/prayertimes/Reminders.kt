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
import android.os.Build
import android.os.Bundle
import org.json.JSONObject
import java.util.Calendar
import java.util.TimeZone

/** কাজ ও নামাজের রিমাইন্ডার: নোটিফিকেশন / অ্যালার্ম, শেষ-বাদ-স্নুজ বোতামসহ */
object Reminders {
    const val ACTION_FIRE = "com.example.prayertimes.REMIND_FIRE"
    const val ACTION_DO = "com.example.prayertimes.REMIND_DO"
    const val ACTION_SNOOZE_FIRE = "com.example.prayertimes.REMIND_SNOOZE_FIRE"
    private const val CH_N = "tasks_n"
    private const val CH_A = "tasks_a"
    private const val CH_P = "prayer"

    class Ev(
        val kind: String, val id: String, val date: String, val whenMs: Long,
        val title: String, val text: String, val color: Int, val style: String, val role: String
    ) {
        val key: String get() = "$kind|$id|$date|$whenMs"
        val nid: Int get() = ("$kind|$id|$date").hashCode() and 0x7FFFFF
    }

    class Cfg(val on: Boolean, val lead: Int, val style: String, val snooze: Int, val pray: Boolean, val prayEnd: Boolean)

    fun settings(ctx: Context): Cfg {
        val o = try { JSONObject(Prefs.db(ctx) ?: "{}").optJSONObject("rem") } catch (e: Exception) { null }
        return Cfg(
            o?.optBoolean("on", true) ?: true, o?.optInt("lead", 0) ?: 0,
            o?.optString("style", "n") ?: "n", o?.optInt("snooze", 10) ?: 10,
            o?.optBoolean("pray", true) ?: true, o?.optBoolean("prayEnd", true) ?: true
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
            val items = Planner.today(ctx, date)
            val parents = items.filter { it.job.parent }.associateBy { it.job.id }
            for (it in items) {
                if (it.status.isNotEmpty()) continue
                val j = it.job
                if (j.rem == "off") continue
                val p = parents[j.pid]
                val role = if (j.parent) "parent" else if (p != null) "sub" else "normal"
                if (role == "sub" && p!!.status != "done") continue
                val style = if (j.rem == "n" || j.rem == "a") j.rem else cfg.style
                val range = WidgetRenderer.bn(it.at + (if (it.end.isNotEmpty()) "–" + it.end else ""))
                val text = (if (cfg.lead > 0) WidgetRenderer.bn("${cfg.lead}") + " মিনিট পরে শুরু · " else "") + range
                val title = (if (role == "sub") p!!.job.title + " › " else "") + it.label
                out.add(Ev("t", it.sid, date, epoch(date, it.startH, tz) - cfg.lead * 60_000L, title, text, j.color, style, role))
            }
            if (cfg.pray) {
                for (pr in Planner.prayers(ctx, date)) {
                    if (pr.status.isNotEmpty()) continue
                    val range = WidgetRenderer.h12(pr.a, false) + "–" + WidgetRenderer.h12(pr.b, false)
                    out.add(Ev("p", pr.key, date, epoch(date, pr.a, tz), pr.name + "-এর ওয়াক্ত শুরু", "ওয়াক্ত $range", pr.color, "n", "prayer"))
                    if (cfg.prayEnd && pr.b - pr.a >= 1.5) {
                        out.add(Ev("pe", pr.key, date, epoch(date, pr.b - 0.5, tz),
                            pr.name + "-এর ওয়াক্ত শেষ হতে ৩০ মিনিট বাকি", "এখনো চিহ্ন দেওয়া হয়নি", pr.color, "n", "prayer"))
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

    fun ensureChannels(ctx: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val aaN = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        val aaA = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        val notifUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM) ?: notifUri
        fun ch(id: String, name: String, desc: String, color: Int, pattern: LongArray, uri: android.net.Uri, aa: AudioAttributes) {
            val c = NotificationChannel(id, name, NotificationManager.IMPORTANCE_HIGH)
            c.description = desc
            c.enableLights(true)
            c.lightColor = color
            c.enableVibration(true)
            c.vibrationPattern = pattern
            c.setSound(uri, aa)
            c.lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            nm.createNotificationChannel(c)
        }
        ch(CH_N, "কাজের রিমাইন্ডার", "কাজের সময়ে নোটিফিকেশন", Color.BLUE, longArrayOf(0, 300, 200, 300), notifUri, aaN)
        ch(CH_A, "অ্যালার্ম", "জোরালো অ্যালার্মের মতো রিমাইন্ডার", Color.RED, longArrayOf(0, 700, 300, 700, 300, 700), alarmUri, aaA)
        ch(CH_P, "নামাজের সময়", "ওয়াক্ত শুরু ও শেষের রিমাইন্ডার", Color.GREEN, longArrayOf(0, 300, 200, 300), notifUri, aaN)
    }

    fun isDone(ctx: Context, kind: String, id: String, date: String): Boolean {
        if (id == "test") return false
        return try {
            if (kind == "t") {
                val it = Planner.today(ctx, date).firstOrNull { x -> x.sid == id }
                it == null || it.status.isNotEmpty()
            } else {
                Planner.prayers(ctx, date).firstOrNull { x -> x.key == id }?.status?.isNotEmpty() == true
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
        i.getIntExtra("color", Color.BLUE), i.getStringExtra("style") ?: "n", i.getStringExtra("role") ?: "normal"
    )

    /** স্নুজ: কয়েক মিনিট পরে একই রিমাইন্ডার আবার */
    fun snooze(ctx: Context, e: Ev) {
        val mins = settings(ctx).snooze
        val i = Intent(ctx, ReminderReceiver::class.java).setAction(ACTION_SNOOZE_FIRE)
            .putExtra("kind", e.kind).putExtra("id", e.id).putExtra("date", e.date)
            .putExtra("title", e.title).putExtra("text", e.text).putExtra("color", e.color)
            .putExtra("style", e.style).putExtra("role", e.role)
        val pi = PendingIntent.getBroadcast(ctx, 10_000_000 + e.nid, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        setExact(ctx, System.currentTimeMillis() + mins * 60_000L, pi)
    }

    fun test(ctx: Context) {
        ensureChannels(ctx)
        val st = settings(ctx).style
        show(ctx, Ev("t", "test", "", System.currentTimeMillis(), "পরীক্ষা: কাজের রিমাইন্ডার",
            "এভাবে নোটিফিকেশন আসবে", Color.parseColor("#24396C"), st, "normal"))
    }

    fun show(ctx: Context, e: Ev) {
        if (isDone(ctx, e.kind, e.id, e.date)) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (!nm.areNotificationsEnabled()) return
        ensureChannels(ctx)
        val alarm = e.kind == "t" && e.style == "a"
        val chan = if (e.kind != "t") CH_P else if (alarm) CH_A else CH_N
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(ctx, chan) else Notification.Builder(ctx)
        b.setSmallIcon(R.drawable.ic_notif)
            .setContentTitle(e.title).setContentText(e.text)
            .setStyle(Notification.BigTextStyle().bigText(e.text))
            .setColor(e.color).setAutoCancel(false).setShowWhen(true)
            .setCategory(if (alarm) Notification.CATEGORY_ALARM else Notification.CATEGORY_REMINDER)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
        if (Build.VERSION.SDK_INT < 26) {
            b.setPriority(Notification.PRIORITY_HIGH).setDefaults(Notification.DEFAULT_ALL)
        }
        val ex = Bundle()
        ex.putString("rkind", e.kind); ex.putString("rid", e.id); ex.putString("rdate", e.date)
        b.addExtras(ex)

        val open = Intent(ctx, MainActivity::class.java).putExtra("mode", "day").putExtra("date", e.date)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        if (e.kind != "t") open.putExtra("pray", "${e.id}@${e.date}")
        val openPi = PendingIntent.getActivity(ctx, e.nid, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        b.setContentIntent(openPi)

        fun act(idx: Int, label: String, op: String, v: String = ""): Notification.Action {
            val i = Intent(ctx, ReminderReceiver::class.java).setAction(ACTION_DO)
                .putExtra("op", op).putExtra("v", v).putExtra("kind", e.kind).putExtra("id", e.id)
                .putExtra("date", e.date).putExtra("nid", e.nid).putExtra("title", e.title)
                .putExtra("text", e.text).putExtra("color", e.color).putExtra("style", e.style).putExtra("role", e.role)
            val pi = PendingIntent.getBroadcast(ctx, (e.nid and 0xFFFFF) * 8 + idx, i,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            return Notification.Action.Builder(Icon.createWithResource(ctx, R.drawable.ic_notif), label, pi).build()
        }
        when {
            e.kind != "t" -> {
                b.addAction(act(0, "✓✓ মসজিদে", "pray", "m"))
                b.addAction(act(1, "✓ জামাত", "pray", "g"))
                b.addAction(act(2, "✓ একাকি", "pray", "s"))
            }
            e.role == "parent" -> {
                b.addAction(act(0, "✓ উপস্থিত", "done"))
                b.addAction(act(1, "✗ অনুপস্থিত", "skip"))
                b.addAction(act(2, "⏰ স্নুজ", "snooze"))
            }
            e.role == "sub" -> {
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
        if (alarm) {
            b.setFullScreenIntent(openPi, true)
            if (Build.VERSION.SDK_INT >= 26) b.setTimeoutAfter(120_000L)
            if (Build.VERSION.SDK_INT < 26) {
                b.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM))
                b.setVibrate(longArrayOf(0, 700, 300, 700, 300, 700))
            }
        }
        val n = b.build()
        if (alarm) n.flags = n.flags or Notification.FLAG_INSISTENT
        nm.notify(e.nid, n)
    }
}

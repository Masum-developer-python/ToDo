package com.example.prayertimes

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.graphics.Color
import android.os.Build
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * GitHub Releases থেকে অ্যাপের নতুন সংস্করণ খোঁজা ও ইনস্টল।
 * রিলিজের ট্যাগ "build-N" → সংস্করণ-কোড ১০০+N (বিল্ডের versionCode-এর সঙ্গে মেলে);
 * ফাইল: পূর্ণ অ্যাপ planner.apk, শুধু-নামাজ অ্যাপ prayer.apk।
 */
object Updater {
    private const val REPO = "Masum-developer-python/ToDo"
    private const val CH = "update"
    const val ACT_RESULT = "com.example.prayertimes.INSTALL_RESULT"

    class Info(val tag: String, val code: Int, val url: String, val size: Long)

    fun apkName(): String = if (BuildConfig.PRAYER_ONLY) "prayer.apk" else "planner.apk"

    @Suppress("DEPRECATION")
    fun curCode(ctx: Context): Int {
        val pi = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        return if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode.toInt() else pi.versionCode
    }

    fun curName(ctx: Context): String = ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: ""

    /** সর্বশেষ রিলিজ; নেটওয়ার্ক/ফরম্যাট সমস্যায় null */
    fun fetch(): Info? {
        return try {
            val c = URL("https://api.github.com/repos/$REPO/releases/latest").openConnection() as HttpURLConnection
            c.connectTimeout = 10_000
            c.readTimeout = 15_000
            c.setRequestProperty("Accept", "application/vnd.github+json")
            c.setRequestProperty("User-Agent", "planner-app-updater")
            if (c.responseCode != 200) return null
            val j = JSONObject(c.inputStream.bufferedReader().readText())
            val tag = j.optString("tag_name")
            val n = Regex("build-(\\d+)").find(tag)?.groupValues?.get(1)?.toIntOrNull() ?: return null
            val assets = j.optJSONArray("assets") ?: return null
            for (i in 0 until assets.length()) {
                val a = assets.optJSONObject(i) ?: continue
                if (a.optString("name") == apkName()) {
                    return Info(tag, 100 + n, a.optString("browser_download_url"), a.optLong("size"))
                }
            }
            null
        } catch (e: Exception) { null }
    }

    /** ("new", info) / ("latest", null) / ("error", null) */
    fun check(ctx: Context): Pair<String, Info?> {
        val i = fetch() ?: return Pair("error", null)
        Prefs.setUpdLast(ctx, System.currentTimeMillis())
        return if (i.code > curCode(ctx)) Pair("new", i) else Pair("latest", null)
    }

    private fun channel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            ctx.getSystemService(NotificationManager::class.java)
                .createNotificationChannel(NotificationChannel(CH, "অ্যাপ আপডেট", NotificationManager.IMPORTANCE_DEFAULT))
        }
    }

    private fun builder(ctx: Context): Notification.Builder {
        channel(ctx)
        return if (Build.VERSION.SDK_INT >= 26) Notification.Builder(ctx, CH) else Notification.Builder(ctx)
    }

    /** "নতুন সংস্করণ — আপডেট করবেন?" */
    fun notifyAvailable(ctx: Context, info: Info) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (!nm.areNotificationsEnabled()) return
        val i = Intent(ctx, UpdateActivity::class.java).putExtra("url", info.url).putExtra("tag", info.tag)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pi = PendingIntent.getActivity(ctx, 4201, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val act = Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(ctx, R.drawable.ic_notif), "⬇ আপডেট", pi).build()
        val n = builder(ctx).setSmallIcon(R.drawable.ic_notif).setColor(Color.parseColor("#24396C"))
            .setContentTitle("নতুন সংস্করণ এসেছে (${info.tag})")
            .setContentText("আপডেট করবেন? চাপলে নামিয়ে ইনস্টল হবে")
            .setContentIntent(pi).addAction(act).setAutoCancel(true).build()
        nm.notify(4201, n)
    }

    /** সিস্টেম নিশ্চিতকরণ চাইলে (পটভূমিতে) — একটি ট্যাপে ইনস্টল */
    fun notifyInstall(ctx: Context, confirm: Intent) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val pi = PendingIntent.getActivity(ctx, 4202, confirm, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = builder(ctx).setSmallIcon(R.drawable.ic_notif).setColor(Color.parseColor("#24396C"))
            .setContentTitle("আপডেট তৈরি").setContentText("ইনস্টল করতে চাপুন")
            .setContentIntent(pi).setAutoCancel(true).build()
        nm.notify(4202, n)
    }

    fun download(ctx: Context, url: String): File? {
        return try {
            val dir = File(ctx.cacheDir, "update").also { it.mkdirs() }
            val f = File(dir, apkName())
            val c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 15_000
            c.readTimeout = 30_000
            c.setRequestProperty("User-Agent", "planner-app-updater")
            if (c.responseCode != 200) return null
            c.inputStream.use { i -> f.outputStream().use { o -> i.copyTo(o) } }
            if (f.length() < 100_000L) null else f
        } catch (e: Exception) { null }
    }

    /** ইনস্টল-সেশন। অ্যান্ড্রয়েড ১২+ এ নিঃশব্দ চেষ্টা (ফোন অনুমতি না দিলে নিশ্চিতকরণ চাইবে) */
    fun install(ctx: Context, f: File): Boolean {
        return try {
            val pi = ctx.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            params.setAppPackageName(ctx.packageName)
            if (Build.VERSION.SDK_INT >= 31) params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            val id = pi.createSession(params)
            pi.openSession(id).use { s ->
                f.inputStream().use { i -> s.openWrite("app", 0, f.length()).use { o -> i.copyTo(o); s.fsync(o) } }
                val it = Intent(ctx, InstallResultReceiver::class.java).setAction(ACT_RESULT)
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                val pend = PendingIntent.getBroadcast(ctx, id, it, flags)
                s.commit(pend.intentSender)
            }
            true
        } catch (e: Exception) { false }
    }

    fun canInstall(ctx: Context): Boolean = Build.VERSION.SDK_INT < 26 || ctx.packageManager.canRequestPackageInstalls()

    /** ব্যাকগ্রাউন্ড চেক: মোড অনুযায়ী জানায় বা নিঃশব্দে ইনস্টল চেষ্টা করে */
    fun background(ctx: Context) {
        val mode = Prefs.updMode(ctx)
        if (mode == "off") return
        val (st, info) = check(ctx)
        if (st != "new" || info == null) return
        if (mode == "auto" && canInstall(ctx)) {
            val f = download(ctx, info.url)
            if (f != null && install(ctx, f)) return
        }
        if (Prefs.updNotified(ctx) != info.tag) {
            Prefs.setUpdNotified(ctx, info.tag)
            notifyAvailable(ctx, info)
        }
    }
}

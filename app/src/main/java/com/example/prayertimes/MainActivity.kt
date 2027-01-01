package com.example.prayertimes

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.print.PrintAttributes
import android.print.PrintManager
import android.provider.Settings
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Base64
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import org.json.JSONObject
import java.io.File

/** পুরো প্ল্যানার (assets/index.html) ওয়েবভিউতে; ডেটা বদলালেই উইজেটে পাঠায় */
class MainActivity : Activity() {
    private lateinit var web: WebView
    private var fileCb: ValueCallback<Array<Uri>>? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        web = WebView(this)
        setContentView(web)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.webViewClient = WebViewClient()
        // ব্যাকআপ লোডের ফাইল-বাছাই (input type=file) চালু করার জন্য
        web.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                view: WebView, callback: ValueCallback<Array<Uri>>, params: FileChooserParams
            ): Boolean {
                fileCb?.onReceiveValue(null)
                fileCb = callback
                val i = Intent(Intent.ACTION_GET_CONTENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                }
                return try {
                    startActivityForResult(Intent.createChooser(i, "ব্যাকআপ ফাইল বাছুন"), REQ_FILE)
                    true
                } catch (e: Exception) {
                    fileCb = null
                    false
                }
            }
        }
        web.addJavascriptInterface(Bridge(applicationContext, this, web), "AndroidBridge")
        load(intent)
        Reminders.ensureChannels(this)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIF)
        PrayerWidgetProvider.refreshAll(this)
        UpdateJobService.schedule(this)
    }


    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == REQ_TREE) {
            val uri = data?.data
            if (resultCode == RESULT_OK && uri != null) {
                try {
                    contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } catch (e: Exception) { }
                Prefs.setPdfTree(this, uri.toString())
                PdfStore.reset()
                Thread {
                    val js = "window.pdfFolderDone&&pdfFolderDone(" + JSONObject.quote(PdfStore.list(applicationContext)) + ")"
                    runOnUiThread { web.evaluateJavascript(js, null) }
                }.start()
            }
        } else if (requestCode == REQ_FILE) {
            val r = if (resultCode == RESULT_OK && data != null)
                WebChromeClient.FileChooserParams.parseResult(resultCode, data) else null
            fileCb?.onReceiveValue(r)
            fileCb = null
        } else {
            super.onActivityResult(requestCode, resultCode, data)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        load(intent)
    }

    private fun load(i: Intent) {
        val mode = i.getStringExtra("mode") ?: "week"
        val add = if (i.getBooleanExtra("add", false)) "&add=1" else ""
        val edit = i.getStringExtra("edit")?.let { "&edit=" + Uri.encode(it) } ?: ""
        val date = i.getStringExtra("date")?.let { "&date=" + Uri.encode(it) } ?: ""
        val pray = i.getStringExtra("pray")?.let { "&pray=" + Uri.encode(it) } ?: ""
        val quick = i.getStringExtra("quick")?.let { "&quick=" + Uri.encode(it) } ?: ""
        val lesson = i.getStringExtra("lesson")?.let { "&lesson=" + Uri.encode(it) } ?: ""
        val notedoc = i.getStringExtra("notedoc")?.let { "&notedoc=" + Uri.encode(it) } ?: ""
        val resume = if (i.getBooleanExtra("resume", false)) "&resume=1" else ""
        web.loadUrl("file:///android_asset/index.html?app=1&mode=$mode$add$edit$date$pray$quick$lesson$notedoc$resume" + (if (BuildConfig.PRAYER_ONLY) "&po=1" else ""))
    }

    /** ব্যাক: আগে পাতার ভেতরের কাজ (খোলা ডকুমেন্ট ছোট করা, ডায়ালগ বন্ধ); কিছু না থাকলে অ্যাপ থেকে বেরোনো */
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        web.evaluateJavascript("(function(){try{return window.appBack?window.appBack():false}catch(e){return false}})()") { r ->
            if (r != "true") super.onBackPressed()
        }
    }

    override fun onDestroy() {
        PdfStore.closeAll()
        super.onDestroy()
    }

    companion object { const val REQ_TREE = 4713
        private const val REQ_FILE = 4711
        private const val REQ_NOTIF = 4712 }

    class Bridge(private val ctx: Context, private val act: Activity? = null, private val web: WebView? = null) {
        private fun toast(msg: String) {
            Handler(Looper.getMainLooper()).post { Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show() }
        }

        /** প্ল্যানারের সম্পূর্ণ ডেটা (JSON) — প্রতিবার save() হলে ও খোলার সময় আসে */
        @JavascriptInterface
        fun saveData(json: String) {
            Prefs.saveDb(ctx, json)
            try {
                val s = JSONObject(json).optJSONObject("settings")
                if (s != null) {
                    val c = Prefs.load(ctx)
                    Prefs.save(ctx, s.optString("lat", c.lat.toString()), s.optString("lon", c.lon.toString()),
                        s.optString("tz", c.tz.toString()), s.optString("method", c.method))
                }
            } catch (e: Exception) { }
            PrayerWidgetProvider.refreshAll(ctx)
        }

        /** সংস্করণ-তথ্য: {name, code, build, edition} */
        @JavascriptInterface
        fun appInfo(): String = JSONObject()
            .put("name", Updater.curName(ctx)).put("code", Updater.curCode(ctx))
            .put("edition", if (BuildConfig.PRAYER_ONLY) "prayer" else "full").toString()

        @JavascriptInterface
        fun fsiOk(): Boolean = Reminders.canFsi(ctx)

        @JavascriptInterface
        fun openFsiSettings() {
            try {
                val i = if (Build.VERSION.SDK_INT >= 34) Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + ctx.packageName))
                else Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e: Exception) { toast("সেটিংস খোলা যায়নি") }
        }

        @JavascriptInterface
        fun openAppDetails() {
            try {
                ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e: Exception) { toast("সেটিংস খোলা যায়নি") }
        }

        @JavascriptInterface
        fun overlayOk(): Boolean = Settings.canDrawOverlays(ctx)

        @JavascriptInterface
        fun openOverlaySettings() {
            try {
                ctx.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e: Exception) { toast("সেটিংস খোলা যায়নি") }
        }

        @JavascriptInterface
        fun updMode(): String = Prefs.updMode(ctx)

        @JavascriptInterface
        fun setUpdMode(m: String) {
            Prefs.setUpdMode(ctx, m)
            UpdateJobService.schedule(ctx)
        }

        /** রোজ কখন আপডেট খোঁজা হবে ("HH:MM") */
        @JavascriptInterface
        fun updTime(): String = Prefs.updTime(ctx)

        /** অ্যাপে রানিং ডকুমেন্ট থাকলে তার নাম (না থাকলে খালি): উইজেটে ডকুমেন্ট-বোতাম দেখায় */
        @JavascriptInterface
        fun docState(t: String) {
            if (Prefs.docRun(ctx) != t) {
                Prefs.setDocRun(ctx, t)
                PrayerWidgetProvider.refreshAll(ctx)
            }
        }

        /** কতক্ষণ পর পর (মিনিট; ০ = বন্ধ) */
        @JavascriptInterface
        fun updEvery(): Int = Prefs.updEvery(ctx)

        @JavascriptInterface
        fun setUpdEvery(m: Int) {
            Prefs.setUpdEvery(ctx, m)
            UpdateJobService.schedule(ctx, true)
            toast(if (Prefs.updEvery(ctx) > 0) "প্রতি " + Prefs.updEvery(ctx) + " মিনিট পর পর আপডেট খোঁজা হবে" else "পর পর খোঁজা বন্ধ")
        }

        /** শেষ ইনস্টল-ত্রুটির বার্তা (খালি = নেই) */
        @JavascriptInterface
        fun updErr(): String = Prefs.updErr(ctx)

        @JavascriptInterface
        fun setUpdTime(t: String) {
            Prefs.setUpdTime(ctx, t)
            // আজকের নতুন সময় পেরিয়ে গেলে এখনই নয়, কাল থেকে; না পেরোলে আজই
            val hm = Prefs.updTime(ctx).split(":")
            val target = java.util.Calendar.getInstance().apply {
                set(java.util.Calendar.HOUR_OF_DAY, hm[0].toInt())
                set(java.util.Calendar.MINUTE, hm[1].toInt())
                set(java.util.Calendar.SECOND, 0)
                set(java.util.Calendar.MILLISECOND, 0)
            }
            val past = target.timeInMillis <= System.currentTimeMillis()
            ctx.getSharedPreferences("daily_update", Context.MODE_PRIVATE).edit()
                .putLong("attempt", if (past) System.currentTimeMillis() else 0L).apply()
            UpdateJobService.schedule(ctx, true)
            toast("আপডেট খোঁজা হবে রোজ " + Prefs.updTime(ctx) + "-এ")
        }

        /** এখনই নতুন সংস্করণ খোঁজে; ফল টোস্টে */
        @JavascriptInterface
        fun checkUpdate() {
            toast("নতুন সংস্করণ খোঁজা হচ্ছে…")
            Thread {
                val (st, info) = Updater.check(ctx)
                when {
                    st == "new" && info != null -> { Updater.notifyAvailable(ctx, info); toast("নতুন সংস্করণ ${info.tag} পাওয়া গেছে — নোটিফিকেশনে \"আপডেট\" চাপুন") }
                    st == "latest" -> toast("আপনি সর্বশেষ সংস্করণেই আছেন")
                    else -> toast("চেক করা যায়নি — ইন্টারনেট দেখুন")
                }
            }.start()
        }

        /** অ্যাপের সেটিংসে "শুনুন" বোতাম: আযান/আসসালাত ক্লিপ নির্দিষ্ট ভলিউমে (০–১০০) বাজায় */
        @JavascriptInterface
        fun playRaw(name: String, vol: Int) {
            if (name == "azan_hayya" || name == "salat_salat") AudioService.play(ctx, name, vol, true, Reminders.settings(ctx).silentVol)
        }

        @JavascriptInterface
        fun stopRaw() { AudioService.stop(ctx) }

        /** ধরন ধরে পরীক্ষা (azan, pm1, pm2, pf, lead, warn, alarm); delay সেকেন্ড পরে */
        @JavascriptInterface
        fun testKind(kind: String, delaySec: Int) {
            Reminders.testKind(ctx, kind, delaySec.coerceIn(0, 120))
            if (delaySec > 0) toast("$delaySec সেকেন্ড পরে নোটিফিকেশন আসবে — স্ক্রিন বন্ধ করে রাখতে পারেন")
        }

        /** নোটিফিকেশনের শব্দ/ভাইব্রেশন/লাইট ফোনের নিজস্ব সেটিংসে বদলানোর পাতা */
        @JavascriptInterface
        fun openNotifSettings() {
            try {
                ctx.startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (e: Exception) { toast("সেটিংস খোলা যায়নি") }
        }

        @JavascriptInterface
        fun openBatterySettings() {
            try {
                ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e: Exception) { toast("সেটিংস খোলা যায়নি") }
        }

        /** প্রিন্ট / PDF হিসেবে সংরক্ষণ (ফোনের প্রিন্ট ডায়ালগ) */
        @JavascriptInterface
        fun printPage(paper: String, margin: Boolean) {
            val a = act ?: return
            val w = web ?: return
            a.runOnUiThread {
                try {
                    val pm = a.getSystemService(Context.PRINT_SERVICE) as PrintManager
                    var size = if (paper.startsWith("A3")) PrintAttributes.MediaSize.ISO_A3 else PrintAttributes.MediaSize.ISO_A4
                    if (paper.contains("landscape")) size = size.asLandscape()
                    val m = if (margin) PrintAttributes.Margins(394, 394, 394, 394) else PrintAttributes.Margins.NO_MARGINS
                    val attrs = PrintAttributes.Builder().setMediaSize(size).setMinMargins(m).build()
                    pm.print("planner", w.createPrintDocumentAdapter("planner"), attrs)
                } catch (e: Exception) {
                    toast("প্রিন্ট শুরু করা যায়নি")
                }
            }
        }

        @JavascriptInterface
        fun testNotification() { Reminders.test(ctx) }

        /** ক্লাস মোড: পিডিএফ-ফোল্ডার বাছাই (একবার; অনুমতি স্থায়ী থাকে) */
        @JavascriptInterface
        fun pickPdfFolder() {
            val a = act ?: return
            a.runOnUiThread {
                try {
                    val i = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                    )
                    a.startActivityForResult(i, MainActivity.REQ_TREE)
                } catch (e: Exception) { toast("ফোল্ডার-বাছাই খোলা যায়নি") }
            }
        }

        @JavascriptInterface
        fun listPdfs(): String = PdfStore.list(ctx)

        /** পৃষ্ঠা আঁকা (পেছনের থ্রেডে); ফল JS-এ pdfDone(id, ok, data, n) */
        @JavascriptInterface
        fun pdfRender(id: Int, name: String, page: Int, width: Int) {
            val w = web ?: return
            Thread {
                val r = PdfStore.render(ctx, name, page, width)
                val js = "window.pdfDone&&pdfDone($id," + r.optBoolean("ok") + "," +
                    JSONObject.quote(r.optString("d")) + "," + r.optInt("n", 0) + ")"
                w.post { w.evaluateJavascript(js, null) }
            }.start()
        }

        /** উইজেটে ✓ চাপা কাজগুলোর তালিকা (JSON) — একবার পড়লে মুছে যায় */
        @JavascriptInterface
        fun takePending(): String = Prefs.takeOps(ctx)

        /** ব্যাকআপ (JSON) ও ছবি (PNG) ফোনের Downloads ফোল্ডারে সংরক্ষণ */
        @JavascriptInterface
        fun saveFile(name: String, mime: String, base64: String) {
            try {
                val bytes = Base64.decode(base64, Base64.DEFAULT)
                if (Build.VERSION.SDK_INT >= 29) {
                    val v = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, name)
                        put(MediaStore.Downloads.MIME_TYPE, mime)
                        put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    }
                    val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v)
                        ?: throw IllegalStateException("insert failed")
                    ctx.contentResolver.openOutputStream(uri)!!.use { it.write(bytes) }
                } else {
                    val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                    dir.mkdirs()
                    File(dir, name).writeBytes(bytes)
                }
                toast("Downloads ফোল্ডারে সংরক্ষিত: $name")
            } catch (e: Exception) {
                toast("সংরক্ষণ ব্যর্থ: " + (e.message ?: ""))
            }
        }
    }
}

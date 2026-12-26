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
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == REQ_FILE) {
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
        web.loadUrl("file:///android_asset/index.html?app=1&mode=$mode$add$edit$date$pray$quick")
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (web.canGoBack()) web.goBack() else super.onBackPressed()
    }

    companion object { private const val REQ_FILE = 4711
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

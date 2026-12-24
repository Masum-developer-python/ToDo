package com.example.prayertimes

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONObject

/** পুরো প্ল্যানার (assets/index.html) ওয়েবভিউতে; ডেটা বদলালেই উইজেটে পাঠায় */
class MainActivity : Activity() {
    private lateinit var web: WebView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        web = WebView(this)
        setContentView(web)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.webViewClient = WebViewClient()
        web.addJavascriptInterface(Bridge(applicationContext), "AndroidBridge")
        load(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        load(intent)
    }

    private fun load(i: Intent) {
        val mode = i.getStringExtra("mode") ?: "week"
        val add = if (i.getBooleanExtra("add", false)) "&add=1" else ""
        web.loadUrl("file:///android_asset/index.html?app=1&mode=$mode$add")
    }

    override fun onBackPressed() {
        if (web.canGoBack()) web.goBack() else super.onBackPressed()
    }

    class Bridge(private val ctx: Context) {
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
    }
}

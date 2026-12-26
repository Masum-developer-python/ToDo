package com.example.prayertimes

import android.annotation.SuppressLint
import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.webkit.JavascriptInterface
import android.webkit.WebView

/** উইজেটের 🧮 থেকে খোলা ভাসমান ক্যালকুলেটর (সাধারণ + সায়েন্টিফিক); বাইরে ট্যাপ করলে বন্ধ */
class CalcActivity : Activity() {
    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.setBackgroundColor(0xFF1F2937.toInt())
        web.addJavascriptInterface(object {
            @JavascriptInterface
            fun close() { runOnUiThread { finish() } }
        }, "CalcBridge")
        setContentView(web)
        web.loadUrl("file:///android_asset/calc.html")
        val dm = resources.displayMetrics
        window.setLayout((dm.widthPixels * 0.94).toInt(), (dm.heightPixels * 0.78).toInt())
        window.setGravity(Gravity.BOTTOM)
        setFinishOnTouchOutside(true)
    }
}

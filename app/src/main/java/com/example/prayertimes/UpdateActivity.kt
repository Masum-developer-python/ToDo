package com.example.prayertimes

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast

/** "আপডেট" ট্যাপে: অনুমতি দেখে, APK নামায় ও ইনস্টল শুরু করে */
class UpdateActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val url = intent.getStringExtra("url") ?: ""
        if (url.isEmpty()) { finish(); return }
        if (!Updater.canInstall(this)) {
            Toast.makeText(this, "এই অ্যাপকে \"অজানা অ্যাপ ইনস্টল\"-এর অনুমতি দিন, তারপর আবার আপডেট চাপুন", Toast.LENGTH_LONG).show()
            try {
                startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
            } catch (e: Exception) { }
            finish()
            return
        }
        Toast.makeText(this, "আপডেট নামছে… একটু অপেক্ষা করুন", Toast.LENGTH_LONG).show()
        Prefs.setUpdInteractive(this)
        val ctx = applicationContext
        Thread {
            val f = Updater.download(ctx, url)
            runOnUiThread {
                if (f == null || !Updater.install(ctx, f)) {
                    Toast.makeText(ctx, "আপডেট নামানো বা শুরু করা যায়নি। ইন্টারনেট দেখে আবার চেষ্টা করুন", Toast.LENGTH_LONG).show()
                }
                finish()
            }
        }.start()
    }
}

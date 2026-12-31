package com.example.prayertimes

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.provider.Settings
import android.widget.Toast

/** "আপডেট" ট্যাপে: অনুমতি দেখে, APK নামায় ও ইনস্টল শুরু করে।
 *  ইনস্টলের নিশ্চিতকরণ-পর্দা এই অ্যাক্টিভিটি (সামনে থাকা অবস্থায়) খোলে — তাই প্রথমবারেই আসে */
class UpdateActivity : Activity() {
    companion object { @Volatile var live: UpdateActivity? = null }

    fun launchConfirm(c: Intent): Boolean {
        return try {
            startActivity(c)
            Handler(mainLooper).postDelayed({ finish() }, 800)
            true
        } catch (e: Exception) { false }
    }

    override fun onDestroy() {
        if (live === this) live = null
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val url = intent.getStringExtra("url") ?: ""
        val size = intent.getLongExtra("size", 0L)
        if (url.isEmpty()) { finish(); return }
        if (!Updater.canInstall(this)) {
            Toast.makeText(this, "এই অ্যাপকে \"অজানা অ্যাপ ইনস্টল\"-এর অনুমতি দিন, তারপর আবার আপডেট চাপুন", Toast.LENGTH_LONG).show()
            try {
                startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
            } catch (e: Exception) { }
            finish()
            return
        }
        live = this
        Prefs.setUpdRetry(this, 0)
        Prefs.setUpdErr(this, "")
        Toast.makeText(this, "আপডেট নামছে… একটু অপেক্ষা করুন", Toast.LENGTH_LONG).show()
        Prefs.setUpdInteractive(this)
        val ctx = applicationContext
        Thread {
            val f = Updater.download(ctx, url, size)
            runOnUiThread {
                if (f == null || !Updater.install(ctx, f)) {
                    Toast.makeText(ctx, "আপডেট নামানো বা শুরু করা যায়নি। ইন্টারনেট দেখে আবার চেষ্টা করুন", Toast.LENGTH_LONG).show()
                    finish()
                } else {
                    // নিশ্চিতকরণ-পর্দা আসা পর্যন্ত অপেক্ষা (সর্বোচ্চ ২ মিনিট)
                    Handler(mainLooper).postDelayed({ if (!isFinishing) finish() }, 120_000)
                }
            }
        }.start()
    }
}

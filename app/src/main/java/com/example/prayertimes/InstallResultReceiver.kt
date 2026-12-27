package com.example.prayertimes

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.widget.Toast

/** ইনস্টল-সেশনের ফল: নিশ্চিতকরণ লাগলে পর্দা খোলে (বা নোটিফিকেশন দেয়) */
class InstallResultReceiver : BroadcastReceiver() {
    @Suppress("DEPRECATION")
    override fun onReceive(ctx: Context, i: Intent) {
        when (i.getIntExtra(PackageInstaller.EXTRA_STATUS, -1)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val c: Intent? = if (Build.VERSION.SDK_INT >= 33) i.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                else i.getParcelableExtra(Intent.EXTRA_INTENT)
                if (c != null) {
                    c.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    if (Prefs.updInteractive(ctx)) {
                        try { ctx.startActivity(c) } catch (e: Exception) { Updater.notifyInstall(ctx, c) }
                    } else Updater.notifyInstall(ctx, c)
                }
            }
            PackageInstaller.STATUS_SUCCESS -> { }
            else -> {
                val m = i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: ""
                Toast.makeText(ctx, "আপডেট ইনস্টল হয়নি: $m", Toast.LENGTH_LONG).show()
            }
        }
    }
}

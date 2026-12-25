package com.example.prayertimes

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/** উইজেটের ✓ / ✎ ট্যাপ ধরে: done = কাজ শেষ; pray_m = মসজিদে জামাত; edit/pray_edit = অ্যাপে খোলে */
class TaskActionActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val op = intent.getStringExtra("op") ?: ""
        val id = intent.getStringExtra("id") ?: ""
        val date = intent.getStringExtra("date") ?: ""
        val flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        if (op == "done" && id.isNotEmpty() && date.isNotEmpty()) {
            Planner.setStatus(this, id, date, "done")
            PrayerWidgetProvider.refreshAll(this)
        } else if (op == "pray_m" && id.isNotEmpty() && date.isNotEmpty()) {
            Planner.setPray(this, id, date, "m")
            PrayerWidgetProvider.refreshAll(this)
        } else if (op == "edit" && id.isNotEmpty()) {
            startActivity(
                Intent(this, MainActivity::class.java)
                    .putExtra("mode", "day").putExtra("edit", id).putExtra("date", date).addFlags(flags)
            )
        } else if (op == "pray_edit" && id.isNotEmpty() && date.isNotEmpty()) {
            startActivity(
                Intent(this, MainActivity::class.java)
                    .putExtra("mode", "day").putExtra("pray", "$id@$date").putExtra("date", date).addFlags(flags)
            )
        }
        finish()
    }
}

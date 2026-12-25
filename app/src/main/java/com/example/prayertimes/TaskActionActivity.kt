package com.example.prayertimes

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/** উইজেটের ✓ / ✎ ট্যাপ ধরে: ✓ = কাজ শেষ করে সঙ্গে সঙ্গে বন্ধ; ✎ = প্ল্যানারে সম্পাদনা খোলে */
class TaskActionActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val op = intent.getStringExtra("op") ?: ""
        val id = intent.getStringExtra("id") ?: ""
        val date = intent.getStringExtra("date") ?: ""
        if (op == "done" && id.isNotEmpty() && date.isNotEmpty()) {
            Planner.setStatus(this, id, date, "done")
            PrayerWidgetProvider.refreshAll(this)
        } else if (op == "edit" && id.isNotEmpty()) {
            startActivity(
                Intent(this, MainActivity::class.java)
                    .putExtra("mode", "day").putExtra("edit", id).putExtra("date", date)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
        }
        finish()
    }
}

package com.example.prayertimes

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/** উইজেটের আইকন ট্যাপ ধরে কাজ করে ও সঙ্গে সঙ্গে বন্ধ হয় */
class TaskActionActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val op = intent.getStringExtra("op") ?: ""
        val id = intent.getStringExtra("id") ?: ""
        val date = intent.getStringExtra("date") ?: ""
        val flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        val has = id.isNotEmpty() && date.isNotEmpty()
        when {
            (op == "done" || op == "skip") && has -> {
                Planner.setStatus(this, id, date, op)
                // মূল কাজে উপস্থিতি দিলে ভেতরের ছোট কাজগুলো আপনা থেকে খুলে সামনে আসে (আগের হাতে-বন্ধ করা অবস্থা মুছে)
                if (op == "done") Prefs.setExp(this, "$id@$date", 1)
                PrayerWidgetProvider.refreshAll(this)
            }
            op == "pray_m" && has -> {
                Planner.setPray(this, id, date, "m")
                PrayerWidgetProvider.refreshAll(this)
            }
            op == "pray_set" && has -> {
                val v = intent.getStringExtra("v") ?: ""
                if (v in listOf("m", "g", "s", "q", "x")) Planner.setPray(this, id, date, v)
                Prefs.setPrayOpen(this, "")
                PrayerWidgetProvider.refreshAll(this)
            }
            op == "pray_open" && has -> {
                Prefs.setPrayOpen(this, "$id@$date")
                PrayerWidgetProvider.refreshAll(this)
            }
            op == "pray_close" -> {
                Prefs.setPrayOpen(this, "")
                PrayerWidgetProvider.refreshAll(this)
            }
            op == "lesson" && id.isNotEmpty() -> startActivity(
                Intent(this, MainActivity::class.java)
                    .putExtra("mode", "day").putExtra("lesson", id).addFlags(flags)
            )
            op == "note_doc" && id.isNotEmpty() -> startActivity(
                Intent(this, MainActivity::class.java)
                    .putExtra("mode", "day").putExtra("notedoc", id).addFlags(flags)
            )
            op == "toggle" && id.isNotEmpty() && date.isNotEmpty() -> {
                Prefs.setExp(this, "$id@$date", if (intent.getStringExtra("v") == "1") 1 else 0)
                PrayerWidgetProvider.refreshAll(this)
            }
            op == "note_open" && has -> {
                Prefs.setNoteOpen(this, "$id|$date")
                PrayerWidgetProvider.refreshAll(this)
            }
            op == "note_close" -> {
                Prefs.setNoteOpen(this, "")
                PrayerWidgetProvider.refreshAll(this)
            }
            op == "note_min" && has -> {
                val m = intent.getStringExtra("v")?.toIntOrNull() ?: 0
                if (m > 0) Planner.noteAddMinutes(this, id, date, m)
                Prefs.setNoteOpen(this, "")
                PrayerWidgetProvider.refreshAll(this)
            }
            op == "note_done" && has -> {
                Planner.noteDone(this, id, date)
                PrayerWidgetProvider.refreshAll(this)
            }
            op == "quick" -> startActivity(
                Intent(this, MainActivity::class.java)
                    .putExtra("mode", "day").putExtra("quick", intent.getStringExtra("v") ?: "note").addFlags(flags)
            )
            op == "edit" && id.isNotEmpty() -> startActivity(
                Intent(this, MainActivity::class.java)
                    .putExtra("mode", "day").putExtra("edit", id).putExtra("date", date).addFlags(flags)
            )
        }
        finish()
    }
}

package com.example.prayertimes

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** অ্যালার্ম ফায়ার ও নোটিফিকেশনের বোতাম (শেষ / বাদ / স্নুজ / নামাজের অবস্থা) সামলায় */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) {
        when (i.action) {
            Reminders.ACTION_FIRE -> Reminders.fireDue(ctx)
            Reminders.ACTION_SNOOZE_FIRE -> Reminders.show(ctx, Reminders.evFrom(i))
            Reminders.ACTION_DO -> {
                ReminderOverlay.dismiss()
                val op = i.getStringExtra("op") ?: ""
                val id = i.getStringExtra("id") ?: ""
                val date = i.getStringExtra("date") ?: ""
                when (op) {
                    "done", "skip" -> if (id != "test") Planner.setStatus(ctx, id, date, op)
                    "pray" -> if (id != "test") Planner.setPray(ctx, id, date, i.getStringExtra("v") ?: "m")
                    "ack" -> if (id != "test") Prefs.addAck(ctx, "$id@$date")
                    "stop_pray" -> if (id != "test") Prefs.addAck(ctx, "stop:$id@$date")
                    "snooze" -> Reminders.snooze(ctx, Reminders.evFrom(i))
                }
                AudioService.stop(ctx)
                ctx.getSystemService(NotificationManager::class.java).cancel(i.getIntExtra("nid", 0))
                if (op in listOf("ack", "stop_pray", "pray")) Reminders.reschedule(ctx)
                Reminders.cleanup(ctx)
                PrayerWidgetProvider.refreshAll(ctx)
            }
        }
    }
}

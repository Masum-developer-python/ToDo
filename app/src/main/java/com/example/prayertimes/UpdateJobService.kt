package com.example.prayertimes

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.util.Log
import java.util.Calendar

class UpdateJobService : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        val ctx = applicationContext
        Thread {
            val p = ctx.getSharedPreferences("daily_update", Context.MODE_PRIVATE)
            if (Prefs.updMode(ctx) != "off") {
                if (params.jobId != 4244) p.edit().putLong("attempt", System.currentTimeMillis()).commit()
                try { Updater.background(ctx) } catch (e: Exception) { Log.w("DailyUpdate", "Check failed", e) }
            }
            android.os.Handler(mainLooper).post {
                jobFinished(params, false)
                if (params.jobId != 4244) schedule(ctx, true)
            }
        }.start()
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean = false

    companion object {
        fun schedule(ctx: Context, replace: Boolean = false) {
            try {
                val js = ctx.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler
                val id = 4243
                js.cancel(4242)
                if (Prefs.updMode(ctx) == "off") { js.cancel(id); js.cancel(4244); return }
                // "কতক্ষণ পর পর" (ঐচ্ছিক): পর্যায়ক্রমিক কাজ; অ্যান্ড্রয়েডে সর্বনিম্ন ১৫ মিনিট
                val every = Prefs.updEvery(ctx)
                if (every > 0) {
                    if (replace || js.getPendingJob(4244) == null) {
                        js.schedule(JobInfo.Builder(4244, ComponentName(ctx, UpdateJobService::class.java))
                            .setPeriodic(every * 60_000L)
                            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                            .setPersisted(true)
                            .build())
                    }
                } else js.cancel(4244)
                if (!replace && js.getPendingJob(id) != null) return
                val now = Calendar.getInstance()
                val morning = (now.clone() as Calendar).apply {
                    val hm = Prefs.updTime(ctx).split(":")
                    set(Calendar.HOUR_OF_DAY, hm[0].toInt())
                    set(Calendar.MINUTE, hm[1].toInt())
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val last = Calendar.getInstance().apply {
                    timeInMillis = ctx.getSharedPreferences("daily_update", Context.MODE_PRIVATE).getLong("attempt", 0L)
                }
                if (last.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
                    last.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR)) morning.add(Calendar.DAY_OF_YEAR, 1)
                val job = JobInfo.Builder(id, ComponentName(ctx, UpdateJobService::class.java))
                    .setMinimumLatency((morning.timeInMillis - now.timeInMillis).coerceAtLeast(0L))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPersisted(true)
                    .build()
                js.schedule(job)
            } catch (e: Exception) { Log.w("DailyUpdate", "Could not schedule check", e) }
        }
    }
}

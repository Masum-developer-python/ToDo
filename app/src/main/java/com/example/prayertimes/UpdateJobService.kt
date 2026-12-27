package com.example.prayertimes

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context

/** দিনে দুবার (ইন্টারনেট থাকলে) নতুন সংস্করণ খোঁজে */
class UpdateJobService : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        val ctx = applicationContext
        Thread {
            try { Updater.background(ctx) } catch (e: Exception) { }
            jobFinished(params, false)
        }.start()
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean = true

    companion object {
        fun schedule(ctx: Context) {
            val js = ctx.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler
            if (Prefs.updMode(ctx) == "off") { js.cancel(4242); return }
            val info = JobInfo.Builder(4242, ComponentName(ctx, UpdateJobService::class.java))
                .setPeriodic(12 * 3600_000L)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPersisted(true)
                .build()
            js.schedule(info)
        }
    }
}

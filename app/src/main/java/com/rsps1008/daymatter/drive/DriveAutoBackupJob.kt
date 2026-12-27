package com.rsps1008.daysmatter.drive

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

data class DriveBackupStatus(val lastSuccess: Long = 0L, val failed: Boolean = false)

class DriveAutoBackupJob : JobService() {
    private var running: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        if (!isEnabled(this) || destination(this) == null) return false
        running = CoroutineScope(Dispatchers.Main).launch {
            try {
                val auth = GoogleDriveBackupService.authorize(applicationContext)
                val token = auth.accessToken
                if (auth.hasResolution() || token == null) {
                    recordFailure(applicationContext)
                } else {
                    GoogleDriveBackupService.backupAutomatically(applicationContext, token)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w("DayMatter", "Automatic Drive backup failed", error)
                recordFailure(applicationContext)
            }
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        running?.cancel()
        running = null
        return isEnabled(this)
    }

    override fun onDestroy() {
        running?.cancel()
        super.onDestroy()
    }

    companion object {
        private const val JOB_ID = 2901
        private val mutableStatus = MutableStateFlow(DriveBackupStatus())
        val status = mutableStatus.asStateFlow()

        private fun prefs(context: Context) = context.getSharedPreferences("drive_backup", Context.MODE_PRIVATE)

        fun initialize(context: Context) {
            val prefs = prefs(context)
            mutableStatus.value = DriveBackupStatus(prefs.getLong("last_success", 0L), prefs.getBoolean("failed", false))
        }

        fun isEnabled(context: Context) = prefs(context).getBoolean("enabled", false)

        internal fun destination(context: Context) = prefs(context).getString("file_id", null)

        fun setEnabled(context: Context, enabled: Boolean): Boolean {
            val scheduler = context.getSystemService(JobScheduler::class.java)
            if (enabled) {
                val job = JobInfo.Builder(JOB_ID, ComponentName(context, DriveAutoBackupJob::class.java))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setRequiresBatteryNotLow(true)
                    .setPersisted(true)
                    .setPeriodic(TimeUnit.DAYS.toMillis(1))
                    .build()
                if (scheduler.schedule(job) != JobScheduler.RESULT_SUCCESS) return false
                prefs(context).edit().putBoolean("enabled", true).apply()
            } else {
                prefs(context).edit().putBoolean("enabled", false).apply()
                scheduler.cancel(JOB_ID)
            }
            return true
        }

        internal fun recordSuccess(context: Context, fileId: String) {
            val now = System.currentTimeMillis()
            prefs(context).edit().putString("file_id", fileId).putLong("last_success", now)
                .putBoolean("failed", false).apply()
            mutableStatus.value = DriveBackupStatus(lastSuccess = now)
        }

        private fun recordFailure(context: Context) {
            prefs(context).edit().putBoolean("failed", true).apply()
            mutableStatus.value = mutableStatus.value.copy(failed = true)
        }
    }
}

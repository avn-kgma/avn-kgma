package com.kgma.avn.service

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import com.kgma.avn.api.AvnApiClient
import com.kgma.avn.api.VmApiClient
import com.kgma.avn.data.AuthPreferences
import com.kgma.avn.util.MarkTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class MarkCheckJobService : JobService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartJob(params: JobParameters?): Boolean {
        scope.launch {
            runCatching {
                val prefs = AuthPreferences(applicationContext)
                if (!prefs.isMarkAlertsEnabled()) return@runCatching
                val (studentId, password, _) = prefs.getSavedCredentials()
                if (studentId.isBlank() || password.isBlank()) return@runCatching

                val avnApi = AvnApiClient()
                val vmApi = VmApiClient()

                val avnOk = avnApi.login(studentId, password).isSuccess
                val vmOk = vmApi.login(studentId, password).isSuccess
                if (!avnOk || !vmOk) return@runCatching

                val dashboard = prefs.getCachedDashboardFor(studentId)
                    ?: avnApi.fetchAllDashboardData().getOrNull()
                val groups = dashboard?.groups.orEmpty()
                val groupId = groups.maxByOrNull { it.rate }?.idGroup
                    ?: groups.firstOrNull()?.idGroup
                    ?: return@runCatching
                val years = vmApi.getYears()
                val yr = years.firstOrNull { it.isDefault } ?: years.firstOrNull() ?: return@runCatching
                val halfYears = vmApi.getHalfYears()
                val ws = halfYears.firstOrNull { it.isDefault } ?: halfYears.firstOrNull() ?: return@runCatching
                val sems = vmApi.getSemesters(yr.id, ws.id, groupId)
                val sem = sems.firstOrNull { it.isDefault } ?: sems.lastOrNull() ?: return@runCatching
                val discs = vmApi.getDisciplines(yr.id, ws.id, groupId, sem.id)

                val newNotifs = MarkTracker.checkForMarkUpdates(
                    vmApi = vmApi,
                    prefs = prefs,
                    studentId = studentId,
                    yrId = yr.id,
                    wsId = ws.id,
                    groupId = groupId,
                    semId = sem.id,
                    disciplines = discs
                )
                if (newNotifs.isNotEmpty()) {
                    val lang = prefs.getLanguage()
                    MarkTracker.postSystemNotification(applicationContext, newNotifs, lang)
                }
            }
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        scope.cancel()
        return true
    }

    companion object {
        private const val JOB_ID = 1001

        fun schedule(context: Context) {
            val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler
            if (scheduler.allPendingJobs.any { it.id == JOB_ID }) return
            val info = JobInfo.Builder(JOB_ID, ComponentName(context, MarkCheckJobService::class.java))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(30L * 60L * 1000L)
                .setPersisted(false)
                .build()
            scheduler.schedule(info)
        }

        fun cancel(context: Context) {
            val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler
            scheduler.cancel(JOB_ID)
        }
    }
}

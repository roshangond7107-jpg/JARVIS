package com.jarvis.assistant

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

/** Re-checks official NCERT source files periodically and re-indexes changed/aged chapters. */
class NcertSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val coordinator = OfflineLearningCoordinator(applicationContext)
        return try {
            var finalStatus = "NCERT SYNC"
            NcertAutoSync.syncAllNcert(applicationContext, coordinator) { finalStatus = it }
            if (finalStatus.startsWith("NCERT PARTIAL") ||
                finalStatus.startsWith("NCERT · WAITING")) Result.retry()
            else Result.success()
        } catch (_: Exception) {
            Result.retry()
        } finally {
            coordinator.close()
        }
    }
}

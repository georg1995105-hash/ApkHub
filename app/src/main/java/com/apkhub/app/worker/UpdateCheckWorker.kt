package com.apkhub.app.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.apkhub.app.ApkHubApplication

class UpdateCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? ApkHubApplication ?: return Result.failure()
        val container = app.container

        if (!container.deviceInfoProvider.isOnline()) {
            return Result.retry()
        }

        val settings = container.settingsDataStore.getSettingsSnapshot()
        val summary = container.appRepository.checkAllUpdates()
        if (settings.notifyNewVersion && summary.updatesFound.isNotEmpty()) {
            container.notificationHelper.showUpdatesAvailableNotification(summary.updatesFound)
        }

        if (settings.notifyBuildComplete || settings.notifyBuildError) {
            container.appRepository.notifyBuildTransitions(
                notifyComplete = settings.notifyBuildComplete,
                notifyError = settings.notifyBuildError,
                notifier = container.notificationHelper
            )
        }

        return if (summary.rateLimited) {
            Result.retry()
        } else {
            Result.success()
        }
    }
}

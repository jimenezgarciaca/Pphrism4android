package ua.com.radiokot.photoprism.features.ext.memories.logic

import androidx.lifecycle.LiveData
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager

/**
 * Searches for the memories right away, even if it has already been done today.
 */
class UpdateMemoriesNowUseCase(
    private val workManager: WorkManager,
) {
    operator fun invoke(): LiveData<WorkInfo?> {
        val workRequest = OneTimeWorkRequestBuilder<UpdateMemoriesWorker>()
            .setInputData(UpdateMemoriesWorker.getForcedInputData())
            .addTag(UpdateMemoriesWorker.TAG)
            .build()

        workManager.enqueueUniqueWork(
            WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            workRequest,
        )

        return workManager.getWorkInfoByIdLiveData(workRequest.id)
    }

    private companion object {
        private const val WORK_NAME = "UpdateMemoriesNow"
    }
}

package app.circleciel.download

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import androidx.work.await
import app.circleciel.data.CircleCielDatabase
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

object DownloadScheduler {
    private fun workName(chapterId: String) = "circle-ciel-download-$chapterId"

    fun enqueue(context: Context, chapterId: String) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<ChapterDownloadWorker>()
            .setInputData(workDataOf(ChapterDownloadWorker.KEY_CHAPTER_ID to chapterId))
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 20, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            workName(chapterId),
            ExistingWorkPolicy.KEEP,
            request
        )
    }

    /**
     * Wait until WorkManager has stopped the worker before changing its durable
     * state or deleting files. Awaiting cancelUniqueWork() alone only confirms
     * the cancellation request was recorded; it does not wait for worker exit.
     */
    private suspend fun cancelAndAwait(context: Context, chapterId: String) {
        val manager = WorkManager.getInstance(context)
        val name = workName(chapterId)
        manager.cancelUniqueWork(name).await()
        manager.getWorkInfosForUniqueWorkFlow(name).first { infos ->
            infos.isEmpty() || infos.all { it.state.isFinished }
        }
    }

    suspend fun pause(context: Context, chapterId: String) {
        cancelAndAwait(context, chapterId)
        CircleCielDatabase.getInstance(context).downloadDao()
            .updateStatus(chapterId, ChapterDownloadWorker.STATUS_PAUSED)
    }

    suspend fun resume(context: Context, chapterId: String) {
        CircleCielDatabase.getInstance(context).downloadDao()
            .updateStatus(chapterId, ChapterDownloadWorker.STATUS_QUEUED)
        enqueue(context, chapterId)
    }

    suspend fun retry(context: Context, chapterId: String) = resume(context, chapterId)

    suspend fun remove(context: Context, chapterId: String) {
        cancelAndAwait(context, chapterId)
        val dao = CircleCielDatabase.getInstance(context).downloadDao()
        dao.getPages(chapterId).forEach { page ->
            page.localPath?.let { path -> DownloadStorage.deleteManagedFile(context.filesDir, path) }
        }
        DownloadStorage.deleteChapterDirectory(context.filesDir, chapterId)
        dao.deletePages(chapterId)
        dao.deleteDownload(chapterId)
    }
}

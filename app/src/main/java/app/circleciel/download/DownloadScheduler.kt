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

    suspend fun pause(context: Context, chapterId: String) {
        CircleCielDatabase.getInstance(context).downloadDao().updateStatus(chapterId, ChapterDownloadWorker.STATUS_PAUSED)
        WorkManager.getInstance(context).cancelUniqueWork(workName(chapterId)).await()
    }

    suspend fun resume(context: Context, chapterId: String) {
        CircleCielDatabase.getInstance(context).downloadDao().updateStatus(chapterId, ChapterDownloadWorker.STATUS_QUEUED)
        enqueue(context, chapterId)
    }

    suspend fun retry(context: Context, chapterId: String) = resume(context, chapterId)

    suspend fun remove(context: Context, chapterId: String) {
        WorkManager.getInstance(context).cancelUniqueWork(workName(chapterId)).await()
        val dao = CircleCielDatabase.getInstance(context).downloadDao()
        dao.getPages(chapterId).forEach { page ->
            page.localPath?.let { path -> DownloadStorage.deleteManagedFile(context.filesDir, path) }
        }
        DownloadStorage.chapterDirectory(context.filesDir, chapterId).deleteRecursively()
        dao.deletePages(chapterId)
        dao.deleteDownload(chapterId)
    }
}

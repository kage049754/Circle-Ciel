package app.circleciel.download

import android.content.Context
import app.circleciel.data.CircleCielDatabase
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import app.circleciel.source.MangaDexSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

class ChapterDownloadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = downloadPermits.withPermit {
        withContext(Dispatchers.IO) { runDownload() }
    }

    private suspend fun runDownload(): Result {
        val chapterId = inputData.getString(KEY_CHAPTER_ID) ?: return Result.failure()
        val dao = CircleCielDatabase.getInstance(applicationContext).downloadDao()
        val download = dao.getDownload(chapterId) ?: return Result.failure()
        if (download.status == STATUS_PAUSED) return Result.success()
        dao.updateStatus(chapterId, STATUS_DOWNLOADING)

        val chapterDirectory = DownloadStorage.chapterDirectory(applicationContext.filesDir, chapterId)
        if (!chapterDirectory.exists() && !chapterDirectory.mkdirs()) {
            dao.updateStatus(chapterId, STATUS_FAILED)
            return Result.failure()
        }

        return try {
            val storedPages = dao.getPages(chapterId)
            if (storedPages.isEmpty()) {
                dao.updateStatus(chapterId, STATUS_FAILED)
                return Result.failure()
            }

            // MangaDex at-home URLs are temporary. Refresh them on every worker
            // start so queued, paused, and retried downloads do not reuse stale URLs.
            val refreshedPages = MangaDexSource().getPages(chapterId)
            val refreshedByIndex = refreshedPages.associateBy { it.index }
            if (refreshedByIndex.keys != storedPages.map { it.pageIndex }.toSet()) {
                dao.updateStatus(chapterId, STATUS_FAILED)
                return Result.failure()
            }
            storedPages.forEach { page ->
                dao.updatePageUrl(page.id, refreshedByIndex.getValue(page.pageIndex).imageUrl)
            }
            val pages = storedPages.map { page ->
                page.copy(imageUrl = refreshedByIndex.getValue(page.pageIndex).imageUrl)
            }
            var completed = pages.count { it.downloaded && it.localPath?.let(::File)?.isFile == true }
            dao.updateProgress(chapterId, completed)
            for (page in pages) {
                if (isStopped) {
                    dao.updateStatusIfCurrent(chapterId, STATUS_DOWNLOADING, STATUS_QUEUED)
                    return Result.retry()
                }
                val existing = page.localPath?.let(::File)
                if (page.downloaded && existing?.isFile == true) continue

                val pageUrl = try { URL(page.imageUrl) } catch (_: Exception) {
                    dao.updateStatus(chapterId, STATUS_FAILED)
                    return Result.failure()
                }
                if (pageUrl.protocol != "https" && pageUrl.protocol != "http") {
                    dao.updateStatus(chapterId, STATUS_FAILED)
                    return Result.failure()
                }
                val connection = (pageUrl.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "CircleCiel/0.1.0 (Android)")
                }
                try {
                    connection.connect()
                    if (connection.responseCode !in 200..299) throw IOException("Image server returned HTTP ${connection.responseCode}")
                    val contentType = connection.contentType.orEmpty()
                    if (!contentType.startsWith("image/")) throw IOException("The source returned a non-image response")
                    val target = File(chapterDirectory, "%04d.img".format(page.pageIndex + 1))
                    val temporary = File(chapterDirectory, target.name + ".part")
                    connection.inputStream.use { input ->
                        temporary.outputStream().buffered().use { output ->
                            val buffer = ByteArray(16 * 1024)
                            var total = 0L
                            while (true) {
                                if (isStopped) {
                                    temporary.delete()
                                    dao.updateStatusIfCurrent(chapterId, STATUS_DOWNLOADING, STATUS_QUEUED)
                                    return Result.retry()
                                }
                                val read = input.read(buffer)
                                if (read < 0) break
                                total += read
                                if (total > MAX_PAGE_BYTES) throw IOException("Page exceeds the 30 MB safety limit")
                                output.write(buffer, 0, read)
                            }
                        }
                    }
                    if (!temporary.renameTo(target)) throw IOException("Unable to finalize downloaded page")
                    dao.markPageDownloaded(page.id, target.absolutePath)
                    completed += 1
                    dao.updateProgress(chapterId, completed)
                } finally {
                    connection.disconnect()
                }
            }
            dao.updateStatus(chapterId, STATUS_COMPLETED)
            Result.success()
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            // WorkManager can stop a worker when connectivity constraints change
            // or the user pauses/removes a download. Restore a retryable UI state;
            // pause/remove apply their final state after cancellation completes.
            withContext(NonCancellable) {
                runCatching {
                    dao.updateStatusIfCurrent(chapterId, STATUS_DOWNLOADING, STATUS_QUEUED)
                }
            }
            throw cancelled
        } catch (failure: IOException) {
            dao.updateStatus(chapterId, STATUS_QUEUED)
            Result.retry()
        } catch (failure: Exception) {
            dao.updateStatus(chapterId, STATUS_FAILED)
            Result.failure()
        }
    }

    companion object {
        const val KEY_CHAPTER_ID = "chapter_id"
        const val STATUS_QUEUED = "QUEUED"
        const val STATUS_DOWNLOADING = "DOWNLOADING"
        const val STATUS_PAUSED = "PAUSED"
        const val STATUS_COMPLETED = "COMPLETED"
        const val STATUS_FAILED = "FAILED"
        private const val MAX_PAGE_BYTES = 30L * 1024L * 1024L
        private val downloadPermits = Semaphore(2)
    }
}

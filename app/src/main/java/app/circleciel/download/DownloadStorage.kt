package app.circleciel.download

import java.io.File
import java.security.MessageDigest

/**
 * Keeps chapter files inside the app-private offline directory and gives each
 * chapter a collision-resistant directory name independent of source IDs.
 */
object DownloadStorage {
    fun chapterDirectory(filesDir: File, chapterId: String): File {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(chapterId.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return File(File(filesDir, "offline"), digest)
    }

    fun isManagedFile(filesDir: File, candidate: File): Boolean {
        return try {
            val root = File(filesDir, "offline").canonicalFile
            val file = candidate.canonicalFile
            file.isFile && file.path.startsWith(root.path + File.separator)
        } catch (_: java.io.IOException) {
            false
        }
    }

    fun deleteManagedFile(filesDir: File, path: String) {
        val candidate = File(path)
        if (isManagedFile(filesDir, candidate)) candidate.delete()
    }

    /**
     * Delete only the exact hashed chapter directory directly under offline/.
     * Canonical-parent validation prevents a replaced directory/symlink from
     * redirecting recursive cleanup outside the app's offline storage root.
     */
    fun deleteChapterDirectory(filesDir: File, chapterId: String): Boolean {
        return try {
            val root = File(filesDir, "offline").canonicalFile
            val directory = chapterDirectory(filesDir, chapterId).canonicalFile
            directory.parentFile == root && directory.isDirectory && directory.deleteRecursively()
        } catch (_: java.io.IOException) {
            false
        }
    }
}

package app.circleciel.download

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DownloadStorageTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun chapterDirectoriesAreStableAndDoNotCollideAfterSanitization() {
        val first = DownloadStorage.chapterDirectory(temporaryFolder.root, "source:a/b")
        val second = DownloadStorage.chapterDirectory(temporaryFolder.root, "source:a_b")

        assertEquals(first, DownloadStorage.chapterDirectory(temporaryFolder.root, "source:a/b"))
        assertNotEquals(first, second)
    }

    @Test
    fun onlyExistingFilesInsideOfflineDirectoryAreManaged() {
        val offline = File(temporaryFolder.root, "offline").apply { mkdirs() }
        val managed = File(offline, "page.img").apply { writeText("image") }
        val outside = File(temporaryFolder.root, "outside.img").apply { writeText("not managed") }

        assertTrue(DownloadStorage.isManagedFile(temporaryFolder.root, managed))
        assertFalse(DownloadStorage.isManagedFile(temporaryFolder.root, outside))
        assertFalse(DownloadStorage.isManagedFile(temporaryFolder.root, File(offline, "missing.img")))
    }

    @Test
    fun cleanupDoesNotDeleteFilesOutsideOfflineDirectory() {
        val outside = File(temporaryFolder.root, "keep.img").apply { writeText("keep") }

        DownloadStorage.deleteManagedFile(temporaryFolder.root, outside.absolutePath)

        assertTrue(outside.isFile)
    }

    @Test
    fun chapterDirectoryCleanupRemovesOnlyItsOwnDirectory() {
        val directory = DownloadStorage.chapterDirectory(temporaryFolder.root, "chapter-1")
        assertTrue(directory.mkdirs())
        File(directory, "page.img").writeText("page")

        assertTrue(DownloadStorage.deleteChapterDirectory(temporaryFolder.root, "chapter-1"))
        assertFalse(directory.exists())
    }

    @Test
    fun chapterDirectoryCleanupCannotFollowSymlinkOutsideOfflineRoot() {
        val outside = File(temporaryFolder.root, "outside").apply { mkdirs() }
        val sentinel = File(outside, "keep.img").apply { writeText("keep") }
        val offline = File(temporaryFolder.root, "offline").apply { mkdirs() }
        val expected = DownloadStorage.chapterDirectory(temporaryFolder.root, "chapter-link")
        Files.createSymbolicLink(expected.toPath(), outside.toPath())

        assertFalse(DownloadStorage.deleteChapterDirectory(temporaryFolder.root, "chapter-link"))
        assertTrue(sentinel.isFile)
        assertTrue(offline.isDirectory)
    }
}

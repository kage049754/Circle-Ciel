package app.circleciel.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalPersistenceModelTest {
    @Test
    fun savedSeriesRetainsSourceAndIdentity() {
        val saved = SavedSeriesEntity(
            seriesId = "series-123",
            title = "Example",
            description = "Description",
            coverUrl = null,
            sourceId = "mangadex",
            addedAt = 100L
        )
        assertEquals("series-123", saved.seriesId)
        assertEquals("mangadex", saved.sourceId)
    }

    @Test
    fun readingProgressClampsNothingAndRetainsPageMetadata() {
        val progress = ReadingProgressEntity(
            chapterId = "chapter-1",
            seriesId = "series-1",
            seriesTitle = "Example",
            chapterNumber = "12",
            chapterTitle = null,
            scanlationGroup = "Group",
            pageIndex = 7,
            pageCount = 20,
            updatedAt = 200L
        )
        assertTrue(progress.pageIndex in 0 until progress.pageCount)
        assertEquals(7, progress.pageIndex)
        assertEquals("series-1", progress.seriesId)
    }
}

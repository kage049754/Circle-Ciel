package app.circleciel.source

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MangaSourceContractTest {
    @Test
    fun mangaSeriesKeepsSourceIdentity() {
        val series = MangaSeries(
            id = "series-id",
            title = "Example",
            description = "Description",
            coverUrl = null,
            sourceId = "mangadex"
        )
        assertEquals("mangadex", series.sourceId)
        assertEquals("series-id", series.id)
    }

    @Test
    fun chapterPageRetainsOrderedIndexAndSource() {
        val page = ChapterPage(index = 3, imageUrl = "https://example.org/page.jpg", sourceId = "mangadex")
        assertEquals(3, page.index)
        assertEquals("mangadex", page.sourceId)
        assertTrue(page.imageUrl.startsWith("https://"))
    }

    @Test
    fun chapterResultPreservesTotalCount() {
        val result = SourceChapterResult(
            items = listOf(
                MangaChapter(
                    id = "chapter-id",
                    chapterNumber = "1",
                    title = "Beginning",
                    language = "en",
                    scanlationGroup = "Example Group",
                    publishAt = "2026-01-01T00:00:00Z",
                    sourceId = "mangadex"
                )
            ),
            total = 25
        )
        assertEquals(1, result.items.size)
        assertEquals(25, result.total)
        assertEquals("Example Group", result.items.single().scanlationGroup)
    }

    @Test
    fun searchResultCanRepresentEmptyCatalog() {
        val result = SourceSearchResult(emptyList(), 0)
        assertTrue(result.items.isEmpty())
        assertEquals(0, result.total)
    }
}

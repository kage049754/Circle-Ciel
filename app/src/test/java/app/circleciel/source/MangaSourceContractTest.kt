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
    fun searchResultCanRepresentEmptyCatalog() {
        val result = SourceSearchResult(emptyList(), 0)
        assertTrue(result.items.isEmpty())
        assertEquals(0, result.total)
    }
}

package app.circleciel.source

data class MangaSeries(
    val id: String,
    val title: String,
    val description: String,
    val coverUrl: String?,
    val sourceId: String
)

data class MangaChapter(
    val id: String,
    val chapterNumber: String?,
    val title: String?,
    val language: String,
    val scanlationGroup: String?,
    val publishAt: String,
    val sourceId: String
)

data class ChapterPage(
    val index: Int,
    val imageUrl: String,
    val sourceId: String
)

data class SourceSearchResult(
    val items: List<MangaSeries>,
    val total: Int
)

data class SourceChapterResult(
    val items: List<MangaChapter>,
    val total: Int
)

interface MangaSource {
    val id: String
    val displayName: String
    suspend fun search(query: String, offset: Int = 0, limit: Int = 20): SourceSearchResult
    suspend fun getSeries(seriesId: String): MangaSeries
    suspend fun getChapters(
        seriesId: String,
        language: String = "en",
        offset: Int = 0,
        limit: Int = 100
    ): SourceChapterResult
    suspend fun getPages(chapterId: String, dataSaver: Boolean = false): List<ChapterPage>
}

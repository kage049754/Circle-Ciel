package app.circleciel

import android.os.Bundle
import android.content.Context
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.circleciel.source.MangaDexSource
import app.circleciel.source.MangaSeries
import app.circleciel.source.MangaChapter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import app.circleciel.data.CircleCielDatabase
import app.circleciel.data.SavedSeriesEntity
import app.circleciel.data.ReadingProgressEntity
import app.circleciel.data.ChapterDownloadEntity
import app.circleciel.data.DownloadPageEntity
import app.circleciel.data.ExtensionStoreEntity
import app.circleciel.download.DownloadScheduler
import app.circleciel.download.ChapterDownloadWorker
import app.circleciel.download.DownloadStorage
import app.circleciel.extensions.catalog.ExtensionStoreManager
import app.circleciel.extensions.catalog.ExtensionApkVerifier
import app.circleciel.extensions.catalog.ExtensionApkVerificationException
import app.circleciel.extensions.catalog.ExtensionCatalogEntry
import app.circleciel.extensions.catalog.ExtensionStorePreview
import app.circleciel.extensions.catalog.StoreSigningKeyChangedException
import java.io.File
import java.util.Locale
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged

private val Night = Color(0xFF101116)
private val Panel = Color(0xFF1A1C24)
private val Accent = Color(0xFFC7A7FF)
private val Muted = Color(0xFF9698A5)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { CircleCielApp() }
    }
}

private data class Destination(val label: String, val icon: ImageVector)

@Composable
private fun CircleCielApp() {
    val context = LocalContext.current
    val database = remember(context) { CircleCielDatabase.getInstance(context) }
    val destinations = listOf(
        Destination("Home", Icons.Rounded.Home),
        Destination("Browse", Icons.Rounded.Explore),
        Destination("Library", Icons.Rounded.Bookmarks),
        Destination("Downloads", Icons.Rounded.CloudDownload),
        Destination("More", Icons.Rounded.Settings)
    )
    var selected by remember { mutableIntStateOf(0) }

    MaterialTheme {
        Scaffold(
            containerColor = Night,
            bottomBar = {
                NavigationBar(containerColor = Panel, contentColor = Accent) {
                    destinations.forEachIndexed { index, destination ->
                        NavigationBarItem(
                            selected = selected == index,
                            onClick = { selected = index },
                            icon = { Icon(destination.icon, contentDescription = destination.label) },
                            label = { Text(destination.label) }
                        )
                    }
                }
            }
        ) { padding ->
            when (selected) {
                0 -> HomeScreen(padding, database)
                1 -> BrowseScreen(database)
                2 -> LibraryScreen(database)
                3 -> DownloadsScreen(database)
                else -> ExtensionStoresScreen(database)
            }
        }
    }
}

@Composable
private fun HomeScreen(padding: PaddingValues, database: CircleCielDatabase) {
    val latestProgress by database.readingProgressDao().observeLatestProgress().collectAsState(initial = null)
    var resumeProgress by remember { mutableStateOf<ReadingProgressEntity?>(null) }
    if (resumeProgress != null) {
        val saved = resumeProgress!!
        ChapterReaderScreen(
            MangaDexSource(), saved.seriesId, saved.seriesTitle,
            MangaChapter(saved.chapterId, saved.chapterNumber, saved.chapterTitle, "en", saved.scanlationGroup, "", "mangadex"),
            database,
            onBack = { resumeProgress = null }
        )
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 28.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("CIRCLE CIEL", color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                    Spacer(Modifier.height(7.dp))
                    Text("Your reading space.", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                }
                Surface(shape = CircleShape, color = Panel, modifier = Modifier.size(46.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("CC", color = Accent, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Panel),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("START EXPLORING", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Text("Find your next story.", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Connect a reading source to browse series and discover chapters.",
                        color = Muted,
                        fontSize = 14.sp,
                        lineHeight = 21.sp
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = Accent, modifier = Modifier.size(18.dp))
                        Text("Browse sources", color = Accent, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        item {
            Text("YOUR SPACE", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            Card(
                colors = CardDefaults.cardColors(containerColor = Panel),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().clickable(enabled = latestProgress != null) {
                    resumeProgress = latestProgress
                }
            ) {
                Column(Modifier.fillMaxWidth().padding(18.dp)) {
                    Text("Continue reading", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                    Spacer(Modifier.height(6.dp))
                    if (latestProgress == null) {
                        Text("Your reading progress will show here.", color = Muted, fontSize = 13.sp)
                    } else {
                        Text(latestProgress!!.seriesTitle, color = Accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            listOfNotNull(latestProgress!!.chapterNumber?.let { "Chapter $it" }, latestProgress!!.chapterTitle).joinToString(" · "),
                            color = Muted,
                            fontSize = 12.sp
                        )
                        Text("Page ${latestProgress!!.pageIndex + 1} of ${latestProgress!!.pageCount} · Tap to resume", color = Muted, fontSize = 11.sp)
                    }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
                Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Bookmarks, contentDescription = null, tint = Accent)
                    Column(Modifier.padding(start = 13.dp)) {
                        Text("Library", color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text("Saved series and collections", color = Muted, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}


@Composable
private fun BrowseScreen(database: CircleCielDatabase) {
    val source = remember { MangaDexSource() }
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<MangaSeries>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var searched by remember { mutableStateOf(false) }
    var selectedSeries by remember { mutableStateOf<MangaSeries?>(null) }

    if (selectedSeries != null) {
        SeriesDetailsScreen(source, selectedSeries!!, database, onBack = { selectedSeries = null })
        return
    }
    LazyColumn(modifier = Modifier.fillMaxSize().background(Night), contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 24.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Text("DISCOVER", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            Text("Find a series.", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
            Text("Search the MangaDex catalog.", color = Muted, fontSize = 14.sp)
        }
        item {
            OutlinedTextField(value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Manga title") }, placeholder = { Text("Search titles") }, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = Accent, unfocusedBorderColor = Muted, focusedLabelColor = Accent, unfocusedLabelColor = Muted, cursorColor = Accent))
            Spacer(Modifier.height(8.dp))
            Button(onClick = { scope.launch { loading = true; error = null; searched = true; try { results = source.search(query).items } catch (failure: Exception) { error = failure.message ?: "Unable to reach MangaDex."; results = emptyList() } finally { loading = false } } }, enabled = query.isNotBlank() && !loading, modifier = Modifier.fillMaxWidth()) { Text(if (loading) "Searching…" else "Search MangaDex") }
        }
        item {
            Text("SOURCE: MANGADEX", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
            Text("MangaDex attribution applies. Chapter listings show scanlation-group credit. MangaDex-powered apps cannot use ads or paid services.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
        }
        if (loading) item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Accent) } }
        error?.let { message -> item { Text(message, color = Color(0xFFFF8A80), fontSize = 13.sp) } }
        if (searched && !loading && error == null && results.isEmpty()) item { Text("No matching series found.", color = Muted, fontSize = 14.sp) }
        items(results, key = { it.id }) { series ->
            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().clickable { selectedSeries = series }) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(series.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    if (series.description.isNotBlank()) Text(series.description.take(240), color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
                    Text("MangaDex · View chapters", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun SeriesDetailsScreen(source: MangaDexSource, initialSeries: MangaSeries, database: CircleCielDatabase, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val savedSeries by database.seriesDao().observeSavedSeries().collectAsState(initial = emptyList())
    var series by remember(initialSeries.id) { mutableStateOf(initialSeries) }
    var chapters by remember(initialSeries.id) { mutableStateOf<List<MangaChapter>>(emptyList()) }
    var loading by remember(initialSeries.id) { mutableStateOf(true) }
    var error by remember(initialSeries.id) { mutableStateOf<String?>(null) }
    var selectedChapter by remember(initialSeries.id) { mutableStateOf<MangaChapter?>(null) }
    var queueingChapterId by remember(initialSeries.id) { mutableStateOf<String?>(null) }
    if (selectedChapter != null) {
        ChapterReaderScreen(source, series.id, series.title, selectedChapter!!, database, onBack = { selectedChapter = null })
        return
    }
    LaunchedEffect(initialSeries.id) {
        try { series = source.getSeries(initialSeries.id); chapters = source.getChapters(initialSeries.id).items }
        catch (failure: Exception) { error = failure.message ?: "Unable to load series details." }
        finally { loading = false }
    }
    LazyColumn(modifier = Modifier.fillMaxSize().background(Night), contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 20.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            TextButton(onClick = onBack) { Text("‹  BACK TO SEARCH", color = Accent, fontWeight = FontWeight.Bold) }
            Text(series.title, color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            if (series.description.isNotBlank()) Text(series.description, color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
            Text("MANGADEX · SOURCE CREDITS RETAINED", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            val isSaved = savedSeries.any { it.seriesId == series.id }
            Button(
                onClick = {
                    scope.launch {
                        if (isSaved) {
                            database.seriesDao().removeSeries(series.id)
                        } else {
                            database.seriesDao().saveSeries(
                                SavedSeriesEntity(
                                    seriesId = series.id,
                                    title = series.title,
                                    description = series.description,
                                    coverUrl = series.coverUrl,
                                    sourceId = series.sourceId,
                                    addedAt = System.currentTimeMillis()
                                )
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (isSaved) "REMOVE FROM LIBRARY" else "ADD TO LIBRARY") }

        }
        if (loading) item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Accent) } }
        error?.let { message -> item { Text(message, color = Color(0xFFFF8A80), fontSize = 13.sp) } }
        item { Text("CHAPTERS", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold); Text("English translations · newest first", color = Muted, fontSize = 12.sp) }
        if (!loading && error == null && chapters.isEmpty()) item { Text("No English chapters are currently listed for this series.", color = Muted, fontSize = 13.sp) }
        items(chapters, key = { it.id }) { chapter ->
            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().clickable { selectedChapter = chapter }) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val number = chapter.chapterNumber?.let { "Chapter $it" } ?: "Chapter"
                    Text(listOfNotNull(number, chapter.title).joinToString(" · "), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text("Scanlation: ${chapter.scanlationGroup ?: "Group not credited in API response"}", color = Muted, fontSize = 11.sp)
                    TextButton(
                        enabled = queueingChapterId != chapter.id,
                        onClick = {
                            scope.launch {
                                if (queueingChapterId == chapter.id) return@launch
                                queueingChapterId = chapter.id
                                try {
                                    val dao = database.downloadDao()
                                    val existing = dao.getDownload(chapter.id)
                                    if (existing != null && existing.status in setOf(
                                            ChapterDownloadWorker.STATUS_QUEUED,
                                            ChapterDownloadWorker.STATUS_DOWNLOADING,
                                            ChapterDownloadWorker.STATUS_PAUSED
                                        )
                                    ) {
                                        throw IllegalStateException("This chapter is already in your downloads.")
                                    }
                                    val pages = source.getPages(chapter.id)
                                    if (pages.isEmpty()) throw IllegalStateException("No pages are available to download.")
                                    // Fetch fresh page metadata before replacing an older failed/completed
                                    // download, so a source error never destroys a usable offline copy.
                                    if (existing != null) DownloadScheduler.remove(context, chapter.id)
                                    val now = System.currentTimeMillis()
                                    dao.saveDownload(
                                        ChapterDownloadEntity(
                                            chapterId = chapter.id,
                                            seriesId = series.id,
                                            seriesTitle = series.title,
                                            chapterTitle = listOfNotNull(chapter.chapterNumber?.let { "Chapter $it" }, chapter.title).joinToString(" · ").ifBlank { "Chapter" },
                                            scanlationGroup = chapter.scanlationGroup,
                                            status = ChapterDownloadWorker.STATUS_QUEUED,
                                            downloadedPages = 0,
                                            totalPages = pages.size,
                                            createdAt = now,
                                            updatedAt = now
                                        )
                                    )
                                    dao.deletePages(chapter.id)
                                    dao.savePages(pages.map { DownloadPageEntity(chapterId = chapter.id, pageIndex = it.index, imageUrl = it.imageUrl) })
                                    DownloadScheduler.enqueue(context, chapter.id)
                                } catch (failure: Exception) {
                                    error = failure.message ?: "Unable to queue this chapter."
                                } finally {
                                    queueingChapterId = null
                                }
                            }
                        }
                    ) { Text(if (queueingChapterId == chapter.id) "QUEUEING…" else "DOWNLOAD CHAPTER", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}
@OptIn(FlowPreview::class)
@Composable
private fun ChapterReaderScreen(source: MangaDexSource, seriesId: String, seriesTitle: String, chapter: MangaChapter, database: CircleCielDatabase, onBack: () -> Unit) {
    var pages by remember(chapter.id) { mutableStateOf<List<app.circleciel.source.ChapterPage>>(emptyList()) }
    var localPagePaths by remember(chapter.id) { mutableStateOf<Map<Int, String>>(emptyMap()) }
    var loading by remember(chapter.id) { mutableStateOf(true) }
    var error by remember(chapter.id) { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val context = LocalContext.current
    LaunchedEffect(chapter.id) {
        try {
            val previous = database.readingProgressDao().getProgress(chapter.id)
            val savedDownload = database.downloadDao().getDownload(chapter.id)
            if (savedDownload?.status == ChapterDownloadWorker.STATUS_COMPLETED) {
                val savedPages = database.downloadDao().getPages(chapter.id)
                val availableLocalPages = savedPages.filter {
                    it.localPath?.let { path -> DownloadStorage.isManagedFile(context.filesDir, File(path)) } == true
                }.associate { it.pageIndex to it.localPath!! }
                val expectedIndices = (0 until savedDownload.totalPages).toSet()
                if (savedPages.size == savedDownload.totalPages && availableLocalPages.keys == expectedIndices) {
                    localPagePaths = availableLocalPages
                    pages = savedPages.sortedBy { it.pageIndex }
                        .map { app.circleciel.source.ChapterPage(it.pageIndex, it.imageUrl, source.id) }
                } else {
                    error = "This offline download is incomplete or has missing files. Reconnect and download the chapter again."
                }
            } else {
                pages = source.getPages(chapter.id)
            }
            if (previous != null && pages.isNotEmpty()) {
                listState.scrollToItem((previous.pageIndex + 1).coerceIn(1, pages.size))
            }
        }
        catch (failure: Exception) { error = failure.message ?: "Unable to load chapter pages." }
        finally { loading = false }
    }
    LaunchedEffect(chapter.id, pages.size) {
        if (pages.isNotEmpty()) {
            snapshotFlow { listState.firstVisibleItemIndex }
                .distinctUntilChanged()
                .debounce(700)
                .collect { firstVisibleItem ->
                    val pageIndex = (firstVisibleItem - 1).coerceIn(0, pages.lastIndex)
                    database.readingProgressDao().saveProgress(
                        ReadingProgressEntity(
                            chapterId = chapter.id,
                            seriesId = seriesId,
                            seriesTitle = seriesTitle,
                            chapterNumber = chapter.chapterNumber,
                            chapterTitle = chapter.title,
                            scanlationGroup = chapter.scanlationGroup,
                            pageIndex = pageIndex,
                            pageCount = pages.size,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
        }
    }
    LazyColumn(state = listState, modifier = Modifier.fillMaxSize().background(Color.Black), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Column(Modifier.fillMaxWidth().background(Panel).padding(horizontal = 16.dp, vertical = 10.dp)) {
                TextButton(onClick = onBack) { Text("‹  BACK TO CHAPTERS", color = Accent, fontWeight = FontWeight.Bold) }
                Text(seriesTitle, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(listOfNotNull(chapter.chapterNumber?.let { "Chapter $it" }, chapter.title).joinToString(" · ").ifBlank { "Chapter" }, color = Muted, fontSize = 12.sp)
                Text("Scanlation: ${chapter.scanlationGroup ?: "Group not credited in API response"} · MangaDex", color = Accent, fontSize = 10.sp)
            }
        }
        if (loading) item { Box(Modifier.fillMaxWidth().padding(36.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Accent) } }
        error?.let { message -> item { Text(message, color = Color(0xFFFF8A80), modifier = Modifier.padding(20.dp), fontSize = 13.sp) } }
        items(pages, key = { it.index }) { page ->
            AsyncImage(model = localPagePaths[page.index]?.let(::File) ?: page.imageUrl, contentDescription = "Page ${page.index + 1}", contentScale = ContentScale.FillWidth, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun LibraryScreen(database: CircleCielDatabase) {
    val savedSeries by database.seriesDao().observeSavedSeries().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Night),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 24.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("YOUR LIBRARY", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            Text("Saved stories.", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
            Text("${savedSeries.size} saved series", color = Muted, fontSize = 13.sp)
        }
        if (savedSeries.isEmpty()) item {
            Text("Your library is empty. Open Browse and save a series to keep it here.", color = Muted, fontSize = 14.sp)
        }
        items(savedSeries, key = { it.seriesId }) { series ->
            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(series.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    if (series.description.isNotBlank()) Text(series.description.take(180), color = Muted, fontSize = 12.sp)
                    Text(series.sourceId.uppercase(), color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { scope.launch { database.seriesDao().removeSeries(series.seriesId) } }) {
                        Text("REMOVE", color = Muted)
                    }
                }
            }
        }
    }
}


@Composable
private fun ExtensionStoresScreen(database: CircleCielDatabase) {
    val context = LocalContext.current
    val dao = remember(database) { database.extensionStoreDao() }
    val manager = remember(database) { ExtensionStoreManager(dao) }
    val stores by dao.observeStores().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var repositoryUrl by remember { mutableStateOf("") }
    var extensionSearch by remember { mutableStateOf("") }
    var preview by remember { mutableStateOf<ExtensionStorePreview?>(null) }
    var catalogByStore by remember { mutableStateOf<Map<String, app.circleciel.extensions.catalog.ExtensionStoreIndex>>(emptyMap()) }
    var loading by remember { mutableStateOf(false) }
    var busyStoreId by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var inspectionResult by remember { mutableStateOf<String?>(null) }
    var inspectionError by remember { mutableStateOf<String?>(null) }
    var inspectionBusy by remember { mutableStateOf(false) }
    var selectedInspectStore by remember { mutableStateOf<ExtensionStoreEntity?>(null) }
    var selectedInspectEntry by remember { mutableStateOf<ExtensionCatalogEntry?>(null) }
    val apkPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val store = selectedInspectStore
        val entry = selectedInspectEntry
        if (uri != null && store != null && entry != null) {
            scope.launch {
                inspectionBusy = true
                inspectionResult = null
                inspectionError = null
                var temporaryApk: File? = null
                try {
                    val currentStore = dao.getStore(store.storeId)
                    if (
                        currentStore == null ||
                        currentStore.repositoryUrl != store.repositoryUrl ||
                        !currentStore.signingKeySha256.equals(store.signingKeySha256, ignoreCase = true)
                    ) {
                        throw IllegalStateException("This store was removed or its trusted fingerprint changed. Refresh the store and retry.")
                    }
                    val fileForInspection = copySelectedApkToCache(context, uri)
                    temporaryApk = fileForInspection
                    val verified = withContext(Dispatchers.IO) {
                        ExtensionApkVerifier.inspectAndVerify(
                            fileForInspection,
                            context.packageManager,
                            entry,
                            currentStore.signingKeySha256
                        )
                    }
                    inspectionResult = "Preflight passed: ${verified.displayName} · ${verified.versionName} · API ${verified.extensionApiVersion}. No installation or execution occurred."
                } catch (failure: Exception) {
                    inspectionError = failure.message ?: "APK preflight failed."
                } finally {
                    temporaryApk?.delete()
                    selectedInspectStore = null
                    selectedInspectEntry = null
                    inspectionBusy = false
                }
            }
        } else {
            selectedInspectStore = null
            selectedInspectEntry = null
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Night),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 24.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("MORE · EXTENSIONS", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            Text("Extension stores.", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
            Text(
                "Add a store by its HTTPS index URL. Review its identity and signing-key fingerprint before trusting it.",
                color = Muted,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("ADD A STORE", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                    OutlinedTextField(
                        value = repositoryUrl,
                        onValueChange = {
                            repositoryUrl = it
                            preview = null
                            error = null
                            notice = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("HTTPS index URL") },
                        placeholder = { Text("https://example.org/index.pb") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Accent,
                            unfocusedBorderColor = Muted,
                            focusedLabelColor = Accent,
                            unfocusedLabelColor = Muted,
                            cursorColor = Accent
                        )
                    )
                    Button(
                        onClick = {
                            scope.launch {
                                loading = true
                                error = null
                                notice = null
                                preview = null
                                try {
                                    preview = manager.preview(repositoryUrl.trim())
                                } catch (failure: Exception) {
                                    error = failure.message ?: "Unable to preview this extension store."
                                } finally {
                                    loading = false
                                }
                            }
                        },
                        enabled = repositoryUrl.isNotBlank() && !loading,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (loading) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        else Text("PREVIEW STORE")
                    }
                }
            }
        }
        error?.let { message ->
            item { Text(message, color = Color(0xFFFF8A80), fontSize = 12.sp, lineHeight = 17.sp) }
        }
        notice?.let { message ->
            item { Text(message, color = Accent, fontSize = 12.sp, lineHeight = 17.sp) }
        }
        inspectionResult?.let { message ->
            item { Text(message, color = Accent, fontSize = 12.sp, lineHeight = 17.sp) }
        }
        inspectionError?.let { message ->
            item { Text(message, color = Color(0xFFFF8A80), fontSize = 12.sp, lineHeight = 17.sp) }
        }
        preview?.let { candidate ->
            item {
                Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("STORE PREVIEW · NOT YET TRUSTED", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                        Text(candidate.index.name, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                        Text("Badge · ${candidate.index.badgeLabel}", color = Muted, fontSize = 12.sp)
                        Text("Extensions found · ${candidate.index.extensions.size}", color = Muted, fontSize = 12.sp)
                        Text("Sources listed · ${candidate.index.extensions.sumOf { it.sources.size }}", color = Muted, fontSize = 12.sp)
                        Text(
                            "Safe · ${candidate.index.extensions.count { it.contentWarning.name == "SAFE" }}    Mixed · ${candidate.index.extensions.count { it.contentWarning.name == "MIXED" }}    18+ · ${candidate.index.extensions.count { it.contentWarning.name == "NSFW" }}",
                            color = Muted,
                            fontSize = 11.sp
                        )
                        candidate.index.extensions.take(8).forEach { extension ->
                            Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                                Text(extension.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Text("API ${extension.extensionLib} · v${extension.versionName} · ${extension.contentWarning.name} · ${extension.sources.size} sources", color = Muted, fontSize = 10.sp)
                            }
                        }
                        if (candidate.index.extensions.size > 8) {
                            Text("and ${candidate.index.extensions.size - 8} more entries", color = Muted, fontSize = 10.sp)
                        }
                        Text("Index URL", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text(candidate.repositoryUrl, color = Color.White, fontSize = 11.sp)
                        if (candidate.resolvedUrl != candidate.repositoryUrl) {
                            Text("Redirected to: ${candidate.resolvedUrl}", color = Muted, fontSize = 10.sp)
                        }
                        Text("Signing-key SHA-256 fingerprint", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text(candidate.index.signingKeySha256.chunked(4).joinToString(" "), color = Color.White, fontSize = 10.sp, lineHeight = 15.sp)
                        Text(
                            "FIRST-USE TRUST WARNING: this fingerprint is advertised by the same store response you are previewing. HTTPS protects the connection but does not independently prove that this key belongs to the store owner. Compare it with a fingerprint published through an independent official channel before trusting it.",
                            color = Color(0xFFFFCC80),
                            fontSize = 11.sp,
                            lineHeight = 16.sp
                        )
                        Text(
                            "Trusting stores only pins this fingerprint for future checks. Extension packages are not downloaded, installed, or executed.",
                            color = Muted,
                            fontSize = 11.sp,
                            lineHeight = 16.sp
                        )
                        Button(
                            onClick = {
                                scope.launch {
                                    loading = true
                                    error = null
                                    notice = null
                                    try {
                                        val savedStore = manager.trust(candidate)
                                        notice = "Store added. Its signing-key fingerprint is pinned; verify / refresh it to load the current catalog."
                                        catalogByStore = catalogByStore - savedStore.storeId
                                        preview = null
                                        repositoryUrl = ""
                                    } catch (failure: Exception) {
                                        error = failure.message ?: "Unable to trust this store."
                                    } finally {
                                        loading = false
                                    }
                                }
                            },
                            enabled = !loading,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("TRUST THIS KEY & ADD STORE") }
                        TextButton(onClick = { preview = null }, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
                            Text("CANCEL PREVIEW", color = Muted)
                        }
                    }
                }
            }
        }
        item {
            Text("TRUSTED STORES · ${stores.size}", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        }
        if (stores.isEmpty()) {
            item {
                Text("No extension stores have been trusted. Preview a store and review its fingerprint before adding it.", color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
            }
        }
        items(stores, key = { it.storeId }) { store ->
            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(store.name, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text(store.badgeLabel, color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text(store.repositoryUrl, color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
                    Text("Pinned SHA-256", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(store.signingKeySha256.chunked(4).joinToString(" "), color = Color.White, fontSize = 10.sp, lineHeight = 15.sp)
                    Text("Last checked · ${java.text.DateFormat.getDateTimeInstance().format(java.util.Date(store.lastCheckedAt))}", color = Muted, fontSize = 10.sp)
                    catalogByStore[store.storeId]?.let { catalog ->
                        Text("CATALOG · ${catalog.extensions.size} ENTRIES", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        OutlinedTextField(
                            value = extensionSearch,
                            onValueChange = { extensionSearch = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("Search extension, package, source, or language") },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = Accent,
                                unfocusedBorderColor = Muted,
                                focusedLabelColor = Accent,
                                unfocusedLabelColor = Muted,
                                cursorColor = Accent
                            )
                        )
                        val query = extensionSearch.trim()
                        val matches = remember(catalog, query) {
                            if (query.isEmpty()) {
                                catalog.extensions
                            } else {
                                catalog.extensions.filter { extension ->
                                    extension.name.contains(query, ignoreCase = true) ||
                                        extension.packageName.contains(query, ignoreCase = true) ||
                                        extension.sources.any { source ->
                                            source.name.contains(query, ignoreCase = true) ||
                                                source.language.contains(query, ignoreCase = true)
                                        }
                                }
                            }
                        }
                        val visibleExtensions = matches.take(if (query.isEmpty()) 12 else 24)
                        Text("Showing ${visibleExtensions.size} of ${matches.size} matches", color = Muted, fontSize = 10.sp)
                        visibleExtensions.forEach { extension ->
                            Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                                Text(extension.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Text("API ${extension.extensionLib} · v${extension.versionName} · ${extension.contentWarning.name} · ${extension.sources.size} sources", color = Muted, fontSize = 10.sp)
                                TextButton(
                                    enabled = !inspectionBusy && busyStoreId == null && extension.extensionLib == "1.6",
                                    onClick = {
                                        selectedInspectStore = store
                                        selectedInspectEntry = extension
                                        inspectionResult = null
                                        inspectionError = null
                                        apkPicker.launch(arrayOf("application/vnd.android.package-archive"))
                                    }
                                ) { Text(if (inspectionBusy) "INSPECTING…" else "INSPECT LOCAL APK", color = Accent, fontSize = 10.sp) }
                            }
                        }
                        if (matches.isEmpty()) {
                            Text("No extensions match this search.", color = Muted, fontSize = 11.sp)
                        } else if (matches.size > visibleExtensions.size) {
                            Text("${matches.size - visibleExtensions.size} additional matches not shown", color = Muted, fontSize = 10.sp)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            enabled = busyStoreId == null,
                            onClick = {
                                scope.launch {
                                    busyStoreId = store.storeId
                                    error = null
                                    notice = null
                                    try {
                                        val refreshed = manager.refresh(store)
                                        catalogByStore = catalogByStore + (store.storeId to refreshed)
                                        notice = "Store verified. ${refreshed.extensions.size} extensions and ${refreshed.extensions.sumOf { it.sources.size }} sources are listed."
                                    } catch (failure: StoreSigningKeyChangedException) {
                                        error = "Signing key changed. Refresh was blocked. Pinned: ${failure.pinnedFingerprint}. Observed: ${failure.observedFingerprint}. Remove and preview the store again only after independently verifying the new key."
                                    } catch (failure: Exception) {
                                        error = failure.message ?: "Unable to refresh this store."
                                    } finally {
                                        busyStoreId = null
                                    }
                                }
                            }
                        ) { Text(if (busyStoreId == store.storeId) "CHECKING…" else "VERIFY / REFRESH") }
                        TextButton(
                            enabled = busyStoreId == null,
                            onClick = {
                                scope.launch {
                                    busyStoreId = store.storeId
                                    error = null
                                    notice = null
                                    try {
                                        manager.remove(store.storeId)
                                        catalogByStore = catalogByStore - store.storeId
                                        notice = "Store removed. No extension packages were changed."
                                    } catch (failure: Exception) {
                                        error = failure.message ?: "Unable to remove this store."
                                    } finally {
                                        busyStoreId = null
                                    }
                                }
                            }
                        ) { Text("REMOVE", color = Muted) }
                    }
                }
            }
        }
        item {
            Text(
                "APK preflight inspects package metadata and compares signer fingerprints with the trusted store. It does not install, grant permissions to, or execute the selected APK. Extension runtime support remains disabled until a separate security boundary is implemented.",
                color = Muted,
                fontSize = 11.sp,
                lineHeight = 16.sp
            )
        }
    }
}

@Composable
private fun DownloadsScreen(database: CircleCielDatabase) {
    val context = LocalContext.current
    val downloads by database.downloadDao().observeDownloads().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var storageBytes by remember { mutableLongStateOf(0L) }
    val storageSignature = downloads.map { it.chapterId to it.status }
    LaunchedEffect(storageSignature) {
        storageBytes = withContext(Dispatchers.IO) {
            val offlineDirectory = File(context.filesDir, "offline")
            if (offlineDirectory.isDirectory) {
                offlineDirectory.walkTopDown().filter { it.isFile }.sumOf { it.length() }
            } else {
                0L
            }
        }
    }
    var selectedDownload by remember { mutableStateOf<ChapterDownloadEntity?>(null) }
    if (selectedDownload != null) {
        val download = selectedDownload!!
        ChapterReaderScreen(
            MangaDexSource(),
            download.seriesId,
            download.seriesTitle,
            MangaChapter(download.chapterId, null, download.chapterTitle, "en", download.scanlationGroup, "", "mangadex"),
            database,
            onBack = { selectedDownload = null }
        )
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Night),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 24.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("OFFLINE LIBRARY", color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            Text("Downloads.", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
            Text("Chapters are stored privately on this device.", color = Muted, fontSize = 13.sp)
            Text("Storage used · ${formatStorageSize(storageBytes)}", color = Muted, fontSize = 11.sp)
        }
        if (downloads.isEmpty()) item {
            Text("No chapters queued or downloaded yet. Open a series and select DOWNLOAD CHAPTER.", color = Muted, fontSize = 14.sp)
        }
        items(downloads, key = { it.chapterId }) { download ->
            Card(
                colors = CardDefaults.cardColors(containerColor = Panel),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().clickable(enabled = download.status == ChapterDownloadWorker.STATUS_COMPLETED) {
                    selectedDownload = download
                }
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(download.seriesTitle, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(download.chapterTitle, color = Accent, fontSize = 12.sp)
                    Text("Scanlation: ${download.scanlationGroup ?: "Not credited"}", color = Muted, fontSize = 11.sp)
                    Text("${download.status} · ${download.downloadedPages}/${download.totalPages} pages", color = Muted, fontSize = 12.sp)
                    if (download.totalPages > 0) {
                        androidx.compose.material3.LinearProgressIndicator(
                            progress = { download.downloadedPages.toFloat() / download.totalPages.toFloat() },
                            modifier = Modifier.fillMaxWidth(),
                            color = Accent
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        when (download.status) {
                            ChapterDownloadWorker.STATUS_QUEUED, ChapterDownloadWorker.STATUS_DOWNLOADING -> TextButton(onClick = { scope.launch { DownloadScheduler.pause(context, download.chapterId) } }) { Text("PAUSE") }
                            ChapterDownloadWorker.STATUS_PAUSED -> TextButton(onClick = { scope.launch { DownloadScheduler.resume(context, download.chapterId) } }) { Text("RESUME") }
                            ChapterDownloadWorker.STATUS_FAILED -> TextButton(onClick = { scope.launch { DownloadScheduler.retry(context, download.chapterId) } }) { Text("RETRY") }
                            ChapterDownloadWorker.STATUS_COMPLETED -> TextButton(onClick = { selectedDownload = download }) { Text("READ OFFLINE", color = Accent) }
                        }
                        TextButton(onClick = { scope.launch { DownloadScheduler.remove(context, download.chapterId) } }) { Text("REMOVE", color = Muted) }
                    }
                }
            }
        }
    }
}

private fun formatStorageSize(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> String.format(Locale.ROOT, "%.1f GB", bytes.toDouble() / (1024L * 1024L * 1024L))
    bytes >= 1024L * 1024L -> String.format(Locale.ROOT, "%.1f MB", bytes.toDouble() / (1024L * 1024L))
    bytes >= 1024L -> String.format(Locale.ROOT, "%.1f KB", bytes.toDouble() / 1024L)
    else -> "$bytes B"
}

private suspend fun copySelectedApkToCache(context: Context, uri: Uri): File = withContext(Dispatchers.IO) {
    val directory = File(context.cacheDir, "extension-apk-preflight")
    if (!directory.exists() && !directory.mkdirs()) {
        throw java.io.IOException("Unable to create temporary APK inspection storage.")
    }
    val target = File.createTempFile("candidate-", ".apk", directory)
    try {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw java.io.IOException("The selected APK could not be opened.")
        input.use { source ->
            target.outputStream().buffered().use { output ->
                val buffer = ByteArray(16 * 1024)
                var total = 0L
                while (true) {
                    val count = source.read(buffer)
                    if (count < 0) break
                    total += count
                    if (total > ExtensionApkVerifier.MAX_APK_BYTES) {
                        throw ExtensionApkVerificationException(
                            app.circleciel.extensions.catalog.ExtensionApkFailureCode.APK_TOO_LARGE,
                            "The APK exceeds the 100 MB inspection limit."
                        )
                    }
                    output.write(buffer, 0, count)
                }
            }
        }
        if (target.length() == 0L) {
            throw ExtensionApkVerificationException(
                app.circleciel.extensions.catalog.ExtensionApkFailureCode.INVALID_FILE,
                "The selected APK is empty."
            )
        }
        target
    } catch (failure: Exception) {
        target.delete()
        throw failure
    }
}

@Composable
private fun EmptyDestination(title: String, description: String) {
    Box(Modifier.fillMaxSize().background(Night), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
            Text(title, color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(description, color = Muted, fontSize = 14.sp)
        }
    }
}

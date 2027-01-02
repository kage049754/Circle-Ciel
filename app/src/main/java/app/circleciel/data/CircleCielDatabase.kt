package app.circleciel.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "saved_series")
data class SavedSeriesEntity(
    @PrimaryKey val seriesId: String,
    val title: String,
    val description: String,
    val coverUrl: String?,
    val sourceId: String,
    val addedAt: Long
)

@Entity(tableName = "reading_progress")
data class ReadingProgressEntity(
    @PrimaryKey val chapterId: String,
    val seriesId: String,
    val seriesTitle: String,
    val chapterNumber: String?,
    val chapterTitle: String?,
    val scanlationGroup: String?,
    val pageIndex: Int,
    val pageCount: Int,
    val updatedAt: Long
)

@Entity(tableName = "chapter_downloads")
data class ChapterDownloadEntity(
    @PrimaryKey val chapterId: String,
    val seriesId: String,
    val seriesTitle: String,
    val chapterTitle: String,
    val scanlationGroup: String?,
    val status: String,
    val downloadedPages: Int,
    val totalPages: Int,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(tableName = "download_pages", indices = [Index(value = ["chapterId", "pageIndex"], unique = true)])
data class DownloadPageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val chapterId: String,
    val pageIndex: Int,
    val imageUrl: String,
    val localPath: String? = null,
    val downloaded: Boolean = false
)

@Dao
interface SeriesDao {
    @Query("SELECT * FROM saved_series ORDER BY addedAt DESC")
    fun observeSavedSeries(): Flow<List<SavedSeriesEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSeries(series: SavedSeriesEntity)
    @Query("DELETE FROM saved_series WHERE seriesId = :seriesId")
    suspend fun removeSeries(seriesId: String)
}

@Dao
interface ReadingProgressDao {
    @Query("SELECT * FROM reading_progress WHERE chapterId = :chapterId LIMIT 1")
    suspend fun getProgress(chapterId: String): ReadingProgressEntity?
    @Query("SELECT * FROM reading_progress ORDER BY updatedAt DESC LIMIT 1")
    fun observeLatestProgress(): Flow<ReadingProgressEntity?>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveProgress(progress: ReadingProgressEntity)
    @Query("DELETE FROM reading_progress WHERE chapterId = :chapterId")
    suspend fun clearProgress(chapterId: String)
}

@Entity(tableName = "extension_stores", indices = [Index(value = ["repositoryUrl"], unique = true)])
data class ExtensionStoreEntity(
    @PrimaryKey val storeId: String,
    val name: String,
    val badgeLabel: String,
    val repositoryUrl: String,
    val signingKeySha256: String,
    val addedAt: Long,
    val lastCheckedAt: Long
)

@Dao
interface ExtensionStoreDao {
    @Query("SELECT * FROM extension_stores ORDER BY addedAt DESC")
    fun observeStores(): Flow<List<ExtensionStoreEntity>>
    @Query("SELECT * FROM extension_stores WHERE storeId = :storeId LIMIT 1")
    suspend fun getStore(storeId: String): ExtensionStoreEntity?
    @Query("SELECT * FROM extension_stores WHERE repositoryUrl = :repositoryUrl LIMIT 1")
    suspend fun getStoreByUrl(repositoryUrl: String): ExtensionStoreEntity?
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun addStore(store: ExtensionStoreEntity)
    @Query("UPDATE extension_stores SET name = :name, badgeLabel = :badgeLabel, lastCheckedAt = :checkedAt WHERE storeId = :storeId")
    suspend fun updateStoreMetadata(storeId: String, name: String, badgeLabel: String, checkedAt: Long)
    @Query("DELETE FROM extension_stores WHERE storeId = :storeId")
    suspend fun removeStore(storeId: String)
}

@Dao
interface DownloadDao {
    @Query("SELECT * FROM chapter_downloads ORDER BY createdAt DESC")
    fun observeDownloads(): Flow<List<ChapterDownloadEntity>>
    @Query("SELECT * FROM chapter_downloads WHERE chapterId = :chapterId LIMIT 1")
    suspend fun getDownload(chapterId: String): ChapterDownloadEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveDownload(download: ChapterDownloadEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun savePages(pages: List<DownloadPageEntity>)
    @Query("SELECT * FROM download_pages WHERE chapterId = :chapterId ORDER BY pageIndex")
    suspend fun getPages(chapterId: String): List<DownloadPageEntity>
    @Query("UPDATE download_pages SET imageUrl = :imageUrl WHERE id = :pageId")
    suspend fun updatePageUrl(pageId: Long, imageUrl: String)
    @Query("UPDATE download_pages SET downloaded = 1, localPath = :path WHERE id = :pageId")
    suspend fun markPageDownloaded(pageId: Long, path: String)
    @Query("UPDATE chapter_downloads SET status = :status, updatedAt = :updatedAt WHERE chapterId = :chapterId")
    suspend fun updateStatus(chapterId: String, status: String, updatedAt: Long = System.currentTimeMillis())
    @Query("UPDATE chapter_downloads SET status = :status, updatedAt = :updatedAt WHERE chapterId = :chapterId AND status = :expectedStatus")
    suspend fun updateStatusIfCurrent(chapterId: String, expectedStatus: String, status: String, updatedAt: Long = System.currentTimeMillis())
    @Query("UPDATE chapter_downloads SET downloadedPages = :count, updatedAt = :updatedAt WHERE chapterId = :chapterId")
    suspend fun updateProgress(chapterId: String, count: Int, updatedAt: Long = System.currentTimeMillis())
    @Query("DELETE FROM download_pages WHERE chapterId = :chapterId")
    suspend fun deletePages(chapterId: String)
    @Query("DELETE FROM chapter_downloads WHERE chapterId = :chapterId")
    suspend fun deleteDownload(chapterId: String)
}

@Database(
    entities = [SavedSeriesEntity::class, ReadingProgressEntity::class, ChapterDownloadEntity::class, DownloadPageEntity::class, ExtensionStoreEntity::class],
    version = 3,
    exportSchema = false
)
abstract class CircleCielDatabase : RoomDatabase() {
    abstract fun seriesDao(): SeriesDao
    abstract fun readingProgressDao(): ReadingProgressDao
    abstract fun downloadDao(): DownloadDao
    abstract fun extensionStoreDao(): ExtensionStoreDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS chapter_downloads (chapterId TEXT NOT NULL PRIMARY KEY, seriesId TEXT NOT NULL, seriesTitle TEXT NOT NULL, chapterTitle TEXT NOT NULL, scanlationGroup TEXT, status TEXT NOT NULL, downloadedPages INTEGER NOT NULL, totalPages INTEGER NOT NULL, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS download_pages (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, chapterId TEXT NOT NULL, pageIndex INTEGER NOT NULL, imageUrl TEXT NOT NULL, localPath TEXT, downloaded INTEGER NOT NULL)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_download_pages_chapterId_pageIndex ON download_pages (chapterId, pageIndex)")
            }
        }
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS extension_stores (storeId TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, badgeLabel TEXT NOT NULL, repositoryUrl TEXT NOT NULL, signingKeySha256 TEXT NOT NULL, addedAt INTEGER NOT NULL, lastCheckedAt INTEGER NOT NULL)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_extension_stores_repositoryUrl ON extension_stores (repositoryUrl)")
            }
        }
        @Volatile private var INSTANCE: CircleCielDatabase? = null
        fun getInstance(context: Context): CircleCielDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(context.applicationContext, CircleCielDatabase::class.java, "circle-ciel.db")
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3).build().also { INSTANCE = it }
            }
    }
}

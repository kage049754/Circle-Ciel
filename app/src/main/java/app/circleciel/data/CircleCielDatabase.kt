package app.circleciel.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import android.content.Context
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

@Database(
    entities = [SavedSeriesEntity::class, ReadingProgressEntity::class],
    version = 1,
    exportSchema = false
)
abstract class CircleCielDatabase : RoomDatabase() {
    abstract fun seriesDao(): SeriesDao
    abstract fun readingProgressDao(): ReadingProgressDao

    companion object {
        @Volatile private var INSTANCE: CircleCielDatabase? = null

        fun getInstance(context: Context): CircleCielDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CircleCielDatabase::class.java,
                    "circle-ciel.db"
                ).build().also { INSTANCE = it }
            }
    }
}

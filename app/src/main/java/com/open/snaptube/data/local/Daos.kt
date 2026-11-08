package com.open.snaptube.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.open.snaptube.domain.model.DownloadStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: DownloadItemEntity): Long

    @Update(onConflict = OnConflictStrategy.REPLACE)
    suspend fun update(item: DownloadItemEntity)

    @Query("SELECT * FROM downloads WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): DownloadItemEntity?

    @Query("SELECT * FROM downloads WHERE id = :id LIMIT 1")
    fun observeById(id: Long): Flow<DownloadItemEntity?>

    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<DownloadItemEntity>>

    @Query("SELECT * FROM downloads WHERE status = :status")
    suspend fun getByStatus(status: DownloadStatus): List<DownloadItemEntity>

    @Query("UPDATE downloads SET status = :status, error = :error WHERE id = :id")
    suspend fun setStatus(id: Long, status: DownloadStatus, error: String? = null)

    @Query("UPDATE downloads SET progress = :progress, speedEta = :speedEta, sizeLabel = :sizeLabel WHERE id = :id")
    suspend fun setProgress(id: Long, progress: Int, speedEta: String?, sizeLabel: String?)

    @Query("UPDATE downloads SET title = :title, thumbnailUrl = :thumb, uploader = :uploader, durationSec = :dur WHERE id = :id")
    suspend fun setMeta(id: Long, title: String, thumb: String?, uploader: String?, dur: Long?)

    @Query("SELECT * FROM downloads WHERE status IN (:statuses)")
    suspend fun getByStatuses(statuses: List<DownloadStatus>): List<DownloadItemEntity>

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM downloads WHERE status IN (:statuses)")
    suspend fun deleteByStatuses(statuses: List<DownloadStatus>)

    @Query("DELETE FROM downloads")
    suspend fun deleteAll()
}

@Dao
interface CookieDao {
    @Query("SELECT * FROM cookies ORDER BY id DESC")
    fun observeAll(): Flow<List<CookieItemEntity>>

    @Query("SELECT * FROM cookies WHERE enabled = 1 ORDER BY id DESC")
    suspend fun getAllEnabled(): List<CookieItemEntity>

    @Query("SELECT * FROM cookies WHERE url = :url LIMIT 1")
    suspend fun getByUrl(url: String): CookieItemEntity?

    @Query("UPDATE cookies SET content = :content, description = :description, enabled = :enabled WHERE id = :id")
    suspend fun updateContent(id: Long, content: String, description: String, enabled: Boolean)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(item: CookieItemEntity): Long

    @Delete
    suspend fun delete(item: CookieItemEntity)

    @Query("DELETE FROM cookies")
    suspend fun deleteAll()

    @Query("UPDATE cookies SET enabled = :enabled WHERE id = :id")
    suspend fun changeEnabledState(id: Long, enabled: Boolean)
}

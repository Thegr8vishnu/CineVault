package com.cinevault.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface VideoDao {
    @Query("SELECT * FROM videos ORDER BY dateAddedSec DESC")
    fun observeAll(): Flow<List<LocalVideo>>

    @Query("SELECT * FROM videos WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<LocalVideo?>

    @Query("SELECT * FROM videos WHERE id = :id LIMIT 1")
    suspend fun byId(id: String): LocalVideo?

    @Query("SELECT * FROM videos ORDER BY dateAddedSec DESC")
    suspend fun allOnce(): List<LocalVideo>

    @Query("SELECT * FROM videos WHERE tmdbId IS NULL ORDER BY dateAddedSec DESC")
    suspend fun unmatchedOnce(): List<LocalVideo>

    @Query("SELECT * FROM videos WHERE tmdbId = :tmdbId AND tmdbType = :type")
    suspend fun byTmdb(tmdbId: Int, type: String): List<LocalVideo>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<LocalVideo>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: LocalVideo)

    @Query("DELETE FROM videos WHERE id NOT IN (:keepIds)")
    suspend fun deleteMissing(keepIds: List<String>)

    @Query("DELETE FROM videos")
    suspend fun deleteAll()

    @Query("UPDATE videos SET isFavorite = :v WHERE id = :id")
    suspend fun setFavorite(id: String, v: Boolean)

    @Query("UPDATE videos SET inWatchlist = :v WHERE id = :id")
    suspend fun setWatchlist(id: String, v: Boolean)

    @Query("UPDATE videos SET playPositionMs = :pos, lastPlayedAt = :at, finished = :fin WHERE id = :id")
    suspend fun setProgress(id: String, pos: Long, at: Long, fin: Boolean)

    @Query("UPDATE videos SET playPositionMs = 0, finished = 0 WHERE id = :id")
    suspend fun resetProgress(id: String)

    @Query("SELECT COUNT(*) FROM videos")
    suspend fun count(): Int
}

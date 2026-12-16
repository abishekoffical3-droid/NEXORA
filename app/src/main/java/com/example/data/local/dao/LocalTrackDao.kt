package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.LocalTrackEntity
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for offline local music playlist persistence in Room.
 */
@Dao
interface LocalTrackDao {

    @Query("SELECT * FROM local_tracks ORDER BY addedAtTimestamp DESC")
    fun getAllTracks(): Flow<List<LocalTrackEntity>>

    @Query("SELECT * FROM local_tracks WHERE moodCategory = :category ORDER BY addedAtTimestamp DESC")
    fun getTracksByCategory(category: String): Flow<List<LocalTrackEntity>>

    @Query("SELECT * FROM local_tracks WHERE id = :id LIMIT 1")
    suspend fun getTrackById(id: String): LocalTrackEntity?

    @Query("SELECT * FROM local_tracks WHERE uriString = :uriString LIMIT 1")
    suspend fun getTrackByUri(uriString: String): LocalTrackEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrack(track: LocalTrackEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTracks(tracks: List<LocalTrackEntity>)

    @Query("UPDATE local_tracks SET moodCategory = :moodCategory WHERE id = :id")
    suspend fun updateTrackCategory(id: String, moodCategory: String)

    @Delete
    suspend fun deleteTrack(track: LocalTrackEntity)

    @Query("DELETE FROM local_tracks WHERE id = :id")
    suspend fun deleteTrackById(id: String): Int

    @Query("DELETE FROM local_tracks")
    suspend fun clearAllTracks()
}

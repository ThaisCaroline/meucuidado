package com.meucuidado.data.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import com.meucuidado.data.db.entity.HealthPhotoEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface HealthPhotoDao {

    @Query("SELECT * FROM health_photos WHERE profileId = :profileId AND entryDate = :date ORDER BY id ASC")
    fun observeForDay(profileId: Long, date: Long): Flow<List<HealthPhotoEntity>>

    @Query("SELECT * FROM health_photos WHERE profileId = :profileId AND entryDate BETWEEN :start AND :end ORDER BY entryDate ASC, id ASC")
    suspend fun getForPeriod(profileId: Long, start: Long, end: Long): List<HealthPhotoEntity>

    @Query("SELECT * FROM health_photos")
    suspend fun getAllForBackup(): List<HealthPhotoEntity>

    @Insert
    suspend fun insert(photo: HealthPhotoEntity): Long

    @Delete
    suspend fun delete(photo: HealthPhotoEntity)
}

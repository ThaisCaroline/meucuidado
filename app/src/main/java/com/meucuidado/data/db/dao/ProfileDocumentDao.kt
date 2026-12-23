package com.meucuidado.data.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.meucuidado.data.db.entity.ProfileDocumentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDocumentDao {

    @Query("SELECT * FROM profile_documents WHERE profileId = :profileId ORDER BY documentDate DESC, createdAt DESC")
    fun observeForProfile(profileId: Long): Flow<List<ProfileDocumentEntity>>

    @Query("SELECT * FROM profile_documents WHERE profileId = :profileId")
    suspend fun getForProfileOnce(profileId: Long): List<ProfileDocumentEntity>

    @Query("SELECT * FROM profile_documents")
    suspend fun getAllForBackup(): List<ProfileDocumentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(document: ProfileDocumentEntity): Long

    @Update
    suspend fun update(document: ProfileDocumentEntity)

    @Delete
    suspend fun delete(document: ProfileDocumentEntity)
}

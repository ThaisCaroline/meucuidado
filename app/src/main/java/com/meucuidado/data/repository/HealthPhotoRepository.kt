package com.meucuidado.data.repository

import android.content.Context
import android.net.Uri
import com.meucuidado.data.db.dao.HealthPhotoDao
import com.meucuidado.data.db.entity.HealthPhotoEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HealthPhotoRepository @Inject constructor(
    private val dao: HealthPhotoDao,
    @ApplicationContext private val context: Context
) {

    fun observeForDay(profileId: Long, date: Long): Flow<List<HealthPhotoEntity>> =
        dao.observeForDay(profileId, date)

    suspend fun getForPeriod(profileId: Long, start: Long, end: Long): List<HealthPhotoEntity> =
        dao.getForPeriod(profileId, start, end)

    suspend fun savePhoto(profileId: Long, entryDate: Long, uri: Uri, caption: String = ""): HealthPhotoEntity {
        val file = copyToInternalStorage(profileId, uri)
        val entity = HealthPhotoEntity(
            profileId = profileId,
            entryDate = entryDate,
            filePath = file.absolutePath,
            caption = caption
        )
        val id = dao.insert(entity)
        return entity.copy(id = id)
    }

    suspend fun deletePhoto(photo: HealthPhotoEntity) {
        File(photo.filePath).delete()
        dao.delete(photo)
    }

    private fun copyToInternalStorage(profileId: Long, uri: Uri): File {
        val dir = File(context.filesDir, "health_photos/$profileId").also { it.mkdirs() }
        val file = File(dir, "${System.currentTimeMillis()}.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        }
        return file
    }
}

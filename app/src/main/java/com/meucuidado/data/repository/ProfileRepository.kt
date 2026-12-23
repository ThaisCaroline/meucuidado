package com.meucuidado.data.repository

import android.content.Context
import com.meucuidado.data.db.dao.ProfileDao
import com.meucuidado.data.db.entity.ProfileEntity
import com.meucuidado.notification.BirthdayAlarmScheduler
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProfileRepository @Inject constructor(
    private val profileDao: ProfileDao,
    private val birthdayAlarmScheduler: BirthdayAlarmScheduler,
    @ApplicationContext private val context: Context
) {

    fun getAllProfiles(): Flow<List<ProfileEntity>> = profileDao.getAll()

    fun getProfileById(profileId: Long): Flow<ProfileEntity?> = profileDao.getById(profileId)

    suspend fun insertProfile(profile: ProfileEntity): Long {
        val newId = profileDao.insert(profile)
        if (profile.isSelf) profileDao.clearSelfExcept(newId)
        if (profile.birthDate != null) {
            birthdayAlarmScheduler.scheduleBirthday(profile.copy(id = newId))
        }
        return newId
    }

    suspend fun updateProfile(profile: ProfileEntity) {
        profileDao.update(profile)
        if (profile.isSelf) profileDao.clearSelfExcept(profile.id)
        if (profile.birthDate != null) {
            birthdayAlarmScheduler.scheduleBirthday(profile)
        } else {
            birthdayAlarmScheduler.cancelBirthday(profile.id)
        }
    }

    suspend fun deleteProfile(profile: ProfileEntity) {
        profileDao.delete(profile)
        birthdayAlarmScheduler.cancelBirthday(profile.id)
        // O banco apaga os registros em cascata, mas não os arquivos: removemos fotos e PDFs do perfil.
        // Feito fora da thread principal: a pasta de documentos pode ter muitos arquivos grandes.
        withContext(Dispatchers.IO) {
            profile.photoPath?.let { File(it).delete() }
            File(context.filesDir, "health_photos/${profile.id}").deleteRecursively()
            File(context.filesDir, "documents/profile_${profile.id}").deleteRecursively()
        }
    }
}

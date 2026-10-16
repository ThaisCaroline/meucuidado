package com.meucuidado.notification

import com.meucuidado.data.db.dao.HealthDao
import com.meucuidado.data.db.dao.WaterDao
import com.meucuidado.data.repository.MedicationRepository
import com.meucuidado.data.repository.PetRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface CareReminderEntryPoint {
    fun petRepository(): PetRepository
    fun medicationRepository(): MedicationRepository
    fun waterDao(): WaterDao
    fun healthDao(): HealthDao
}
package com.meucuidado.widget

import com.meucuidado.data.repository.MedicationRepository
import com.meucuidado.data.repository.ProfileRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface TodayWidgetEntryPoint {
    fun profileRepository(): ProfileRepository
    fun medicationRepository(): MedicationRepository
}
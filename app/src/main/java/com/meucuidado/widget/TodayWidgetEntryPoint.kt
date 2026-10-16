package com.meucuidado.widget

import com.meucuidado.data.repository.MedicationRepository
import com.meucuidado.data.repository.PetRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface TodayWidgetEntryPoint {
    fun petRepository(): PetRepository
    fun medicationRepository(): MedicationRepository
}
package com.meucuidado.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// Lembrete diário para a pessoa medir (ex.: glicemia em jejum às 07:00).
@Entity(
    tableName = "measurement_reminders",
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("profileId")]
)
data class MeasurementReminderEntity(

    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val profileId: Long,

    // GLUCOSE, PRESSURE ou HEART_RATE
    val type: String,

    // Horário fixo diário no formato "HH:mm"
    val timeOfDay: String,

    val enabled: Boolean = true
)

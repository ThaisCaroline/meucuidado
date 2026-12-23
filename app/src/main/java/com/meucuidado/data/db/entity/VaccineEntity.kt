package com.meucuidado.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "vaccines",
    foreignKeys = [ForeignKey(
        entity = ProfileEntity::class,
        parentColumns = ["id"],
        childColumns = ["profileId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("profileId")]
)
data class VaccineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val type: String,           // "APPOINTMENT", "EXAM", "OTHER" (legado: "VACCINE", "DEWORMER")
    val name: String,
    val administeredAt: Long?,  // null = ainda não administrada (só agendada)
    val nextDueDate: Long?,     // data da próxima dose para lembrete
    val notes: String?,
    val reminderEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

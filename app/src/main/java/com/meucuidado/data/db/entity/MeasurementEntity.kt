package com.meucuidado.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// Uma medição de saúde feita pela pessoa (glicemia, pressão arterial ou batimentos).
// Os valores vêm de aparelhos externos e são digitados à mão; o app não mede nada.
//   GLUCOSE    -> value = glicemia em mg/dL
//   PRESSURE   -> value = sistólica (máxima), value2 = diastólica (mínima), pulse = batimentos (opcional)
//   HEART_RATE -> value = batimentos por minuto
@Entity(
    tableName = "measurements",
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("profileId", "type", "measuredAt")]
)
data class MeasurementEntity(

    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val profileId: Long,

    // GLUCOSE, PRESSURE ou HEART_RATE (ver domain/MeasurementTypes.kt)
    val type: String,

    // Momento da medição (timestamp em ms)
    val measuredAt: Long,

    val value: Int,
    val value2: Int? = null,
    val pulse: Int? = null,

    // Só para glicemia: FASTING, BEFORE_MEAL, AFTER_MEAL ou OTHER
    val context: String? = null,

    val notes: String? = null,

    // Horário de "Lembretes para medir" que esta medição cumpriu (quando registrada pelo cartão da aba Hoje)
    val reminderId: Long? = null
)

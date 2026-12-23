package com.meucuidado.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// Registra cada vez que o usuário anota que o perfil bebeu água
// O usuário pode registrar várias vezes ao dia — o app soma tudo
// para comparar com a meta diária
@Entity(
    tableName = "water_logs",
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
data class WaterLogEntity(

    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val profileId: Long,

    // Momento exato em que o usuário registrou (timestamp completo)
    // Diferente do MealLogEntity que guarda só a data —
    // aqui guardamos hora também para exibir "bebeu às 10h, às 14h..."
    val registeredAt: Long = System.currentTimeMillis(),

    // Quantidade de água em mililitros neste registro
    // Ex: 150 (um copo pequeno), 250 (um copo médio)
    val amountMl: Double,

    // Observação opcional — ex: "bebeu sozinho", "ofereci na seringa"
    val notes: String? = null
)

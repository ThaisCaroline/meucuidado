package com.meucuidado.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// Entrada do diário de saúde — o usuário registra como o perfil está
// Todos os campos de observação são opcionais (nullable)
// porque o usuário não precisa preencher tudo em toda entrada
@Entity(
    tableName = "health_entries",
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
data class HealthEntryEntity(

    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val profileId: Long,

    // Data e hora do registro
    val registeredAt: Long = System.currentTimeMillis(),

    // Comportamento geral:
    // "NORMAL"    = normal, ativo
    // "LETHARGIC" = apático, sem energia
    // "AGITATED"  = agitado, inquieto
    // "SLEEPY"    = sonolento além do normal
    val behavior: String? = null,

    // Estado das fezes:
    // "NORMAL"   = consistência normal
    // "SOFT"     = amolecidas
    // "DIARRHEA" = diarreia
    // "ABSENT"   = não evacuou
    // "BLOOD"    = com sangue — sinal de alerta importante
    val fecesStatus: String? = null,

    // Estado da urina:
    // "NORMAL"    = cor e volume normais
    // "INCREASED" = urinando mais que o habitual
    // "REDUCED"   = urinando menos
    // "ABSENT"    = não urinou
    // "BLOOD"     = com sangue — sinal de alerta importante
    val urineStatus: String? = null,

    // Número de episódios de vômito — 0 = não vomitou, null = não observado
    val vomitCount: Int? = null,

    // Mobilidade:
    // "NORMAL"   = se move normalmente
    // "REDUCED"  = dificuldade para se mover
    // "IMMOBILE" = não está se movendo
    val mobility: String? = null,

    // Sinais de dor (comportamentais — o usuário não mede, apenas observa):
    // "NONE"     = não aparenta dor
    // "APPARENT" = parece estar com dor (geme, se lambe em excesso, postura encurvada)
    // "EVIDENT"  = demonstra dor claramente
    val painSigns: String? = null,

    // Campo livre para o usuário descrever qualquer observação não coberta acima
    // Ex: "dormiu o dia todo", "não quer brincar", "latiu quando toquei na barriga"
    val observations: String? = null,

    // Diário "de gente": como a pessoa se sentiu, sintomas e horas de sono
    val mood: String? = null,          // GREAT, GOOD, FAIR, BAD, VERY_BAD
    val symptoms: String? = null,      // códigos separados por vírgula (ver DiaryOptions)
    val sleepHours: Double? = null     // 0 a 24
)

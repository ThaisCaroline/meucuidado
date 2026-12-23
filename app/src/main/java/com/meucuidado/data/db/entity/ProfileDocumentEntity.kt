package com.meucuidado.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// Exame ou documento em PDF do perfil.
// O arquivo é copiado para o armazenamento interno do app (filesDir/documents/profile_<id>/),
// então continua disponível mesmo que o arquivo original seja apagado da galeria ou dos downloads.
@Entity(
    tableName = "profile_documents",
    foreignKeys = [ForeignKey(
        entity = ProfileEntity::class,
        parentColumns = ["id"],
        childColumns = ["profileId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("profileId")]
)
data class ProfileDocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val title: String,
    // Data do exame: início do dia no horário local
    val documentDate: Long,
    // Caminho absoluto do PDF copiado para o armazenamento interno
    val filePath: String,
    val fileSizeBytes: Long,
    val createdAt: Long = System.currentTimeMillis()
)

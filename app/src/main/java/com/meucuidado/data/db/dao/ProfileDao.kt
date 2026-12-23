package com.meucuidado.data.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.meucuidado.data.db.entity.ProfileEntity
import kotlinx.coroutines.flow.Flow

// @Dao (Data Access Object) é uma interface que define as operações
// que podemos fazer na tabela "perfis".
// O Room gera automaticamente o código de implementação dessas funções —
// você não precisa escrever nenhum SQL manualmente (exceto nas @Query).
@Dao
interface ProfileDao {

    // Flow<List<ProfileEntity>> é um "stream" de dados reativo.
    // Em vez de buscar os perfis uma vez, o Flow fica "escutando" o banco.
    // Toda vez que um perfil for adicionado, editado ou removido,
    // a tela que está observando esse Flow é atualizada automaticamente.
    // É como uma TV ao vivo em vez de uma foto tirada uma vez.
    @Query("SELECT * FROM profiles ORDER BY isSelf DESC, name ASC")
    fun getAll(): Flow<List<ProfileEntity>>

    // Busca um perfil específico pelo id.
    // Flow<ProfileEntity?> — o "?" significa que pode retornar null
    // caso o perfil com esse id não exista.
    @Query("SELECT * FROM profiles WHERE id = :profileId")
    fun getById(profileId: Long): Flow<ProfileEntity?>

    // suspend fun = função que pode ser pausada e retomada (coroutine).
    // Operações de banco de dados não devem rodar na thread principal
    // (a que desenha a tela) para não travar o app.
    // O "suspend" garante que ela rode em background automaticamente.
    //
    // OnConflictStrategy.REPLACE: se tentar inserir um perfil com id já existente,
    // substitui o existente em vez de dar erro.
    // Retorna o id gerado para o novo perfil.
    @Query("SELECT * FROM profiles")
    suspend fun getAllOnce(): List<ProfileEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(profile: ProfileEntity): Long

    // Atualiza um perfil já existente no banco.
    // O Room encontra o registro pelo id e atualiza os outros campos.
    // Só um perfil pode ser "Você": ao marcar um, desmarca os outros.
    @Query("UPDATE profiles SET isSelf = 0 WHERE id != :exceptId AND isSelf = 1")
    suspend fun clearSelfExcept(exceptId: Long)

    @Update
    suspend fun update(profile: ProfileEntity)

    // Remove um perfil do banco.
    // Por causa do CASCADE definido nas ForeignKeys das outras tabelas,
    // isso também apaga todos os medicamentos, logs, etc. deste perfil.
    @Delete
    suspend fun delete(profile: ProfileEntity)
}

package com.multipedidos.app.data.local.dao

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import com.multipedidos.app.data.local.entity.ClienteEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ClienteDao {

    @Query("SELECT * FROM clientes WHERE deletadoEm IS NULL ORDER BY nome ASC")
    fun listarAtivos(): Flow<List<ClienteEntity>>

    @Query(
        """
        SELECT * FROM clientes
        WHERE deletadoEm IS NULL
          AND (nome LIKE '%' || :termo || '%' OR cnpj LIKE '%' || :termo || '%')
        ORDER BY nome ASC
        """
    )
    fun buscar(termo: String): Flow<List<ClienteEntity>>

    @Query("SELECT * FROM clientes WHERE id = :id LIMIT 1")
    suspend fun buscarPorId(id: String): ClienteEntity?

    @Upsert
    suspend fun salvar(cliente: ClienteEntity)

    @Query(
        """
        UPDATE clientes
        SET deletadoEm = :agoraMillis, atualizadoEm = :agoraMillis, pendenteSync = 1
        WHERE id = :id
        """
    )
    suspend fun removerLogicamente(id: String, agoraMillis: Long)

    @Query("SELECT * FROM clientes WHERE pendenteSync = 1")
    suspend fun listarPendentesSync(): List<ClienteEntity>

    @Query("UPDATE clientes SET pendenteSync = 0 WHERE id = :id AND atualizadoEm = :atualizadoEm")
    suspend fun marcarSincronizado(id: String, atualizadoEm: Long)
}
package com.multipedidos.app.data.local.dao

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import com.multipedidos.app.data.local.entity.ProdutoEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProdutoDao {

    @Query("SELECT * FROM produtos WHERE deletadoEm IS NULL ORDER BY nome ASC")
    fun listarAtivos(): Flow<List<ProdutoEntity>>

    @Upsert
    suspend fun salvar(produto: ProdutoEntity)

    @Query(
        """
        UPDATE produtos
        SET deletadoEm = :agoraMillis, atualizadoEm = :agoraMillis, pendenteSync = 1
        WHERE id = :id
        """
    )
    suspend fun removerLogicamente(id: String, agoraMillis: Long)
}
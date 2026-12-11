package com.multipedidos.app.data.local.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Upsert
import com.multipedidos.app.data.local.entity.ItemPedidoEntity
import com.multipedidos.app.data.local.entity.PedidoCompleto
import com.multipedidos.app.data.local.entity.PedidoEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PedidoDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun inserirPedido(pedido: PedidoEntity)

    @Upsert
    suspend fun atualizarPedido(pedido: PedidoEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun inserirItens(itens: List<ItemPedidoEntity>)

    @Query("DELETE FROM itens_pedido WHERE pedidoId = :pedidoId")
    suspend fun deletarItensDoPedido(pedidoId: String)

    @Transaction
    suspend fun salvarPedidoCompleto(pedido: PedidoEntity, itens: List<ItemPedidoEntity>) {
        inserirPedido(pedido)
        inserirItens(itens)
    }

    @Transaction
    suspend fun atualizarPedidoCompleto(pedido: PedidoEntity, itens: List<ItemPedidoEntity>) {
        atualizarPedido(pedido)
        deletarItensDoPedido(pedido.id)
        inserirItens(itens)
    }

    @Query(
        """
        UPDATE pedidos
        SET deletadoEm = :agoraMillis, atualizadoEm = :agoraMillis, pendenteSync = 1
        WHERE id = :id
        """
    )
    suspend fun removerLogicamente(id: String, agoraMillis: Long)

    @Transaction
    @Query("SELECT * FROM pedidos WHERE deletadoEm IS NULL ORDER BY dataHoraMillis DESC")
    fun listarPedidosCompletos(): Flow<List<PedidoCompleto>>

    @Transaction
    @Query(
        """
        SELECT * FROM pedidos
        WHERE deletadoEm IS NULL AND criadoPorUid = :uid
        ORDER BY dataHoraMillis DESC
        """
    )
    fun listarPedidosCompletosPorUsuario(uid: String): Flow<List<PedidoCompleto>>

    @Transaction
    @Query("SELECT * FROM pedidos WHERE id = :pedidoId LIMIT 1")
    suspend fun buscarPedidoCompleto(pedidoId: String): PedidoCompleto?

    @Query("SELECT * FROM pedidos WHERE id = :pedidoId LIMIT 1")
    suspend fun buscarPedidoPorId(pedidoId: String): PedidoEntity?

    @Transaction
    @Query("SELECT * FROM pedidos WHERE pendenteSync = 1")
    suspend fun listarPendentesSync(): List<PedidoCompleto>

    @Query(
        """
        UPDATE pedidos
        SET pendenteSync = 0, criadoPorUid = :donoUid
        WHERE id = :id AND atualizadoEm = :atualizadoEm
        """
    )
    suspend fun marcarSincronizado(id: String, atualizadoEm: Long, donoUid: String)
}
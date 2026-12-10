package com.multipedidos.app.data.local.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Transaction
import com.multipedidos.app.data.local.entity.ItemPedidoEntity
import com.multipedidos.app.data.local.entity.PedidoCompleto
import com.multipedidos.app.data.local.entity.PedidoEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PedidoDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun inserirPedido(pedido: PedidoEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun inserirItens(itens: List<ItemPedidoEntity>)

    @Transaction
    suspend fun salvarPedidoCompleto(pedido: PedidoEntity, itens: List<ItemPedidoEntity>) {
        inserirPedido(pedido)
        inserirItens(itens)
    }

    @Transaction
    @Query("SELECT * FROM pedidos WHERE deletadoEm IS NULL ORDER BY dataHoraMillis DESC")
    fun listarPedidosCompletos(): Flow<List<PedidoCompleto>>

    @Transaction
    @Query("SELECT * FROM pedidos WHERE id = :pedidoId LIMIT 1")
    suspend fun buscarPedidoCompleto(pedidoId: String): PedidoCompleto?
}
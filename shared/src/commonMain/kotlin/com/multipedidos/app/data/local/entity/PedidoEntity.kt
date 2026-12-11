package com.multipedidos.app.data.local.entity

import androidx.room3.Embedded
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import androidx.room3.Relation

@Entity(
    tableName = "pedidos",
    foreignKeys = [
        ForeignKey(
            entity = ClienteEntity::class,
            parentColumns = ["id"],
            childColumns = ["clienteId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index("clienteId")]
)
data class PedidoEntity(
    @PrimaryKey val id: String,
    val clienteId: String,
    val criadoPorUid: String = "",
    val dataHoraMillis: Long,
    val valorTotalCentavos: Long,
    val observacao: String = "",
    val atualizadoEm: Long,
    val deletadoEm: Long? = null,
    val pendenteSync: Boolean = true
)

@Entity(
    tableName = "itens_pedido",
    foreignKeys = [
        ForeignKey(
            entity = PedidoEntity::class,
            parentColumns = ["id"],
            childColumns = ["pedidoId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ProdutoEntity::class,
            parentColumns = ["id"],
            childColumns = ["produtoId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index("pedidoId"), Index("produtoId")]
)
data class ItemPedidoEntity(
    @PrimaryKey val id: String,
    val pedidoId: String,
    val produtoId: String,
    val nomeProdutoNaVenda: String,
    val unidadeNaVenda: String = "UN",
    val quantidade: Int,
    val valorUnitarioCentavos: Long,
    val subtotalCentavos: Long
)

data class PedidoCompleto(
    @Embedded val pedido: PedidoEntity,
    @Relation(
        parentColumns = ["clienteId"],
        entityColumns = ["id"]
    )
    val cliente: ClienteEntity,
    @Relation(
        parentColumns = ["id"],
        entityColumns = ["pedidoId"]
    )
    val itens: List<ItemPedidoEntity>
)
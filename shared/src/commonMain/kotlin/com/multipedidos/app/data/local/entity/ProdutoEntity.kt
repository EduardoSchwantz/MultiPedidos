package com.multipedidos.app.data.local.entity

import androidx.room3.Entity
import androidx.room3.PrimaryKey

@Entity(tableName = "produtos")
data class ProdutoEntity(
    @PrimaryKey val id: String,
    val nome: String,
    val unidade: String = "UN",
    val valorUnitarioCentavos: Long,
    val atualizadoEm: Long,
    val deletadoEm: Long? = null,
    val pendenteSync: Boolean = true
)
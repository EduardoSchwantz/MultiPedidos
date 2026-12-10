package com.multipedidos.app.data.local.entity

import androidx.room3.Entity
import androidx.room3.PrimaryKey
import kotlin.math.roundToLong

@Entity(tableName = "produtos")
data class ProdutoEntity(
    @PrimaryKey val id: String,
    val nome: String,
    val unidade: String = "UN",
    val unidadesPorCaixa: Int = 1,
    val categoria: String = "Geral",
    val valorUnitarioCentavos: Long,
    val atualizadoEm: Long,
    val deletadoEm: Long? = null,
    val pendenteSync: Boolean = true
) {
    val valorPorUnidadeNaCaixaCentavos: Long
        get() = if (unidadesPorCaixa > 1) {
            (valorUnitarioCentavos.toDouble() / unidadesPorCaixa).roundToLong()
        } else {
            valorUnitarioCentavos
        }
}
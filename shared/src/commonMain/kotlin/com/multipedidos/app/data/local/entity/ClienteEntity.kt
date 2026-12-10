package com.multipedidos.app.data.local.entity

import androidx.room3.Entity
import androidx.room3.PrimaryKey

@Entity(tableName = "clientes")
data class ClienteEntity(
    @PrimaryKey val id: String,
    val nome: String,
    val cnpj: String,
    val endereco: String,
    val atualizadoEm: Long,
    val deletadoEm: Long? = null,
    val pendenteSync: Boolean = true,
)
package com.multipedidos.app.platform

data class UsuarioLogado(
    val uid: String,
    val email: String,
    val ehAdmin: Boolean
)

interface CloudSyncService {
    fun usuarioAtual(): UsuarioLogado?
    suspend fun entrar(email: String, senha: String): Result<UsuarioLogado>
    fun sair()
    suspend fun sincronizar(): Result<String>
}
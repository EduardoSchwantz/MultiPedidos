package com.multipedidos.app.platform

class IosCloudSyncService : CloudSyncService {
    override fun usuarioAtual(): UsuarioLogado? = null

    override suspend fun entrar(email: String, senha: String): Result<UsuarioLogado> {
        return Result.failure(UnsupportedOperationException("Sincronização iOS em breve."))
    }

    override fun sair() {}

    override suspend fun sincronizar(): Result<String> {
        return Result.failure(UnsupportedOperationException("Sincronização iOS em breve."))
    }
}
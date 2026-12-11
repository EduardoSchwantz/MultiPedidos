package com.multipedidos.app.platform

class IosAppUpdateService : AppUpdateService {
    override suspend fun verificarAtualizacao(): AtualizacaoDisponivel? = null

    override fun abrirLinkAtualizacao(url: String): Result<Unit> {
        return Result.failure(UnsupportedOperationException("Atualização iOS via App Store."))
    }
}
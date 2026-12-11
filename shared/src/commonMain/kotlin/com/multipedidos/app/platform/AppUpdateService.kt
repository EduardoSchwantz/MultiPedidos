package com.multipedidos.app.platform

data class AtualizacaoDisponivel(
    val versaoCodigo: Int,
    val versaoNome: String,
    val urlDownload: String,
    val novidades: String,
    val obrigatoria: Boolean
)

interface AppUpdateService {
    suspend fun verificarAtualizacao(): AtualizacaoDisponivel?
    fun abrirLinkAtualizacao(url: String): Result<Unit>
}
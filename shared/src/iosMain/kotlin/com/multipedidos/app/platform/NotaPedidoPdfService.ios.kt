package com.multipedidos.app.platform

import com.multipedidos.app.data.local.entity.PedidoCompleto

class IosNotaPedidoPdfService : NotaPedidoPdfService {
    override suspend fun gerarECompartilhar(pedidoCompleto: PedidoCompleto): Result<Unit> {
        return Result.failure(
            UnsupportedOperationException("Geração de PDF no iOS será implementada na versão Apple.")
        )
    }
}
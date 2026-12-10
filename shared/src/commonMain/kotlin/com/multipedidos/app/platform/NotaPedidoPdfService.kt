package com.multipedidos.app.platform

import com.multipedidos.app.data.local.entity.PedidoCompleto

interface NotaPedidoPdfService {
    suspend fun gerarECompartilhar(pedidoCompleto: PedidoCompleto): Result<Unit>
}
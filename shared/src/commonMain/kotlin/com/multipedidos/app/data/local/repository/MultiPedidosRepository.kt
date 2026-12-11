package com.multipedidos.app.data.repository

import com.multipedidos.app.data.local.AppDatabase
import com.multipedidos.app.data.local.entity.ClienteEntity
import com.multipedidos.app.data.local.entity.ItemPedidoEntity
import com.multipedidos.app.data.local.entity.PedidoCompleto
import com.multipedidos.app.data.local.entity.PedidoEntity
import com.multipedidos.app.data.local.entity.ProdutoEntity
import com.multipedidos.app.util.agoraMillis
import com.multipedidos.app.util.gerarUuid
import kotlinx.coroutines.flow.Flow

data class ItemCarrinho(
    val produto: ProdutoEntity,
    val quantidade: Int,
    val valorUnitarioCentavos: Long = produto.valorUnitarioCentavos
) {
    val subtotalCentavos: Long
        get() = valorUnitarioCentavos * quantidade
}

interface MultiPedidosRepository {
    fun listarClientes(busca: String = ""): Flow<List<ClienteEntity>>
    suspend fun salvarCliente(
        nome: String,
        cnpj: String,
        endereco: String,
        idExistente: String? = null
    )
    suspend fun removerCliente(id: String)

    fun listarProdutos(): Flow<List<ProdutoEntity>>
    suspend fun salvarProduto(
        nome: String,
        valorUnitarioCentavos: Long,
        unidade: String = "UN",
        unidadesPorCaixa: Int = 1,
        categoria: String = "Geral",
        idExistente: String? = null
    )
    suspend fun removerProduto(id: String)

    suspend fun finalizarPedido(
        clienteId: String,
        itens: List<ItemCarrinho>,
        observacao: String = "",
        criadoPorUid: String = ""
    ): PedidoCompleto

    suspend fun atualizarPedido(
        pedidoOriginal: PedidoEntity,
        itens: List<ItemCarrinho>,
        observacao: String = ""
    ): PedidoCompleto

    suspend fun removerPedido(id: String)

    fun listarPedidos(usuarioUid: String? = null): Flow<List<PedidoCompleto>>
}

class LocalMultiPedidosRepository(
    private val database: AppDatabase
) : MultiPedidosRepository {

    private val clienteDao = database.clienteDao()
    private val produtoDao = database.produtoDao()
    private val pedidoDao = database.pedidoDao()

    override fun listarClientes(busca: String): Flow<List<ClienteEntity>> {
        val termo = busca.trim()
        return if (termo.isEmpty()) {
            clienteDao.listarAtivos()
        } else {
            clienteDao.buscar(termo)
        }
    }

    override suspend fun salvarCliente(
        nome: String,
        cnpj: String,
        endereco: String,
        idExistente: String?
    ) {
        val agora = agoraMillis()
        val cliente = ClienteEntity(
            id = idExistente ?: gerarUuid(),
            nome = nome.trim(),
            cnpj = cnpj.filter { it.isDigit() },
            endereco = endereco.trim(),
            atualizadoEm = agora,
            deletadoEm = null,
            pendenteSync = true
        )
        clienteDao.salvar(cliente)
    }

    override suspend fun removerCliente(id: String) {
        clienteDao.removerLogicamente(id = id, agoraMillis = agoraMillis())
    }

    override fun listarProdutos(): Flow<List<ProdutoEntity>> {
        return produtoDao.listarAtivos()
    }

    override suspend fun salvarProduto(
        nome: String,
        valorUnitarioCentavos: Long,
        unidade: String,
        unidadesPorCaixa: Int,
        categoria: String,
        idExistente: String?
    ) {
        val agora = agoraMillis()
        val unidadeLimpa = unidade.trim().ifEmpty { "UN" }.uppercase()
        val qtdNaCaixa = if (unidadeLimpa == "CX" || unidadeLimpa == "FD") {
            unidadesPorCaixa.coerceAtLeast(1)
        } else {
            1
        }
        val produto = ProdutoEntity(
            id = idExistente ?: gerarUuid(),
            nome = nome.trim(),
            unidade = unidadeLimpa,
            unidadesPorCaixa = qtdNaCaixa,
            categoria = categoria.trim().ifEmpty { "Geral" },
            valorUnitarioCentavos = valorUnitarioCentavos,
            atualizadoEm = agora,
            deletadoEm = null,
            pendenteSync = true
        )
        produtoDao.salvar(produto)
    }

    override suspend fun removerProduto(id: String) {
        produtoDao.removerLogicamente(id = id, agoraMillis = agoraMillis())
    }

    override suspend fun finalizarPedido(
        clienteId: String,
        itens: List<ItemCarrinho>,
        observacao: String,
        criadoPorUid: String
    ): PedidoCompleto {
        val itensValidos = itens.filter { it.quantidade > 0 }
        require(itensValidos.isNotEmpty()) { "O pedido precisa ter pelo menos um item." }

        val agora = agoraMillis()
        val pedidoId = gerarUuid()

        val itensEntity = itensValidos.map { item ->
            ItemPedidoEntity(
                id = gerarUuid(),
                pedidoId = pedidoId,
                produtoId = item.produto.id,
                nomeProdutoNaVenda = item.produto.nome,
                unidadeNaVenda = item.produto.unidade,
                quantidade = item.quantidade,
                valorUnitarioCentavos = item.valorUnitarioCentavos,
                subtotalCentavos = item.subtotalCentavos
            )
        }

        val pedidoEntity = PedidoEntity(
            id = pedidoId,
            clienteId = clienteId,
            criadoPorUid = criadoPorUid,
            dataHoraMillis = agora,
            valorTotalCentavos = itensEntity.sumOf { it.subtotalCentavos },
            observacao = observacao.trim(),
            atualizadoEm = agora,
            deletadoEm = null,
            pendenteSync = true
        )

        pedidoDao.salvarPedidoCompleto(pedidoEntity, itensEntity)

        return requireNotNull(pedidoDao.buscarPedidoCompleto(pedidoId)) {
            "Não foi possível carregar o pedido salvo."
        }
    }

    override suspend fun atualizarPedido(
        pedidoOriginal: PedidoEntity,
        itens: List<ItemCarrinho>,
        observacao: String
    ): PedidoCompleto {
        val itensValidos = itens.filter { it.quantidade > 0 }
        require(itensValidos.isNotEmpty()) { "O pedido precisa ter pelo menos um item." }

        val agora = agoraMillis()
        val pedidoId = pedidoOriginal.id

        val itensEntity = itensValidos.map { item ->
            ItemPedidoEntity(
                id = gerarUuid(),
                pedidoId = pedidoId,
                produtoId = item.produto.id,
                nomeProdutoNaVenda = item.produto.nome,
                unidadeNaVenda = item.produto.unidade,
                quantidade = item.quantidade,
                valorUnitarioCentavos = item.valorUnitarioCentavos,
                subtotalCentavos = item.subtotalCentavos
            )
        }

        val pedidoAtualizado = pedidoOriginal.copy(
            valorTotalCentavos = itensEntity.sumOf { it.subtotalCentavos },
            observacao = observacao.trim(),
            atualizadoEm = agora,
            deletadoEm = null,
            pendenteSync = true
        )

        pedidoDao.atualizarPedidoCompleto(pedidoAtualizado, itensEntity)

        return requireNotNull(pedidoDao.buscarPedidoCompleto(pedidoId)) {
            "Não foi possível recarregar o pedido atualizado."
        }
    }

    override suspend fun removerPedido(id: String) {
        pedidoDao.removerLogicamente(id = id, agoraMillis = agoraMillis())
    }

    override fun listarPedidos(usuarioUid: String?): Flow<List<PedidoCompleto>> {
        return if (usuarioUid.isNullOrBlank()) {
            pedidoDao.listarPedidosCompletos()
        } else {
            pedidoDao.listarPedidosCompletosPorUsuario(usuarioUid)
        }
    }
}
package com.multipedidos.app.platform

import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.multipedidos.app.data.local.AppDatabase
import com.multipedidos.app.data.local.entity.ClienteEntity
import com.multipedidos.app.data.local.entity.ItemPedidoEntity
import com.multipedidos.app.data.local.entity.PedidoEntity
import com.multipedidos.app.data.local.entity.ProdutoEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val ADMIN_EMAIL = "eduardo_schwantz@hotmail.com"

class AndroidCloudSyncService(
    private val database: AppDatabase
) : CloudSyncService {

    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }
    private val firestore: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

    private val clienteDao = database.clienteDao()
    private val produtoDao = database.produtoDao()
    private val pedidoDao = database.pedidoDao()

    override fun usuarioAtual(): UsuarioLogado? {
        val user = auth.currentUser ?: return null
        val email = user.email.orEmpty()
        return UsuarioLogado(
            uid = user.uid,
            email = email,
            ehAdmin = email.trim().equals(ADMIN_EMAIL.trim(), ignoreCase = true)
        )
    }

    override suspend fun entrar(email: String, senha: String): Result<UsuarioLogado> {
        return runCatching {
            val emailLimpo = email.trim()
            auth.signInWithEmailAndPassword(emailLimpo, senha).esperar()
            requireNotNull(usuarioAtual()) { "Não foi possível carregar os dados do usuário." }
        }
    }

    override fun sair() {
        auth.signOut()
    }

    override suspend fun sincronizar(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val usuario = requireNotNull(usuarioAtual()) {
                "Faça login para sincronizar."
            }

            var enviados = 0
            var recebidos = 0

            // 1. ENVIAR PENDENTES (Push)
            if (usuario.ehAdmin) {
                val clientesPendentes = clienteDao.listarPendentesSync()
                for (c in clientesPendentes) {
                    val dados = hashMapOf<String, Any?>(
                        "id" to c.id,
                        "nome" to c.nome,
                        "cnpj" to c.cnpj,
                        "endereco" to c.endereco,
                        "atualizadoEm" to c.atualizadoEm,
                        "deletadoEm" to c.deletadoEm
                    )
                    firestore.collection("clientes").document(c.id)
                        .set(dados, SetOptions.merge())
                        .esperarConclusao()
                    clienteDao.marcarSincronizado(c.id, c.atualizadoEm)
                    enviados++
                }

                val produtosPendentes = produtoDao.listarPendentesSync()
                for (p in produtosPendentes) {
                    val dados = hashMapOf<String, Any?>(
                        "id" to p.id,
                        "nome" to p.nome,
                        "unidade" to p.unidade,
                        "unidadesPorCaixa" to p.unidadesPorCaixa,
                        "categoria" to p.categoria,
                        "valorUnitarioCentavos" to p.valorUnitarioCentavos,
                        "atualizadoEm" to p.atualizadoEm,
                        "deletadoEm" to p.deletadoEm
                    )
                    firestore.collection("produtos").document(p.id)
                        .set(dados, SetOptions.merge())
                        .esperarConclusao()
                    produtoDao.marcarSincronizado(p.id, p.atualizadoEm)
                    enviados++
                }
            }

            val pedidosPendentes = pedidoDao.listarPendentesSync().filter { completo ->
                val dono = completo.pedido.criadoPorUid
                usuario.ehAdmin || dono == usuario.uid || dono.isBlank()
            }
            for (completo in pedidosPendentes) {
                val p = completo.pedido
                val donoUid = p.criadoPorUid.ifBlank { usuario.uid }
                val itensMapa = completo.itens.map { item ->
                    hashMapOf<String, Any?>(
                        "id" to item.id,
                        "produtoId" to item.produtoId,
                        "nomeProdutoNaVenda" to item.nomeProdutoNaVenda,
                        "unidadeNaVenda" to item.unidadeNaVenda,
                        "quantidade" to item.quantidade,
                        "valorUnitarioCentavos" to item.valorUnitarioCentavos,
                        "subtotalCentavos" to item.subtotalCentavos
                    )
                }
                val dados = hashMapOf<String, Any?>(
                    "id" to p.id,
                    "clienteId" to p.clienteId,
                    "criadoPorUid" to donoUid,
                    "dataHoraMillis" to p.dataHoraMillis,
                    "valorTotalCentavos" to p.valorTotalCentavos,
                    "observacao" to p.observacao,
                    "atualizadoEm" to p.atualizadoEm,
                    "deletadoEm" to p.deletadoEm,
                    "itens" to itensMapa
                )
                firestore.collection("pedidos").document(p.id)
                    .set(dados, SetOptions.merge())
                    .esperarConclusao()
                pedidoDao.marcarSincronizado(p.id, p.atualizadoEm, donoUid)
                enviados++
            }

            // 2. BAIXAR DA NUVEM (Pull) — Clientes e Produtos primeiro (chaves estrangeiras)
            val snapClientes = firestore.collection("clientes").get().esperar()
            for (doc in snapClientes.documents) {
                val id = doc.getString("id") ?: doc.id
                val atualizadoEm = doc.getLong("atualizadoEm") ?: 0L
                val local = clienteDao.buscarPorId(id)
                if (local == null || (!local.pendenteSync && atualizadoEm >= local.atualizadoEm) || atualizadoEm > local.atualizadoEm) {
                    val entidade = ClienteEntity(
                        id = id,
                        nome = doc.getString("nome").orEmpty(),
                        cnpj = doc.getString("cnpj").orEmpty(),
                        endereco = doc.getString("endereco").orEmpty(),
                        atualizadoEm = atualizadoEm,
                        deletadoEm = doc.getLong("deletadoEm"),
                        pendenteSync = false
                    )
                    clienteDao.salvar(entidade)
                    recebidos++
                }
            }

            val snapProdutos = firestore.collection("produtos").get().esperar()
            for (doc in snapProdutos.documents) {
                val id = doc.getString("id") ?: doc.id
                val atualizadoEm = doc.getLong("atualizadoEm") ?: 0L
                val local = produtoDao.buscarPorId(id)
                if (local == null || (!local.pendenteSync && atualizadoEm >= local.atualizadoEm) || atualizadoEm > local.atualizadoEm) {
                    val entidade = ProdutoEntity(
                        id = id,
                        nome = doc.getString("nome").orEmpty(),
                        unidade = doc.getString("unidade") ?: "UN",
                        unidadesPorCaixa = doc.getLong("unidadesPorCaixa")?.toInt() ?: 1,
                        categoria = doc.getString("categoria") ?: "Geral",
                        valorUnitarioCentavos = doc.getLong("valorUnitarioCentavos") ?: 0L,
                        atualizadoEm = atualizadoEm,
                        deletadoEm = doc.getLong("deletadoEm"),
                        pendenteSync = false
                    )
                    produtoDao.salvar(entidade)
                    recebidos++
                }
            }

            val queryPedidos = if (usuario.ehAdmin) {
                firestore.collection("pedidos")
            } else {
                firestore.collection("pedidos").whereEqualTo("criadoPorUid", usuario.uid)
            }
            val snapPedidos = queryPedidos.get().esperar()
            for (doc in snapPedidos.documents) {
                val id = doc.getString("id") ?: doc.id
                val atualizadoEm = doc.getLong("atualizadoEm") ?: 0L
                val local = pedidoDao.buscarPedidoPorId(id)
                if (local == null || (!local.pendenteSync && atualizadoEm >= local.atualizadoEm) || atualizadoEm > local.atualizadoEm) {
                    val pedidoEntity = PedidoEntity(
                        id = id,
                        clienteId = doc.getString("clienteId").orEmpty(),
                        criadoPorUid = doc.getString("criadoPorUid").orEmpty(),
                        dataHoraMillis = doc.getLong("dataHoraMillis") ?: 0L,
                        valorTotalCentavos = doc.getLong("valorTotalCentavos") ?: 0L,
                        observacao = doc.getString("observacao").orEmpty(),
                        atualizadoEm = atualizadoEm,
                        deletadoEm = doc.getLong("deletadoEm"),
                        pendenteSync = false
                    )

                    val listaBruta = doc.get("itens") as? List<*> ?: emptyList<Any>()
                    val itensEntity = listaBruta.mapNotNull { itemObj ->
                        val mapa = itemObj as? Map<*, *> ?: return@mapNotNull null
                        ItemPedidoEntity(
                            id = mapa["id"] as? String ?: return@mapNotNull null,
                            pedidoId = id,
                            produtoId = mapa["produtoId"] as? String ?: return@mapNotNull null,
                            nomeProdutoNaVenda = mapa["nomeProdutoNaVenda"] as? String ?: "",
                            unidadeNaVenda = mapa["unidadeNaVenda"] as? String ?: "UN",
                            quantidade = (mapa["quantidade"] as? Number)?.toInt() ?: 0,
                            valorUnitarioCentavos = (mapa["valorUnitarioCentavos"] as? Number)?.toLong() ?: 0L,
                            subtotalCentavos = (mapa["subtotalCentavos"] as? Number)?.toLong() ?: 0L
                        )
                    }

                    pedidoDao.atualizarPedidoCompleto(pedidoEntity, itensEntity)
                    recebidos++
                }
            }

            "Sincronizado! ($enviados enviado(s), $recebidos atualizado(s))"
        }
    }
}

private suspend fun <T> Task<T>.esperar(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { result ->
        if (cont.isActive) cont.resume(result)
    }
    addOnFailureListener { e ->
        if (cont.isActive) cont.resumeWithException(e)
    }
}

private suspend fun Task<Void>.esperarConclusao(): Unit = suspendCancellableCoroutine { cont ->
    addOnSuccessListener {
        if (cont.isActive) cont.resume(Unit)
    }
    addOnFailureListener { e ->
        if (cont.isActive) cont.resumeWithException(e)
    }
}
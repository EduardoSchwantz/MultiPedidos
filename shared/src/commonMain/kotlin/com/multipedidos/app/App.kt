package com.multipedidos.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.multipedidos.app.data.local.entity.ClienteEntity
import com.multipedidos.app.data.local.entity.PedidoCompleto
import com.multipedidos.app.data.repository.MultiPedidosRepository
import com.multipedidos.app.platform.CloudSyncService
import com.multipedidos.app.platform.NotaPedidoPdfService
import com.multipedidos.app.platform.UsuarioLogado
import com.multipedidos.app.ui.ClientesScreen
import com.multipedidos.app.ui.HistoricoPedidosScreen
import com.multipedidos.app.ui.LoginScreen
import com.multipedidos.app.ui.MontarPedidoScreen
import com.multipedidos.app.ui.ProdutosScreen
import kotlinx.coroutines.launch

private enum class AbaPrincipal(val titulo: String) {
    CLIENTES("Clientes"),
    PRODUTOS("Produtos"),
    PEDIDOS("Pedidos")
}

@Composable
fun App(
    repository: MultiPedidosRepository,
    pdfService: NotaPedidoPdfService,
    cloudSyncService: CloudSyncService
) {
    MaterialTheme {
        val snackbarHostState = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()

        var usuarioLogado: UsuarioLogado? by remember {
            mutableStateOf(cloudSyncService.usuarioAtual())
        }
        var sincronizando by remember { mutableStateOf(false) }
        var abaAtual by remember { mutableStateOf(AbaPrincipal.CLIENTES) }
        var clienteSelecionado: ClienteEntity? by remember { mutableStateOf(null) }
        var pedidoEmEdicao: PedidoCompleto? by remember { mutableStateOf(null) }

        fun dispararSync(mostrarFeedback: Boolean) {
            if (sincronizando || usuarioLogado == null) return
            scope.launch {
                sincronizando = true
                val resultado = cloudSyncService.sincronizar()
                sincronizando = false
                if (mostrarFeedback) {
                    val texto = resultado.getOrElse { erro ->
                        "Sem conexão ou erro ao sincronizar: ${erro.message}"
                    }
                    snackbarHostState.showSnackbar(texto)
                }
            }
        }

        val usuario = usuarioLogado

        LaunchedEffect(usuario?.uid) {
            if (usuario != null) {
                sincronizando = true
                cloudSyncService.sincronizar()
                sincronizando = false
            }
        }

        if (usuario == null) {
            LoginScreen(
                cloudSyncService = cloudSyncService,
                onLoginSucesso = { logado ->
                    abaAtual = AbaPrincipal.CLIENTES
                    clienteSelecionado = null
                    pedidoEmEdicao = null
                    usuarioLogado = logado
                }
            )
            return@MaterialTheme
        }

        val aoSair: () -> Unit = {
            cloudSyncService.sair()
            clienteSelecionado = null
            pedidoEmEdicao = null
            abaAtual = AbaPrincipal.CLIENTES
            usuarioLogado = null
        }

        val pedidoParaEditar = pedidoEmEdicao
        val clienteParaPedido = pedidoParaEditar?.cliente ?: clienteSelecionado

        if (clienteParaPedido != null) {
            MontarPedidoScreen(
                cliente = clienteParaPedido,
                usuarioUid = usuario.uid,
                repository = repository,
                pdfService = pdfService,
                pedidoParaEditar = pedidoParaEditar,
                onVoltar = {
                    clienteSelecionado = null
                    pedidoEmEdicao = null
                },
                onPedidoEmitido = { mensagem ->
                    clienteSelecionado = null
                    pedidoEmEdicao = null
                    abaAtual = AbaPrincipal.PEDIDOS
                    scope.launch { snackbarHostState.showSnackbar(mensagem) }
                    dispararSync(mostrarFeedback = false)
                },
                onPedidoExcluido = { mensagem ->
                    clienteSelecionado = null
                    pedidoEmEdicao = null
                    abaAtual = AbaPrincipal.PEDIDOS
                    scope.launch { snackbarHostState.showSnackbar(mensagem) }
                    dispararSync(mostrarFeedback = false)
                }
            )
        } else {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    NavigationBar {
                        AbaPrincipal.entries.forEach { aba ->
                            NavigationBarItem(
                                selected = abaAtual == aba,
                                onClick = { abaAtual = aba },
                                icon = { Text(aba.titulo.take(1)) },
                                label = { Text(aba.titulo) }
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    when (abaAtual) {
                        AbaPrincipal.CLIENTES -> ClientesScreen(
                            repository = repository,
                            ehAdmin = usuario.ehAdmin,
                            sincronizando = sincronizando,
                            onSincronizar = { dispararSync(mostrarFeedback = true) },
                            onSair = aoSair,
                            onDadosAlterados = { dispararSync(mostrarFeedback = false) },
                            onSelecionarCliente = { cliente ->
                                pedidoEmEdicao = null
                                clienteSelecionado = cliente
                            }
                        )
                        AbaPrincipal.PRODUTOS -> ProdutosScreen(
                            repository = repository,
                            ehAdmin = usuario.ehAdmin,
                            sincronizando = sincronizando,
                            onSincronizar = { dispararSync(mostrarFeedback = true) },
                            onSair = aoSair,
                            onDadosAlterados = { dispararSync(mostrarFeedback = false) }
                        )
                        AbaPrincipal.PEDIDOS -> HistoricoPedidosScreen(
                            repository = repository,
                            pdfService = pdfService,
                            usuario = usuario,
                            sincronizando = sincronizando,
                            onSincronizar = { dispararSync(mostrarFeedback = true) },
                            onSair = aoSair,
                            onEditarPedido = { pedido ->
                                clienteSelecionado = null
                                pedidoEmEdicao = pedido
                            },
                            onMensagem = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            }
                        )
                    }
                }
            }
        }
    }
}
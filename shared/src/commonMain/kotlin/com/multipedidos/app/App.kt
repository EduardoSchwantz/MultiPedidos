package com.multipedidos.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.multipedidos.app.data.local.entity.ClienteEntity
import com.multipedidos.app.data.local.entity.PedidoCompleto
import com.multipedidos.app.data.repository.MultiPedidosRepository
import com.multipedidos.app.platform.AppUpdateService
import com.multipedidos.app.platform.AtualizacaoDisponivel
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
    cloudSyncService: CloudSyncService,
    appUpdateService: AppUpdateService
) {
    MaterialTheme {
        val snackbarHostState = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()

        var usuarioLogado: UsuarioLogado? by remember {
            mutableStateOf(cloudSyncService.usuarioAtual())
        }
        var atualizacaoDisponivel: AtualizacaoDisponivel? by remember { mutableStateOf(null) }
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

        LaunchedEffect(Unit) {
            atualizacaoDisponivel = appUpdateService.verificarAtualizacao()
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
        } else {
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

        val update = atualizacaoDisponivel
        if (update != null) {
            AlertDialog(
                onDismissRequest = {
                    if (!update.obrigatoria) {
                        atualizacaoDisponivel = null
                    }
                },
                title = { Text("Atualização Disponível (${update.versaoNome})") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Há uma nova versão do MultiPedidos pronta para instalar.",
                            fontWeight = FontWeight.Medium
                        )
                        if (update.novidades.isNotBlank()) {
                            Text(
                                text = "Novidades:\n${update.novidades}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val resultado = appUpdateService.abrirLinkAtualizacao(update.urlDownload)
                            if (resultado.isFailure) {
                                scope.launch {
                                    snackbarHostState.showSnackbar("Não foi possível abrir o link de download.")
                                }
                            } else if (!update.obrigatoria) {
                                atualizacaoDisponivel = null
                            }
                        }
                    ) {
                        Text("Atualizar agora")
                    }
                },
                dismissButton = if (!update.obrigatoria) {
                    {
                        TextButton(onClick = { atualizacaoDisponivel = null }) {
                            Text("Depois")
                        }
                    }
                } else {
                    null
                }
            )
        }
    }
}
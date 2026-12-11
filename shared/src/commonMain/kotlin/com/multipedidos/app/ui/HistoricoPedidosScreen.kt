package com.multipedidos.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.multipedidos.app.data.local.entity.PedidoCompleto
import com.multipedidos.app.data.repository.MultiPedidosRepository
import com.multipedidos.app.platform.NotaPedidoPdfService
import com.multipedidos.app.platform.UsuarioLogado
import com.multipedidos.app.util.formatarDataHora
import com.multipedidos.app.util.formatarReais
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoricoPedidosScreen(
    repository: MultiPedidosRepository,
    pdfService: NotaPedidoPdfService,
    usuario: UsuarioLogado,
    sincronizando: Boolean,
    onSincronizar: () -> Unit,
    onSair: () -> Unit,
    onEditarPedido: (PedidoCompleto) -> Unit,
    onMensagem: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val pedidos by remember(usuario.uid, usuario.ehAdmin) {
        repository.listarPedidos(if (usuario.ehAdmin) null else usuario.uid)
    }.collectAsState(initial = emptyList())

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(if (usuario.ehAdmin) "Pedidos (Admin)" else "Meus Pedidos")
                },
                actions = {
                    TextButton(enabled = !sincronizando, onClick = onSincronizar) {
                        Text(if (sincronizando) "Sync..." else "Sync")
                    }
                    TextButton(onClick = onSair) {
                        Text("Sair")
                    }
                }
            )
        }
    ) { innerPadding ->
        if (pedidos.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Nenhum pedido emitido ainda.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp)
            ) {
                items(pedidos, key = { it.pedido.id }) { pedidoCompleto ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = pedidoCompleto.cliente.nome,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = pedidoCompleto.pedido.valorTotalCentavos.formatarReais(),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Nº ${pedidoCompleto.pedido.id.take(8).uppercase()} • ${
                                    formatarDataHora(pedidoCompleto.pedido.dataHoraMillis)
                                }",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${pedidoCompleto.itens.size} produto(s) • ${
                                    pedidoCompleto.itens.sumOf { it.quantidade }
                                } unidade(s)",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                OutlinedButton(
                                    onClick = { onEditarPedido(pedidoCompleto) }
                                ) {
                                    Text("Editar")
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        scope.launch {
                                            val result = pdfService.gerarECompartilhar(pedidoCompleto)
                                            if (result.isFailure) {
                                                onMensagem("Erro ao gerar PDF: ${result.exceptionOrNull()?.message}")
                                            }
                                        }
                                    }
                                ) {
                                    Text("Compartilhar PDF")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
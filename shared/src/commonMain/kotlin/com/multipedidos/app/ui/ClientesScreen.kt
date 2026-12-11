package com.multipedidos.app.ui

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.multipedidos.app.data.local.entity.ClienteEntity
import com.multipedidos.app.data.repository.MultiPedidosRepository
import com.multipedidos.app.util.formatarCnpj
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientesScreen(
    repository: MultiPedidosRepository,
    ehAdmin: Boolean,
    sincronizando: Boolean,
    onSincronizar: () -> Unit,
    onSair: () -> Unit,
    onDadosAlterados: () -> Unit,
    onSelecionarCliente: (ClienteEntity) -> Unit
) {
    val scope = rememberCoroutineScope()
    var busca by remember { mutableStateOf("") }
    val clientes by remember(busca) {
        repository.listarClientes(busca)
    }.collectAsState(initial = emptyList())

    var exibirDialogoCadastro by remember { mutableStateOf(false) }
    var clienteEmEdicao: ClienteEntity? by remember { mutableStateOf(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (ehAdmin) "Clientes (Admin)" else "Clientes") },
                actions = {
                    TextButton(enabled = !sincronizando, onClick = onSincronizar) {
                        Text(if (sincronizando) "Sync..." else "Sync")
                    }
                    TextButton(onClick = onSair) {
                        Text("Sair")
                    }
                }
            )
        },
        floatingActionButton = {
            if (ehAdmin) {
                FloatingActionButton(
                    onClick = {
                        clienteEmEdicao = null
                        exibirDialogoCadastro = true
                    }
                ) {
                    Text("+ Novo", modifier = Modifier.padding(horizontal = 16.dp))
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            OutlinedTextField(
                value = busca,
                onValueChange = { busca = it },
                label = { Text("Buscar por nome ou CNPJ") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (clientes.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = when {
                            busca.isNotBlank() -> "Nenhum cliente encontrado para \"$busca\"."
                            ehAdmin -> "Nenhum cliente cadastrado.\nToque em \"+ Novo\" para começar."
                            else -> "Nenhum cliente disponível.\nToque em \"Sync\" para baixar a lista."
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else {
                Text(
                    text = "Toque em um cliente para iniciar um pedido:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 88.dp)
                ) {
                    items(clientes, key = { it.id }) { cliente ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelecionarCliente(cliente) }
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = cliente.nome,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "CNPJ: ${cliente.cnpj.formatarCnpj()}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = cliente.endereco,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    if (ehAdmin) {
                                        TextButton(
                                            onClick = {
                                                clienteEmEdicao = cliente
                                                exibirDialogoCadastro = true
                                            }
                                        ) {
                                            Text("Editar")
                                        }
                                        TextButton(
                                            onClick = {
                                                scope.launch {
                                                    repository.removerCliente(cliente.id)
                                                    onDadosAlterados()
                                                }
                                            }
                                        ) {
                                            Text(
                                                text = "Excluir",
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                    Button(onClick = { onSelecionarCliente(cliente) }) {
                                        Text("Novo Pedido")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (ehAdmin && exibirDialogoCadastro) {
        ClienteFormDialog(
            clienteInicial = clienteEmEdicao,
            onDismiss = { exibirDialogoCadastro = false },
            onSalvar = { nome, cnpj, endereco ->
                scope.launch {
                    repository.salvarCliente(
                        nome = nome,
                        cnpj = cnpj,
                        endereco = endereco,
                        idExistente = clienteEmEdicao?.id
                    )
                    exibirDialogoCadastro = false
                    onDadosAlterados()
                }
            }
        )
    }
}

@Composable
private fun ClienteFormDialog(
    clienteInicial: ClienteEntity?,
    onDismiss: () -> Unit,
    onSalvar: (nome: String, cnpj: String, endereco: String) -> Unit
) {
    var nome by remember { mutableStateOf(clienteInicial?.nome ?: "") }
    var cnpj by remember { mutableStateOf(clienteInicial?.cnpj ?: "") }
    var endereco by remember { mutableStateOf(clienteInicial?.endereco ?: "") }
    var erro: String? by remember { mutableStateOf(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (clienteInicial == null) "Novo Cliente" else "Editar Cliente")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = nome,
                    onValueChange = { nome = it; erro = null },
                    label = { Text("Nome / Razão Social") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = cnpj,
                    onValueChange = { cnpj = it; erro = null },
                    label = { Text("CNPJ (somente números ou formatado)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = endereco,
                    onValueChange = { endereco = it; erro = null },
                    label = { Text("Endereço completo") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                if (erro != null) {
                    Text(
                        text = erro!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val digitosCnpj = cnpj.filter { it.isDigit() }
                    when {
                        nome.isBlank() -> erro = "Informe o nome do cliente."
                        digitosCnpj.length != 14 -> erro = "O CNPJ precisa ter 14 dígitos."
                        endereco.isBlank() -> erro = "Informe o endereço."
                        else -> onSalvar(nome, cnpj, endereco)
                    }
                }
            ) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
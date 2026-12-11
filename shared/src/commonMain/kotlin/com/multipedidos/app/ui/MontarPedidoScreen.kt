package com.multipedidos.app.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.multipedidos.app.data.local.entity.ClienteEntity
import com.multipedidos.app.data.local.entity.PedidoCompleto
import com.multipedidos.app.data.local.entity.ProdutoEntity
import com.multipedidos.app.data.repository.ItemCarrinho
import com.multipedidos.app.data.repository.MultiPedidosRepository
import com.multipedidos.app.platform.NotaPedidoPdfService
import com.multipedidos.app.util.formatarCnpj
import com.multipedidos.app.util.formatarReais
import com.multipedidos.app.util.paraCentavosOuNull
import kotlinx.coroutines.launch
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MontarPedidoScreen(
    cliente: ClienteEntity,
    usuarioUid: String,
    repository: MultiPedidosRepository,
    pdfService: NotaPedidoPdfService,
    pedidoParaEditar: PedidoCompleto? = null,
    onVoltar: () -> Unit,
    onPedidoEmitido: (String) -> Unit,
    onPedidoExcluido: (String) -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val produtos by remember { repository.listarProdutos() }
        .collectAsState(initial = emptyList())

    val ehEdicao = pedidoParaEditar != null
    val chaveTela = pedidoParaEditar?.pedido?.id ?: cliente.id

    val mapaInicial: Map<String, Int> = remember(chaveTela) {
        pedidoParaEditar?.itens?.associate { it.produtoId to it.quantidade } ?: emptyMap()
    }
    val mapaPrecosInicial: Map<String, Long> = remember(chaveTela) {
        pedidoParaEditar?.itens?.associate { it.produtoId to it.valorUnitarioCentavos } ?: emptyMap()
    }

    var buscaProduto by remember { mutableStateOf("") }
    var categoriaSelecionada: String? by remember { mutableStateOf(null) }
    var quantidades by remember(chaveTela) { mutableStateOf(mapaInicial) }
    var precosPersonalizados by remember(chaveTela) { mutableStateOf(mapaPrecosInicial) }
    var produtoEditandoPreco: ProdutoEntity? by remember { mutableStateOf(null) }
    var observacao by remember(chaveTela) {
        mutableStateOf(pedidoParaEditar?.pedido?.observacao ?: "")
    }
    var exibirResumo by remember { mutableStateOf(false) }
    var exibirConfirmacaoExclusao by remember { mutableStateOf(false) }
    var compartilharPdfAoSalvar by remember(chaveTela) { mutableStateOf(true) }
    var salvando by remember { mutableStateOf(false) }

    val categoriasExistentes = remember(produtos) {
        produtos
            .map { it.categoria.trim().ifEmpty { "Geral" } }
            .distinct()
            .sorted()
    }

    val produtosFiltrados = remember(produtos, buscaProduto, categoriaSelecionada) {
        val termo = buscaProduto.trim()
        produtos.filter { produto ->
            val bateCategoria = categoriaSelecionada == null ||
                    produto.categoria.equals(categoriaSelecionada, ignoreCase = true)
            val bateBusca = termo.isEmpty() ||
                    produto.nome.contains(termo, ignoreCase = true) ||
                    produto.categoria.contains(termo, ignoreCase = true)
            bateCategoria && bateBusca
        }
    }

    val itensCarrinho = remember(produtos, quantidades, precosPersonalizados) {
        produtos.mapNotNull { produto ->
            val qtd = quantidades[produto.id] ?: 0
            if (qtd > 0) {
                val precoEfetivo = precosPersonalizados[produto.id] ?: produto.valorUnitarioCentavos
                ItemCarrinho(
                    produto = produto,
                    quantidade = qtd,
                    valorUnitarioCentavos = precoEfetivo
                )
            } else {
                null
            }
        }
    }

    val totalCentavos = itensCarrinho.sumOf { it.subtotalCentavos }
    val totalUnidades = itensCarrinho.sumOf { it.quantidade }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (ehEdicao) {
                            "Editar Nº ${pedidoParaEditar!!.pedido.id.take(8).uppercase()}"
                        } else {
                            "Novo Pedido"
                        }
                    )
                },
                navigationIcon = {
                    TextButton(onClick = onVoltar) {
                        Text("← Voltar")
                    }
                },
                actions = {
                    if (ehEdicao) {
                        TextButton(
                            enabled = !salvando,
                            onClick = { exibirConfirmacaoExclusao = true }
                        ) {
                            Text(
                                text = "Excluir",
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            Surface(tonalElevation = 6.dp, shadowElevation = 8.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "$totalUnidades item(ns) selecionado(s)",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "Total: ${totalCentavos.formatarReais()}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Button(
                        enabled = itensCarrinho.isNotEmpty() && !salvando,
                        onClick = { exibirResumo = true }
                    ) {
                        Text(if (ehEdicao) "Salvar" else "Finalizar")
                    }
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
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = cliente.nome,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "CNPJ: ${cliente.cnpj.formatarCnpj()}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = cliente.endereco,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = buscaProduto,
                onValueChange = { buscaProduto = it },
                label = { Text("Filtrar produtos") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (categoriasExistentes.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item {
                        FilterChip(
                            selected = categoriaSelecionada == null,
                            onClick = { categoriaSelecionada = null },
                            label = { Text("Todos") }
                        )
                    }
                    items(categoriasExistentes) { cat ->
                        FilterChip(
                            selected = categoriaSelecionada == cat,
                            onClick = {
                                categoriaSelecionada = if (categoriaSelecionada == cat) null else cat
                            },
                            label = { Text(cat) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (produtos.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Cadastre produtos na aba \"Produtos\" antes de montar o pedido.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else if (produtosFiltrados.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Nenhum produto encontrado neste filtro.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .imePadding(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(produtosFiltrados, key = { it.id }) { produto ->
                        val qtd = quantidades[produto.id] ?: 0
                        val precoEfetivo = precosPersonalizados[produto.id] ?: produto.valorUnitarioCentavos
                        val precoAlterado = precoEfetivo != produto.valorUnitarioCentavos
                        val subtotal = precoEfetivo * qtd
                        val textoQuantidade = if (qtd == 0) "" else qtd.toString()
                        val valorUnidadeCaixaEfetivo = if (produto.unidadesPorCaixa > 1) {
                            (precoEfetivo.toDouble() / produto.unidadesPorCaixa).roundToLong()
                        } else {
                            precoEfetivo
                        }

                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp)
                                ) {
                                    Text(
                                        text = produto.nome,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier
                                            .padding(top = 2.dp)
                                            .clickable { produtoEditandoPreco = produto }
                                    ) {
                                        Text(
                                            text = "${precoEfetivo.formatarReais()} / ${produto.unidade}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = if (precoAlterado) FontWeight.Bold else FontWeight.Normal,
                                            color = if (precoAlterado) {
                                                MaterialTheme.colorScheme.tertiary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                        Text(
                                            text = if (precoAlterado) "• Editar preço (alterado)" else "• Alterar preço",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Text(
                                        text = produto.categoria,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (produto.unidadesPorCaixa > 1) {
                                        Text(
                                            text = "${produto.unidadesPorCaixa} un • ${valorUnidadeCaixaEfetivo.formatarReais()}/un",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                    if (qtd > 0) {
                                        Text(
                                            text = "Subtotal: ${subtotal.formatarReais()}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedButton(
                                        enabled = qtd > 0,
                                        modifier = Modifier.size(38.dp),
                                        contentPadding = PaddingValues(0.dp),
                                        onClick = {
                                            quantidades = quantidades.toMutableMap().apply {
                                                if (qtd <= 1) remove(produto.id) else put(produto.id, qtd - 1)
                                            }
                                        }
                                    ) {
                                        Text("−", fontSize = 18.sp)
                                    }

                                    Spacer(modifier = Modifier.width(6.dp))

                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(
                                            width = if (qtd > 0) 1.5.dp else 1.dp,
                                            color = if (qtd > 0) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.outline
                                        ),
                                        modifier = Modifier
                                            .width(58.dp)
                                            .height(38.dp)
                                    ) {
                                        BasicTextField(
                                            value = textoQuantidade,
                                            onValueChange = { novoTexto ->
                                                val apenasDigitos = novoTexto.filter { it.isDigit() }.take(6)
                                                val novoValor = apenasDigitos.toIntOrNull() ?: 0
                                                quantidades = quantidades.toMutableMap().apply {
                                                    if (novoValor <= 0) remove(produto.id)
                                                    else put(produto.id, novoValor)
                                                }
                                            },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            textStyle = TextStyle(
                                                color = MaterialTheme.colorScheme.onSurface,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                textAlign = TextAlign.Center
                                            ),
                                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                            modifier = Modifier.fillMaxSize(),
                                            decorationBox = { innerTextField ->
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .padding(horizontal = 4.dp)
                                                ) {
                                                    if (textoQuantidade.isEmpty()) {
                                                        Text(
                                                            text = "0",
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            fontSize = 15.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                    innerTextField()
                                                }
                                            }
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(6.dp))

                                    Button(
                                        modifier = Modifier.size(38.dp),
                                        contentPadding = PaddingValues(0.dp),
                                        onClick = {
                                            quantidades = quantidades.toMutableMap().apply {
                                                put(produto.id, qtd + 1)
                                            }
                                        }
                                    ) {
                                        Text("+", fontSize = 18.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val produtoPrecoAlvo = produtoEditandoPreco
    if (produtoPrecoAlvo != null) {
        val precoAtualNoPedido = precosPersonalizados[produtoPrecoAlvo.id]
            ?: produtoPrecoAlvo.valorUnitarioCentavos

        EditarPrecoPedidoDialog(
            produto = produtoPrecoAlvo,
            precoAtualCentavos = precoAtualNoPedido,
            onDismiss = { produtoEditandoPreco = null },
            onAplicar = { novoPrecoCentavos ->
                precosPersonalizados = precosPersonalizados.toMutableMap().apply {
                    if (novoPrecoCentavos == produtoPrecoAlvo.valorUnitarioCentavos) {
                        remove(produtoPrecoAlvo.id)
                    } else {
                        put(produtoPrecoAlvo.id, novoPrecoCentavos)
                    }
                }
                produtoEditandoPreco = null
            }
        )
    }

    if (exibirResumo) {
        AlertDialog(
            onDismissRequest = { if (!salvando) exibirResumo = false },
            title = {
                Text(if (ehEdicao) "Confirmar Alterações" else "Confirmar Pedido")
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Cliente: ${cliente.nome}",
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "CNPJ: ${cliente.cnpj.formatarCnpj()}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                    itensCarrinho.forEach { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "${item.quantidade} ${item.produto.unidade} x ${item.produto.nome}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = "Unit.: ${item.valorUnitarioCentavos.formatarReais()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = item.subtotalCentavos.formatarReais(),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text(
                        text = "Total: ${totalCentavos.formatarReais()}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = observacao,
                        onValueChange = { observacao = it },
                        label = { Text("Observações (opcional)") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (ehEdicao) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = compartilharPdfAoSalvar,
                                onCheckedChange = { compartilharPdfAoSalvar = it }
                            )
                            Text(
                                text = "Gerar e compartilhar PDF atualizado",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !salvando,
                    onClick = {
                        salvando = true
                        scope.launch {
                            val pedidoSalvo = if (pedidoParaEditar != null) {
                                repository.atualizarPedido(
                                    pedidoOriginal = pedidoParaEditar.pedido,
                                    itens = itensCarrinho,
                                    observacao = observacao
                                )
                            } else {
                                repository.finalizarPedido(
                                    clienteId = cliente.id,
                                    itens = itensCarrinho,
                                    observacao = observacao,
                                    criadoPorUid = usuarioUid
                                )
                            }

                            val deveGerarPdf = !ehEdicao || compartilharPdfAoSalvar
                            val mensagem = if (deveGerarPdf) {
                                val resultadoPdf = pdfService.gerarECompartilhar(pedidoSalvo)
                                if (resultadoPdf.isSuccess) {
                                    if (ehEdicao) "Pedido atualizado e PDF gerado!" else "Pedido salvo e PDF gerado!"
                                } else {
                                    "Pedido salvo, mas houve erro ao gerar o PDF: ${resultadoPdf.exceptionOrNull()?.message}"
                                }
                            } else {
                                "Pedido atualizado com sucesso!"
                            }

                            salvando = false
                            exibirResumo = false
                            onPedidoEmitido(mensagem)
                        }
                    }
                ) {
                    val rotuloBotao = when {
                        salvando -> "Salvando..."
                        ehEdicao && !compartilharPdfAoSalvar -> "Salvar Alterações"
                        else -> "Salvar e Gerar PDF"
                    }
                    Text(rotuloBotao)
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !salvando,
                    onClick = { exibirResumo = false }
                ) {
                    Text("Voltar")
                }
            }
        )
    }

    if (exibirConfirmacaoExclusao && pedidoParaEditar != null) {
        AlertDialog(
            onDismissRequest = { if (!salvando) exibirConfirmacaoExclusao = false },
            title = { Text("Excluir Pedido?") },
            text = {
                Text(
                    "Deseja realmente excluir o pedido Nº ${
                        pedidoParaEditar.pedido.id.take(8).uppercase()
                    } de ${cliente.nome}?"
                )
            },
            confirmButton = {
                Button(
                    enabled = !salvando,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    ),
                    onClick = {
                        salvando = true
                        scope.launch {
                            repository.removerPedido(pedidoParaEditar.pedido.id)
                            salvando = false
                            exibirConfirmacaoExclusao = false
                            onPedidoExcluido("Pedido excluído com sucesso.")
                        }
                    }
                ) {
                    Text(if (salvando) "Excluindo..." else "Excluir")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !salvando,
                    onClick = { exibirConfirmacaoExclusao = false }
                ) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun EditarPrecoPedidoDialog(
    produto: ProdutoEntity,
    precoAtualCentavos: Long,
    onDismiss: () -> Unit,
    onAplicar: (Long) -> Unit
) {
    val textoInicial = remember(produto.id, precoAtualCentavos) {
        val reais = precoAtualCentavos / 100
        val centavos = (precoAtualCentavos % 100).toString().padStart(2, '0')
        "$reais,$centavos"
    }

    var precoTexto by remember(produto.id, precoAtualCentavos) { mutableStateOf(textoInicial) }
    var erro: String? by remember { mutableStateOf(null) }

    val centavosDigitados = precoTexto.paraCentavosOuNull()
    val valorUnitarioCaixa: Long? = if (
        produto.unidadesPorCaixa > 1 && centavosDigitados != null && centavosDigitados > 0L
    ) {
        (centavosDigitados.toDouble() / produto.unidadesPorCaixa).roundToLong()
    } else {
        null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Alterar valor neste pedido") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = produto.nome,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Preço padrão do catálogo: ${produto.valorUnitarioCentavos.formatarReais()} / ${produto.unidade}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = precoTexto,
                    onValueChange = { precoTexto = it; erro = null },
                    label = { Text("Novo valor por ${produto.unidade} (ex: 129,90)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )

                if (valorUnitarioCaixa != null) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        )
                    ) {
                        Text(
                            text = "Fica ${valorUnitarioCaixa.formatarReais()} / un (${produto.unidadesPorCaixa} un)",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (precoAtualCentavos != produto.valorUnitarioCentavos) {
                    TextButton(
                        onClick = { onAplicar(produto.valorUnitarioCentavos) },
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text("Restaurar preço padrão (${produto.valorUnitarioCentavos.formatarReais()})")
                    }
                }

                Text(
                    text = "Esta alteração vale apenas para este pedido e não muda o catálogo.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
                    val centavos = precoTexto.paraCentavosOuNull()
                    if (centavos == null || centavos <= 0L) {
                        erro = "Informe um valor válido maior que zero."
                    } else {
                        onAplicar(centavos)
                    }
                }
            ) {
                Text("Aplicar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
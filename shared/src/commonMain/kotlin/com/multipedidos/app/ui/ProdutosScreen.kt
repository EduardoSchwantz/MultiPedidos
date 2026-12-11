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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.multipedidos.app.data.local.entity.ProdutoEntity
import com.multipedidos.app.data.repository.MultiPedidosRepository
import com.multipedidos.app.util.formatarReais
import com.multipedidos.app.util.paraCentavosOuNull
import kotlinx.coroutines.launch
import kotlin.math.roundToLong

private val UNIDADES_PADRAO = listOf("UN", "CX", "FD", "KG")
private val CATEGORIAS_SUGERIDAS = listOf(
    "Águas Sanitárias",
    "Lava Roupas",
    "Desinfetantes",
    "Amaciantes",
    "Detergentes",
    "Geral"
)

private data class ProdutoImportado(
    val nome: String,
    val valorCentavos: Long,
    val unidade: String,
    val unidadesPorCaixa: Int,
    val categoria: String,
    val idExistente: String?
)

private data class ResultadoAnaliseImportacao(
    val validos: List<ProdutoImportado>,
    val linhasInvalidas: List<String>
)

private fun analisarTextoImportacao(
    texto: String,
    existentes: List<ProdutoEntity>
): ResultadoAnaliseImportacao {
    val validos = mutableListOf<ProdutoImportado>()
    val invalidas = mutableListOf<String>()

    texto.lines().forEachIndexed { indice, linhaBruta ->
        val linha = linhaBruta.trim()
        if (linha.isEmpty() || linha.startsWith("#")) return@forEachIndexed

        val partes = linha.split(";").map { it.trim() }
        if (partes.firstOrNull().equals("nome", ignoreCase = true)) return@forEachIndexed

        val nome = partes.getOrNull(0).orEmpty()
        val precoLimpo = partes.getOrNull(1).orEmpty()
            .replace("R$", "", ignoreCase = true)
            .trim()
        val centavos = precoLimpo.paraCentavosOuNull()

        if (nome.isBlank() || centavos == null || centavos <= 0L) {
            invalidas.add("Linha ${indice + 1}: $linha")
            return@forEachIndexed
        }

        val unidade = partes.getOrNull(2).orEmpty().ifEmpty { "UN" }.uppercase()
        val qtdBruta = partes.getOrNull(3).orEmpty().filter { it.isDigit() }.toIntOrNull() ?: 1
        val unidadesPorCaixa = if (unidade == "CX" || unidade == "FD") {
            qtdBruta.coerceAtLeast(1)
        } else {
            1
        }
        val categoria = partes.getOrNull(4).orEmpty().ifEmpty { "Geral" }
        val existente = existentes.firstOrNull {
            it.nome.trim().equals(nome, ignoreCase = true)
        }

        validos.add(
            ProdutoImportado(
                nome = nome,
                valorCentavos = centavos,
                unidade = unidade,
                unidadesPorCaixa = unidadesPorCaixa,
                categoria = categoria,
                idExistente = existente?.id
            )
        )
    }

    return ResultadoAnaliseImportacao(validos = validos, linhasInvalidas = invalidas)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProdutosScreen(
    repository: MultiPedidosRepository,
    ehAdmin: Boolean,
    sincronizando: Boolean,
    onSincronizar: () -> Unit,
    onSair: () -> Unit,
    onDadosAlterados: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val produtos by remember { repository.listarProdutos() }
        .collectAsState(initial = emptyList())

    var busca by remember { mutableStateOf("") }
    var categoriaSelecionada: String? by remember { mutableStateOf(null) }
    var exibirDialogo by remember { mutableStateOf(false) }
    var exibirDialogoImportacao by remember { mutableStateOf(false) }
    var resumoImportacao: String? by remember { mutableStateOf(null) }
    var produtoEmEdicao: ProdutoEntity? by remember { mutableStateOf(null) }

    val categoriasExistentes = remember(produtos) {
        produtos
            .map { it.categoria.trim().ifEmpty { "Geral" } }
            .distinct()
            .sorted()
    }

    val sugestoesCategoria = remember(categoriasExistentes) {
        (categoriasExistentes + CATEGORIAS_SUGERIDAS).distinct()
    }

    val produtosFiltrados = remember(produtos, busca, categoriaSelecionada) {
        val termo = busca.trim()
        produtos.filter { produto ->
            val bateCategoria = categoriaSelecionada == null ||
                    produto.categoria.equals(categoriaSelecionada, ignoreCase = true)
            val bateBusca = termo.isEmpty() ||
                    produto.nome.contains(termo, ignoreCase = true) ||
                    produto.categoria.contains(termo, ignoreCase = true)
            bateCategoria && bateBusca
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (ehAdmin) "Produtos (Admin)" else "Produtos") },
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
                        produtoEmEdicao = null
                        exibirDialogo = true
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
            if (ehAdmin) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${produtos.size} produto(s) no catálogo",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(onClick = { exibirDialogoImportacao = true }) {
                        Text("Importar Lista")
                    }
                }
            }

            if (produtos.isNotEmpty()) {
                OutlinedTextField(
                    value = busca,
                    onValueChange = { busca = it },
                    label = { Text("Buscar produto") },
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
            }

            if (produtosFiltrados.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = when {
                            produtos.isNotEmpty() -> "Nenhum produto encontrado neste filtro."
                            ehAdmin -> "Nenhum produto cadastrado.\nToque em \"+ Novo\" ou \"Importar Lista\"."
                            else -> "Nenhum produto disponível.\nToque em \"Sync\" para atualizar o catálogo."
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 88.dp)
                ) {
                    items(produtosFiltrados, key = { it.id }) { produto ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(end = 8.dp)
                                    ) {
                                        Text(
                                            text = produto.nome,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "${produto.categoria} • Venda por ${produto.unidade}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "${produto.valorUnitarioCentavos.formatarReais()} / ${produto.unidade}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        if (produto.unidadesPorCaixa > 1) {
                                            Text(
                                                text = "${produto.unidadesPorCaixa} un • ${produto.valorPorUnidadeNaCaixaCentavos.formatarReais()}/un",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                    }
                                }
                                if (ehAdmin) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        TextButton(
                                            onClick = {
                                                produtoEmEdicao = produto
                                                exibirDialogo = true
                                            }
                                        ) {
                                            Text("Editar")
                                        }
                                        TextButton(
                                            onClick = {
                                                scope.launch {
                                                    repository.removerProduto(produto.id)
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
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (ehAdmin && exibirDialogo) {
        ProdutoFormDialog(
            produtoInicial = produtoEmEdicao,
            sugestoesCategoria = sugestoesCategoria,
            onDismiss = { exibirDialogo = false },
            onSalvar = { nome, centavos, unidade, unidadesPorCaixa, categoria ->
                scope.launch {
                    repository.salvarProduto(
                        nome = nome,
                        valorUnitarioCentavos = centavos,
                        unidade = unidade,
                        unidadesPorCaixa = unidadesPorCaixa,
                        categoria = categoria,
                        idExistente = produtoEmEdicao?.id
                    )
                    exibirDialogo = false
                    onDadosAlterados()
                }
            }
        )
    }

    if (ehAdmin && exibirDialogoImportacao) {
        ImportarProdutosDialog(
            produtosExistentes = produtos,
            onDismiss = { exibirDialogoImportacao = false },
            onConfirmarImportacao = { itens ->
                scope.launch {
                    var novos = 0
                    var atualizados = 0
                    for (item in itens) {
                        repository.salvarProduto(
                            nome = item.nome,
                            valorUnitarioCentavos = item.valorCentavos,
                            unidade = item.unidade,
                            unidadesPorCaixa = item.unidadesPorCaixa,
                            categoria = item.categoria,
                            idExistente = item.idExistente
                        )
                        if (item.idExistente == null) novos++ else atualizados++
                    }
                    exibirDialogoImportacao = false
                    onDadosAlterados()
                    resumoImportacao = "$novos novo(s) e $atualizados atualizado(s) importados com sucesso!"
                }
            }
        )
    }

    if (resumoImportacao != null) {
        AlertDialog(
            onDismissRequest = { resumoImportacao = null },
            title = { Text("Importação Concluída") },
            text = { Text(resumoImportacao!!) },
            confirmButton = {
                Button(onClick = { resumoImportacao = null }) {
                    Text("OK")
                }
            }
        )
    }
}

@Composable
private fun ImportarProdutosDialog(
    produtosExistentes: List<ProdutoEntity>,
    onDismiss: () -> Unit,
    onConfirmarImportacao: (List<ProdutoImportado>) -> Unit
) {
    var textoLista by remember { mutableStateOf("") }
    var importando by remember { mutableStateOf(false) }

    val analise = remember(textoLista, produtosExistentes) {
        analisarTextoImportacao(textoLista, produtosExistentes)
    }
    val qtdNovos = analise.validos.count { it.idExistente == null }
    val qtdAtualizados = analise.validos.count { it.idExistente != null }

    AlertDialog(
        onDismissRequest = { if (!importando) onDismiss() },
        title = { Text("Importar Lista de Produtos") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Cole 1 produto por linha no formato:\nNome; Preço; Unidade; QtdCaixa; Categoria",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = textoLista,
                    onValueChange = { textoLista = it },
                    label = { Text("Lista de produtos") },
                    placeholder = {
                        Text(
                            "Clorofina 5L; 134,90; CX; 12; Águas Sanitárias\nLava Roupas 1L; 7,99; UN; 1; Lava Roupas",
                            style = MaterialTheme.typography.bodySmall
                        )
                    },
                    minLines = 6,
                    maxLines = 10,
                    enabled = !importando,
                    modifier = Modifier.fillMaxWidth()
                )

                if (textoLista.isNotBlank()) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        )
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "Prontos: ${analise.validos.size} ($qtdNovos novo(s), $qtdAtualizados atualização(ões))",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (analise.linhasInvalidas.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${analise.linhasInvalidas.size} linha(s) ignorada(s) — ex.: ${analise.linhasInvalidas.first()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = analise.validos.isNotEmpty() && !importando,
                onClick = {
                    importando = true
                    onConfirmarImportacao(analise.validos)
                }
            ) {
                Text(
                    if (importando) "Importando..."
                    else "Importar (${analise.validos.size})"
                )
            }
        },
        dismissButton = {
            TextButton(
                enabled = !importando,
                onClick = onDismiss
            ) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
private fun ProdutoFormDialog(
    produtoInicial: ProdutoEntity?,
    sugestoesCategoria: List<String>,
    onDismiss: () -> Unit,
    onSalvar: (
        nome: String,
        valorCentavos: Long,
        unidade: String,
        unidadesPorCaixa: Int,
        categoria: String
    ) -> Unit
) {
    val precoInicialTexto = produtoInicial?.let {
        val reais = it.valorUnitarioCentavos / 100
        val centavos = (it.valorUnitarioCentavos % 100).toString().padStart(2, '0')
        "$reais,$centavos"
    } ?: ""

    var nome by remember { mutableStateOf(produtoInicial?.nome ?: "") }
    var precoTexto by remember { mutableStateOf(precoInicialTexto) }
    var unidade by remember { mutableStateOf(produtoInicial?.unidade ?: "UN") }
    var unidadesCaixaTexto by remember {
        mutableStateOf(
            if (produtoInicial != null && produtoInicial.unidadesPorCaixa > 1) {
                produtoInicial.unidadesPorCaixa.toString()
            } else {
                ""
            }
        )
    }
    var categoria by remember { mutableStateOf(produtoInicial?.categoria ?: "Geral") }
    var erro: String? by remember { mutableStateOf(null) }

    val ehCaixaOuFardo = unidade == "CX" || unidade == "FD"
    val centavosDigitados = precoTexto.paraCentavosOuNull()
    val qtdCaixaDigitada = unidadesCaixaTexto.filter { it.isDigit() }.toIntOrNull() ?: 0
    val valorUnitarioCalculado: Long? = if (
        ehCaixaOuFardo && centavosDigitados != null && centavosDigitados > 0L && qtdCaixaDigitada > 1
    ) {
        (centavosDigitados.toDouble() / qtdCaixaDigitada).roundToLong()
    } else {
        null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (produtoInicial == null) "Novo Produto" else "Editar Produto")
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = nome,
                    onValueChange = { nome = it; erro = null },
                    label = { Text("Nome do produto") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Tipo de venda:",
                    style = MaterialTheme.typography.labelMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    UNIDADES_PADRAO.forEach { opcao ->
                        FilterChip(
                            selected = unidade == opcao,
                            onClick = {
                                unidade = opcao
                                erro = null
                            },
                            label = { Text(opcao) }
                        )
                    }
                }

                OutlinedTextField(
                    value = precoTexto,
                    onValueChange = { precoTexto = it; erro = null },
                    label = {
                        Text(
                            if (ehCaixaOuFardo) "Valor da $unidade (ex: 134,90)"
                            else "Valor unitário (ex: 19,90)"
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )

                if (ehCaixaOuFardo) {
                    OutlinedTextField(
                        value = unidadesCaixaTexto,
                        onValueChange = { novo ->
                            unidadesCaixaTexto = novo.filter { it.isDigit() }.take(5)
                            erro = null
                        },
                        label = { Text("Qtd. de unidades na $unidade (ex: 12)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (valorUnitarioCalculado != null) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer
                            )
                        ) {
                            Text(
                                text = "Valor unitário calculado: ${valorUnitarioCalculado.formatarReais()} / un",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = categoria,
                    onValueChange = { categoria = it; erro = null },
                    label = { Text("Categoria (ex: Lava Roupas)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(sugestoesCategoria) { sug ->
                        FilterChip(
                            selected = categoria.equals(sug, ignoreCase = true),
                            onClick = { categoria = sug },
                            label = { Text(sug) }
                        )
                    }
                }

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
                    val qtdFinal = if (ehCaixaOuFardo) qtdCaixaDigitada else 1
                    when {
                        nome.isBlank() -> erro = "Informe o nome do produto."
                        centavos == null || centavos <= 0L -> erro = "Informe um valor válido (ex: 15,50)."
                        ehCaixaOuFardo && qtdFinal <= 0 -> erro = "Informe quantas unidades vêm na $unidade."
                        else -> onSalvar(nome, centavos, unidade, qtdFinal, categoria)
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
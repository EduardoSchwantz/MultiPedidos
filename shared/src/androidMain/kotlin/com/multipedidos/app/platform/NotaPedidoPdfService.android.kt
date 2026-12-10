package com.multipedidos.app.platform

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.multipedidos.app.data.local.entity.PedidoCompleto
import com.multipedidos.app.util.formatarCnpj
import com.multipedidos.app.util.formatarDataHora
import com.multipedidos.app.util.formatarReais
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class AndroidNotaPedidoPdfService(
    private val context: Context
) : NotaPedidoPdfService {

    override suspend fun gerarECompartilhar(pedidoCompleto: PedidoCompleto): Result<Unit> {
        return runCatching {
            val arquivoPdf = withContext(Dispatchers.IO) {
                gerarArquivoPdf(pedidoCompleto)
            }
            withContext(Dispatchers.Main) {
                compartilharPdf(arquivoPdf, pedidoCompleto)
            }
        }
    }

    private fun gerarArquivoPdf(dados: PedidoCompleto): File {
        val larguraPagina = 595 // A4 em pontos (72 dpi)
        val alturaPagina = 842
        val margem = 40f
        val larguraUtil = larguraPagina - (margem * 2)

        val paintTitulo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val paintSubtitulo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val paintTexto = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 10.5f
        }
        val paintTextoNegrito = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val paintDireita = Paint(paintTexto).apply {
            textAlign = Paint.Align.RIGHT
        }
        val paintDireitaNegrito = Paint(paintTextoNegrito).apply {
            textAlign = Paint.Align.RIGHT
        }
        val paintTotal = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val paintLinha = Paint().apply {
            color = Color.LTGRAY
            strokeWidth = 1f
        }
        val paintFundoCabecalho = Paint().apply {
            color = Color.rgb(238, 238, 238)
            style = Paint.Style.FILL
        }

        // Posições X das colunas da tabela
        val colProduto = margem + 4f
        val colQtd = margem + 310f
        val colUnitario = margem + 415f
        val colSubtotal = larguraPagina - margem - 4f
        val larguraColProduto = 260f

        val documento = PdfDocument()
        var numeroPagina = 1
        var pagina = documento.startPage(
            PdfDocument.PageInfo.Builder(larguraPagina, alturaPagina, numeroPagina).create()
        )
        var canvas = pagina.canvas
        var y = 48f

        fun desenharCabecalhoTabela(c: Canvas, yAtual: Float): Float {
            c.drawRect(margem, yAtual - 13f, larguraPagina - margem, yAtual + 7f, paintFundoCabecalho)
            c.drawText("PRODUTO", colProduto, yAtual, paintTextoNegrito)
            c.drawText("QTD", colQtd, yAtual, paintDireitaNegrito)
            c.drawText("V. UNIT.", colUnitario, yAtual, paintDireitaNegrito)
            c.drawText("SUBTOTAL", colSubtotal, yAtual, paintDireitaNegrito)
            return yAtual + 24f
        }

        fun novaPagina() {
            documento.finishPage(pagina)
            numeroPagina++
            pagina = documento.startPage(
                PdfDocument.PageInfo.Builder(larguraPagina, alturaPagina, numeroPagina).create()
            )
            canvas = pagina.canvas
            y = 48f
            canvas.drawText("NOTA DE PEDIDO (continuação - pág. $numeroPagina)", margem, y, paintSubtitulo)
            y += 24f
            y = desenharCabecalhoTabela(canvas, y)
        }

        // 1. Cabeçalho da Nota
        val codigoCurto = dados.pedido.id.take(8).uppercase()
        canvas.drawText("NOTA DE PEDIDO", margem, y, paintTitulo)
        canvas.drawText("Nº $codigoCurto", larguraPagina - margem, y, paintDireitaNegrito)
        y += 18f
        canvas.drawText(
            "Emitido em: ${formatarDataHora(dados.pedido.dataHoraMillis)}",
            margem,
            y,
            paintTexto
        )
        y += 12f
        canvas.drawLine(margem, y, larguraPagina - margem, y, paintLinha)
        y += 22f

        // 2. Dados do Cliente
        canvas.drawText("DADOS DO CLIENTE", margem, y, paintSubtitulo)
        y += 16f
        for (linha in quebrarTexto("Cliente: ${dados.cliente.nome}", paintTextoNegrito, larguraUtil)) {
            canvas.drawText(linha, margem, y, paintTextoNegrito)
            y += 14f
        }
        canvas.drawText("CNPJ: ${dados.cliente.cnpj.formatarCnpj()}", margem, y, paintTexto)
        y += 14f
        for (linha in quebrarTexto("Endereço: ${dados.cliente.endereco}", paintTexto, larguraUtil)) {
            canvas.drawText(linha, margem, y, paintTexto)
            y += 14f
        }
        y += 8f
        canvas.drawLine(margem, y, larguraPagina - margem, y, paintLinha)
        y += 24f

        // 3. Tabela de Itens
        y = desenharCabecalhoTabela(canvas, y)

        for (item in dados.itens) {
            val linhasNome = quebrarTexto(item.nomeProdutoNaVenda, paintTexto, larguraColProduto)
            val alturaBloco = ((linhasNome.size - 1) * 14f) + 8f

            if (y + alturaBloco > alturaPagina - 90f) {
                novaPagina()
            }

            linhasNome.forEachIndexed { index, linhaTexto ->
                canvas.drawText(linhaTexto, colProduto, y + (index * 14f), paintTexto)
            }
            canvas.drawText("${item.quantidade} ${item.unidadeNaVenda}", colQtd, y, paintDireita)
            canvas.drawText(item.valorUnitarioCentavos.formatarReais(), colUnitario, y, paintDireita)
            canvas.drawText(item.subtotalCentavos.formatarReais(), colSubtotal, y, paintDireita)

            val yUltimaLinhaTexto = y + ((linhasNome.size - 1) * 14f)
            val yLinhaDivisoria = yUltimaLinhaTexto + 8f
            canvas.drawLine(margem, yLinhaDivisoria, larguraPagina - margem, yLinhaDivisoria, paintLinha)

            // Desce 16f a partir da linha divisória para dar folga acima do próximo item
            y = yLinhaDivisoria + 16f
        }

        // 4. Valor Total e Observações
        if (y + 70f > alturaPagina - 40f) {
            novaPagina()
        }
        y += 16f
        canvas.drawText(
            "TOTAL DO PEDIDO: ${dados.pedido.valorTotalCentavos.formatarReais()}",
            larguraPagina - margem,
            y,
            paintTotal
        )

        if (dados.pedido.observacao.isNotBlank()) {
            y += 26f
            canvas.drawText("OBSERVAÇÕES:", margem, y, paintSubtitulo)
            y += 14f
            for (linha in quebrarTexto(dados.pedido.observacao, paintTexto, larguraUtil)) {
                if (y > alturaPagina - 40f) novaPagina()
                canvas.drawText(linha, margem, y, paintTexto)
                y += 14f
            }
        }

        documento.finishPage(pagina)

        val pastaNotas = File(context.cacheDir, "notas").apply { mkdirs() }
        val arquivo = File(pastaNotas, "pedido_$codigoCurto.pdf")

        FileOutputStream(arquivo).use { output ->
            documento.writeTo(output)
        }
        documento.close()

        return arquivo
    }

    private fun compartilharPdf(arquivo: File, dados: PedidoCompleto) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            arquivo
        )

        val intentCompartilhar = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Nota de Pedido - ${dados.cliente.nome}")
            putExtra(
                Intent.EXTRA_TEXT,
                "Segue a nota de pedido para ${dados.cliente.nome} " +
                        "(Total: ${dados.pedido.valorTotalCentavos.formatarReais()})."
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        val chooser = Intent.createChooser(intentCompartilhar, "Enviar nota de pedido").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        context.startActivity(chooser)
    }

    private fun quebrarTexto(texto: String, paint: Paint, larguraMax: Float): List<String> {
        val palavras = texto.trim().split(Regex("\\s+"))
        if (palavras.isEmpty()) return listOf("")

        val linhas = mutableListOf<String>()
        var linhaAtual = StringBuilder()

        for (palavra in palavras) {
            val tentativa = if (linhaAtual.isEmpty()) palavra else "$linhaAtual $palavra"
            if (paint.measureText(tentativa) <= larguraMax) {
                linhaAtual = StringBuilder(tentativa)
            } else {
                if (linhaAtual.isNotEmpty()) {
                    linhas.add(linhaAtual.toString())
                }
                linhaAtual = StringBuilder(palavra)
            }
        }
        if (linhaAtual.isNotEmpty()) {
            linhas.add(linhaAtual.toString())
        }
        return linhas
    }
}
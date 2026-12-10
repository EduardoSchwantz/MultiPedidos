package com.multipedidos.app.util

import kotlin.math.abs
import kotlin.math.roundToLong

/** Converte centavos (ex: 125090L) para "R$ 1.250,90". */
fun Long.formatarReais(): String {
    val sinal = if (this < 0) "-" else ""
    val absoluto = abs(this)
    val reais = absoluto / 100
    val centavos = absoluto % 100

    val reaisFormatado = reais
        .toString()
        .reversed()
        .chunked(3)
        .joinToString(".")
        .reversed()

    val centavosFormatado = centavos.toString().padStart(2, '0')
    return "${sinal}R$ $reaisFormatado,$centavosFormatado"
}

/** Converte um preço digitado pelo usuário (ex: "19,90" ou "19.90") para centavos (1990L). */
fun String.paraCentavosOuNull(): Long? {
    val limpo = trim()
        .replace("R$", "")
        .replace(" ", "")

    if (limpo.isEmpty()) return null

    val normalizado = when {
        limpo.contains(",") && limpo.contains(".") -> limpo.replace(".", "").replace(",", ".")
        limpo.contains(",") -> limpo.replace(",", ".")
        else -> limpo
    }

    val valorDouble = normalizado.toDoubleOrNull() ?: return null
    if (valorDouble < 0.0) return null
    return (valorDouble * 100.0).roundToLong()
}

/** Formata 14 dígitos para "00.000.000/0000-00". Se estiver incompleto, devolve como foi digitado. */
fun String.formatarCnpj(): String {
    val digitos = filter { it.isDigit() }
    if (digitos.length != 14) return trim()
    return "${digitos.substring(0, 2)}.${digitos.substring(2, 5)}.${digitos.substring(5, 8)}" +
            "/${digitos.substring(8, 12)}-${digitos.substring(12, 14)}"
}
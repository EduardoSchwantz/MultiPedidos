package com.multipedidos.app.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

actual fun gerarUuid(): String = UUID.randomUUID().toString()

actual fun agoraMillis(): Long = System.currentTimeMillis()

actual fun formatarDataHora(millis: Long): String {
    val formato = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.forLanguageTag("pt-BR"))
    return formato.format(Date(millis))
}
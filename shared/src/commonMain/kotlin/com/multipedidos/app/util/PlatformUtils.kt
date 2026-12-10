package com.multipedidos.app.util

expect fun gerarUuid(): String
expect fun agoraMillis(): Long
expect fun formatarDataHora(millis: Long): String
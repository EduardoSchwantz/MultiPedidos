package com.multipedidos.app

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform

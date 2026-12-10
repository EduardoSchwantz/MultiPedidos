package com.multipedidos.app

import androidx.compose.ui.window.ComposeUIViewController
import com.multipedidos.app.data.local.criarAppDatabase
import com.multipedidos.app.data.local.getDatabaseBuilder
import com.multipedidos.app.data.repository.LocalMultiPedidosRepository
import com.multipedidos.app.platform.IosNotaPedidoPdfService

fun MainViewController() = ComposeUIViewController {
    val database = criarAppDatabase(getDatabaseBuilder())
    val repository = LocalMultiPedidosRepository(database)
    val pdfService = IosNotaPedidoPdfService()

    App(
        repository = repository,
        pdfService = pdfService
    )
}
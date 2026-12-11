package com.multipedidos.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.multipedidos.app.data.local.AppDatabase
import com.multipedidos.app.data.local.criarAppDatabase
import com.multipedidos.app.data.local.getDatabaseBuilder
import com.multipedidos.app.data.repository.LocalMultiPedidosRepository
import com.multipedidos.app.platform.AndroidCloudSyncService
import com.multipedidos.app.platform.AndroidNotaPedidoPdfService

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val database = obterDatabase(applicationContext)
        val repository = LocalMultiPedidosRepository(database)
        val pdfService = AndroidNotaPedidoPdfService(this)
        val cloudSyncService = AndroidCloudSyncService(database)

        setContent {
            App(
                repository = repository,
                pdfService = pdfService,
                cloudSyncService = cloudSyncService
            )
        }
    }

    companion object {
        @Volatile
        private var databaseInstance: AppDatabase? = null

        private fun obterDatabase(context: android.content.Context): AppDatabase {
            return databaseInstance ?: synchronized(this) {
                databaseInstance ?: criarAppDatabase(getDatabaseBuilder(context)).also {
                    databaseInstance = it
                }
            }
        }
    }
}
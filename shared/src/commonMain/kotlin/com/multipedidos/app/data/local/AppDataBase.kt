package com.multipedidos.app.data.local

import androidx.room3.ConstructedBy
import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.RoomDatabaseConstructor
import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import com.multipedidos.app.data.local.dao.ClienteDao
import com.multipedidos.app.data.local.dao.PedidoDao
import com.multipedidos.app.data.local.dao.ProdutoDao
import com.multipedidos.app.data.local.entity.ClienteEntity
import com.multipedidos.app.data.local.entity.ItemPedidoEntity
import com.multipedidos.app.data.local.entity.PedidoEntity
import com.multipedidos.app.data.local.entity.ProdutoEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO

@Database(
    entities = [
        ClienteEntity::class,
        ProdutoEntity::class,
        PedidoEntity::class,
        ItemPedidoEntity::class
    ],
    version = 3
)
@ConstructedBy(AppDatabaseConstructor::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun clienteDao(): ClienteDao
    abstract fun produtoDao(): ProdutoDao
    abstract fun pedidoDao(): PedidoDao
}

@Suppress("KotlinNoActualForExpect")
expect object AppDatabaseConstructor : RoomDatabaseConstructor<AppDatabase> {
    override fun initialize(): AppDatabase
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "ALTER TABLE produtos ADD COLUMN unidadesPorCaixa INTEGER NOT NULL DEFAULT 1"
        )
        connection.execSQL(
            "ALTER TABLE produtos ADD COLUMN categoria TEXT NOT NULL DEFAULT 'Geral'"
        )
        connection.execSQL(
            "ALTER TABLE itens_pedido ADD COLUMN unidadeNaVenda TEXT NOT NULL DEFAULT 'UN'"
        )
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "ALTER TABLE pedidos ADD COLUMN criadoPorUid TEXT NOT NULL DEFAULT ''"
        )
    }
}

fun criarAppDatabase(builder: RoomDatabase.Builder<AppDatabase>): AppDatabase {
    return builder
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
        .build()
}
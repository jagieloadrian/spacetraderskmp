package com.anjo.spacetradersserver

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.flywaydb.core.Flyway
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.batchUpsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import javax.sql.DataSource

private const val SCHEMA = "game_server"
private const val CONNECTION_TIMEOUT_MILLIS = 5_000L

private object Documents : Table("game_document") {
    val kind = varchar("kind", 20)
    val id = varchar("id", 100)
    val content = text("content")
    override val primaryKey = PrimaryKey(kind, id)
}

data class DatabaseSettings(
    val url: String,
    val username: String,
    val password: String,
)

fun openDatabase(settings: DatabaseSettings): HikariDataSource {
    val source =
        HikariDataSource(
            HikariConfig().apply {
                jdbcUrl = settings.url
                username = settings.username
                password = settings.password
                schema = SCHEMA
                maximumPoolSize = 2
                connectionTimeout = CONNECTION_TIMEOUT_MILLIS
                addDataSourceProperty("connectTimeout", "2")
                addDataSourceProperty("socketTimeout", "60")
            },
        )
    Flyway
        .configure()
        .dataSource(source)
        .defaultSchema(SCHEMA)
        .load()
        .migrate()
    return source
}

class PostgresDocuments(
    source: DataSource,
) : DocumentStore {
    private val database = Database.connect(source)

    override suspend fun checkConnection() {
        inTransaction { exec("SELECT 1") }
    }

    override suspend fun load(): Map<DocumentKey, String> =
        inTransaction { Documents.selectAll().associate { DocumentKey(it[Documents.kind], it[Documents.id]) to it[Documents.content] } }

    override suspend fun save(
        changed: Map<DocumentKey, String>,
        removed: Set<DocumentKey>,
    ) = inTransaction {
        removed.groupBy({ it.kind }, { it.id }).forEach { (removedKind, ids) ->
            Documents.deleteWhere { (kind eq removedKind) and (id inList ids) }
        }
        Documents.batchUpsert(changed.entries) { (key, json) ->
            this[Documents.kind] = key.kind
            this[Documents.id] = key.id
            this[Documents.content] = json
        }
        Unit
    }

    private suspend fun <T> inTransaction(block: JdbcTransaction.() -> T): T =
        withContext(Dispatchers.IO) { transaction(database) { block() } }
}

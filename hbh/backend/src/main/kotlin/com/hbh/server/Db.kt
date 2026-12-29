package com.hbh.server

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.flywaydb.core.Flyway
import java.sql.Connection
import java.sql.ResultSet
import java.time.Instant
import java.time.ZoneOffset

class Db(c: Config) : AutoCloseable {
    private val ds = HikariDataSource(HikariConfig().apply { jdbcUrl = c.dbUrl; username = c.dbUser; password = c.dbPassword; maximumPoolSize = 10; isAutoCommit = false; connectionTimeout = 5_000 })

    fun migrate() { Flyway.configure().dataSource(ds).load().migrate() }

    suspend fun <T> tx(block: Connection.() -> T): T = withContext(Dispatchers.IO) { blockingTx(block) }

    fun <T> blockingTx(block: Connection.() -> T): T = ds.connection.use { c ->
        try { c.block().also { c.commit() } } catch (e: Throwable) { c.rollback(); throw e }
    }

    override fun close() = ds.close()
}

private fun java.sql.PreparedStatement.bind(args: Array<out Any?>) = args.forEachIndexed { i, a -> setObject(i + 1, if (a is Instant) a.atOffset(ZoneOffset.UTC) else a) }

/** Requêtes toujours paramétrées : aucune valeur n'est concaténée dans le SQL. */
fun <T> Connection.query(sql: String, vararg args: Any?, map: (ResultSet) -> T): List<T> =
    prepareStatement(sql).use { s -> s.bind(args); s.executeQuery().use { r -> buildList { while (r.next()) add(map(r)) } } }

fun <T> Connection.one(sql: String, vararg args: Any?, map: (ResultSet) -> T): T? = query(sql, *args, map = map).firstOrNull()

fun Connection.exec(sql: String, vararg args: Any?): Int = prepareStatement(sql).use { s -> s.bind(args); s.executeUpdate() }

fun Connection.batch(sql: String, rows: List<Array<out Any?>>): IntArray = if (rows.isEmpty()) IntArray(0) else prepareStatement(sql).use { s -> rows.forEach { s.bind(it); s.addBatch() }; s.executeBatch() }

fun ResultSet.instant(k: String): Instant? = getTimestamp(k)?.toInstant()

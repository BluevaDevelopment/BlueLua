package net.blueva.lua.api.service

import net.blueva.lua.binding.Args
import net.blueva.lua.binding.LuaType
import net.blueva.lua.binding.Namespace
import net.blueva.lua.binding.Options
import net.blueva.lua.binding.fail
import net.blueva.lua.binding.list
import net.blueva.lua.runtime.ApiModule
import net.blueva.lua.runtime.Execution
import net.blueva.lua.runtime.Script
import net.blueva.luak.Globals
import net.blueva.luak.LuaTable
import net.blueva.luak.LuaValue
import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import java.sql.PreparedStatement

/** One connection per database handle; calls on it are serialized off the server thread. */
class Database(private val url: String, private val user: String?, private val password: String?) {
    private var connection: Connection? = null
    private var closed = false

    @Synchronized
    fun <T> use(block: (Connection) -> T): T {
        check(!closed) { "the database is closed" }
        val current = connection?.takeIf { !it.isClosed && (url.startsWith("jdbc:sqlite") || it.isValid(2)) }
            ?: DriverManager.getConnection(url, user, password).also { connection = it }
        return block(current)
    }

    @Synchronized
    fun close() {
        closed = true
        runCatching { connection?.close() }
    }
}

private fun PreparedStatement.bind(values: List<Any?>) = values.forEachIndexed { index, value -> setObject(index + 1, value) }

/** Lua values cannot be read off thread, so parameters are converted before leaving. */
private fun parameter(value: LuaValue): Any? = when (value.type()) {
    LuaValue.TNIL -> null
    LuaValue.TBOOLEAN -> value.toboolean()
    LuaValue.TNUMBER -> if (value.isinttype()) value.tolong() else value.todouble()
    LuaValue.TSTRING -> value.tojstring()
    else -> fail("SQL parameters must be nil, boolean, number or string")
}

private fun parameters(args: Args, from: Int): List<Any?> = (from..args.count).map { parameter(args.value(it)) }

/** Servers bundle the MySQL driver only, and it speaks to MariaDB too. */
internal fun mysqlUrl(host: String, port: Int, database: String) = "jdbc:mysql://$host:$port/$database"

class DbApi(private val dataFolder: (Script) -> File) : ApiModule {
    private val databaseType = LuaType<Database>("Database").apply {
        suspendMethod("query", "(sql: string, ...: any): table[]") { db, args ->
            val sql = args.string(1)
            val values = parameters(args, 2)
            Execution.await(
                "Database:query",
                {
                    db.use { connection ->
                        connection.prepareStatement(sql).use { statement ->
                            statement.bind(values)
                            statement.executeQuery().use { rows ->
                                val columns = (1..rows.metaData.columnCount).map { rows.metaData.getColumnLabel(it) }
                                val result = ArrayList<Map<String, Any?>>()
                                while (rows.next() && result.size < 10_000) {
                                    result.add(columns.withIndex().associate { (index, name) -> name to rows.getObject(index + 1) })
                                }
                                result
                            }
                        }
                    }
                },
                { it },
            )
        }
        suspendMethod("execute", "(sql: string, ...: any): integer") { db, args ->
            val sql = args.string(1)
            val values = parameters(args, 2)
            Execution.await(
                "Database:execute",
                {
                    db.use { connection ->
                        connection.prepareStatement(sql).use {
                            it.bind(values)
                            it.executeUpdate()
                        }
                    }
                },
                { it },
            )
        }
        suspendMethod("transaction", "(statements: { [1]: string, [integer]: any }[]): integer") { db, args ->
            val statements = args.table(1).list().map { entry ->
                val table = entry as? LuaTable ?: fail("every statement is a list: { sql, value, ... }")
                val parts = table.list()
                if (parts.isEmpty()) fail("empty statement")
                parts.first().tojstring() to parts.drop(1).map(::parameter)
            }
            Execution.await(
                "Database:transaction",
                {
                    db.use { connection ->
                        connection.autoCommit = false
                        try {
                            var changed = 0
                            for ((sql, values) in statements) {
                                connection.prepareStatement(sql).use {
                                    it.bind(values)
                                    changed += it.executeUpdate()
                                }
                            }
                            connection.commit()
                            changed
                        } catch (error: Exception) {
                            connection.rollback()
                            throw error
                        } finally {
                            connection.autoCommit = true
                        }
                    }
                },
                { it },
            )
        }
        method("close", "()") { db, _ -> db.close() }
    }

    private val db = Namespace("db").apply {
        function("open", "(options: { type: string, file?: string, host?: string, port?: integer, database?: string, user?: string, password?: string }): Database") {
            open(it)
        }
    }

    private fun open(args: Args): Any {
        val script = Script.current()
        val options = Options(
            args.table(1), "db.open", setOf("type", "file", "host", "port", "database", "user", "password"),
        )
        val database = when (val type = options.string("type", "sqlite")) {
            "sqlite" -> {
                val name = options.string("file", "data.db")!!
                if (!name.matches(Regex("[A-Za-z0-9_.-]+")) || name.startsWith(".")) fail("invalid database file name")
                val folder = dataFolder(script)
                folder.mkdirs()
                runCatching { Class.forName("org.sqlite.JDBC") }
                Database("jdbc:sqlite:" + File(folder, name).absolutePath, null, null)
            }
            "mysql", "mariadb" -> {
                val host = options.string("host", "localhost")!!
                val name = options.string("database") ?: fail("db.open needs a database name")
                runCatching { Class.forName("com.mysql.cj.jdbc.Driver") }
                Database(
                    mysqlUrl(host, options.int("port", 3306), name),
                    options.string("user", "root"),
                    options.string("password", ""),
                )
            }
            else -> fail("unknown database type '$type'")
        }
        script.register { database.close() }
        return databaseType.wrap(database)
    }

    override fun install(script: Script, globals: Globals) {
        globals.set("db", db.table())
    }
}

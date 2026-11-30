package co.xenastudios.xmarket.store

import co.xenastudios.core.common.db.Dialect
import co.xenastudios.core.common.db.Migration

/**
 * [Store]'s tables, `trades` and `limits`, brought up to date as the database opens: apart from
 * [Store], whose queries load with the first trade, history or limit that needs them.
 */
public object StoreTables {
    public val MIGRATIONS: List<Migration> = listOf(
        Migration(1, "trades and limits") { sql ->
            val engine = if (sql.dialect is Dialect.Sqlite) "" else " ENGINE=InnoDB DEFAULT CHARSET=utf8mb4"
            val id = if (sql.dialect is Dialect.Sqlite) "id INTEGER PRIMARY KEY AUTOINCREMENT" else "id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY"
            listOf(
                sql.raw(
                    "CREATE TABLE IF NOT EXISTS {p}trades ($id, at BIGINT NOT NULL, player CHAR(36) NOT NULL, kind INT NOT NULL," +
                        " category VARCHAR(64) NOT NULL, entry VARCHAR(128) NOT NULL, item VARCHAR(255) NOT NULL, amount INT NOT NULL," +
                        " currency VARCHAR(128) NOT NULL, total BIGINT NOT NULL, server VARCHAR(64) NOT NULL DEFAULT '')$engine",
                ),
                sql.raw("CREATE INDEX {p}trades_player ON {p}trades (player, at)"),
                sql.raw("CREATE INDEX {p}trades_at ON {p}trades (at)"),
                sql.raw(
                    "CREATE TABLE IF NOT EXISTS {p}limits (holder CHAR(36) NOT NULL, entry VARCHAR(200) NOT NULL, period BIGINT NOT NULL," +
                        " amount INT NOT NULL, PRIMARY KEY (holder, entry))$engine",
                ),
            )
        },
    )
}

package co.xenastudios.xmoney

import co.xenastudios.core.common.config.MigrationScope
import co.xenastudios.core.common.db.Sql
import co.xenastudios.core.common.db.Statement
import co.xenastudios.xmoney.config.Legacy
import co.xenastudios.xmoney.ledger.Tables

/**
 * The functions xMoney hands the core as it starts (the config's 1.x migration, the tables): one
 * class for them both rather than a lambda each, each lambda being a class of its own in
 * metaspace (decisions/2026-11-25-a-lighter-core.md). Its kinds are constants of the file, not
 * of a companion, which would be one more class.
 */
internal class Startup(private val kind: Int) : (Any?) -> Any? {
    override fun invoke(value: Any?): Any? = if (kind == STARTUP_TABLES) Tables.statements(value as Sql) else Legacy.toTwo(value as MigrationScope)
}

internal const val STARTUP_TABLES = 0
internal const val STARTUP_CONFIG_ONE = 1

package co.xenastudios.xbans

import co.xenastudios.core.common.config.MigrationScope
import co.xenastudios.core.common.db.Sql
import co.xenastudios.xbans.config.Legacy
import co.xenastudios.xbans.model.Length
import co.xenastudios.xbans.store.Tables

/**
 * The functions xBans hands the core as it starts (a length's config type, the first tables, the
 * config's 1.x migration) and the reports' tables: one class for them all rather than a lambda
 * each, each lambda being a class of its own in metaspace (decisions/2026-11-25-a-lighter-core.md).
 * Its kinds are constants of the file, not of a companion, which would be one more class.
 */
internal class Startup(private val kind: Int) : (Any?) -> Any? {
    override fun invoke(value: Any?): Any? = when (kind) {
        STARTUP_WRITE_LENGTH -> (value as Length).typed()
        STARTUP_READ_LENGTH -> Length.typeRead(value as String)
        STARTUP_TABLES -> Tables.statements(value as Sql)
        STARTUP_REPORTS -> co.xenastudios.xbans.store.reportTables(value as Sql)
        else -> Legacy.toTwo(value as MigrationScope)
    }
}

internal const val STARTUP_WRITE_LENGTH = 0
internal const val STARTUP_READ_LENGTH = 1
internal const val STARTUP_TABLES = 2
internal const val STARTUP_CONFIG_ONE = 3
internal const val STARTUP_REPORTS = 4

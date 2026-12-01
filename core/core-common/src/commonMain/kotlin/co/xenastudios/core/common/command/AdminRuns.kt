package co.xenastudios.core.common.command

import co.xenastudios.core.api.onSettled
import co.xenastudios.core.api.pendingOf
import co.xenastudios.core.common.admin.AdminText
import co.xenastudios.core.common.admin.Debug
import co.xenastudios.core.common.admin.DebugResult
import co.xenastudios.core.common.admin.ForgetReport
import co.xenastudios.core.common.admin.ImportCounts
import co.xenastudios.core.common.admin.ImportListener
import co.xenastudios.core.common.admin.Imports
import co.xenastudios.core.common.admin.MigrationListener
import co.xenastudios.core.common.admin.PlayerDataRegistry
import co.xenastudios.core.common.admin.StorageMigration
import co.xenastudios.core.common.db.DatabaseSettings
import co.xenastudios.core.common.i18n.CoreMessages
import co.xenastudios.core.common.i18n.MessageKey
import co.xenastudios.core.common.isFatal
import co.xenastudios.core.common.platform.Platform
import co.xenastudios.core.common.scheduler.async
import co.xenastudios.core.common.scheduler.global
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.common.text.Placeholder

/**
 * What [AdminCommands]' subcommands do when they run: made the first time one does, so a plugin
 * doesn't load this code as it starts.
 */
internal class AdminRuns(
    private val pluginId: String,
    private val pluginName: String,
    private val platform: Platform,
    private val reloader: Reloader,
    private val text: AdminText,
) {
    private fun reply(source: CommandSource, message: MessageKey, vararg placeholders: Pair<String, Any>) {
        text.render(source, message, placeholders.toMap())?.let(source::reply)
    }

    fun reload(source: CommandSource) {
        platform.scheduler.global { draw(source, pluginName, reloadForFamily()) }
    }

    /**
     * Reloads now, on the global thread, and says how it went in the board's values (so
     * `/xena reload` can ask it of another plugin's copy of the core): `[on, problems, modules,
     * reasons]`, a boxed count and three `Array<String>`s, or `[null]` if the reload threw.
     */
    fun reloadForFamily(): Array<Any?> {
        val report = try {
            reloader.reload()
        } catch (e: Throwable) {
            if (isFatal(e)) throw e
            platform.log.error("Reloading $pluginName failed", e)
            return arrayOf(null)
        }
        return arrayOf(
            report.on.size,
            report.problems.toTypedArray(),
            report.failed.keys.toTypedArray(),
            report.failed.values.map { it.reason }.toTypedArray(),
        )
    }

    /**
     * `/xena reload`: on the next tick of the global thread, reloads every plugin that offered
     * its reload on the family's board, in name order, and tells [source] how each went as its own `reload`
     * would.
     */
    fun reloadFamily(source: CommandSource) {
        platform.scheduler.global {
            // Asked here, not captured: a lambda's captured types are kept as they are, and
            // FamilyBoard would then stay a class of its own instead of R8 folding it into the
            // platform's one board class (a class more at every start).
            val board = platform.familyBoard ?: return@global
            val map = board.map(AdminCommands.FAMILY_MAP)
            for (key in map.keys().sortedBy { it.lowercase() }) {
                val entry = map[key] as? Array<*> ?: continue
                val answer = try {
                    board.call(entry[1]!!, AdminCommands.FAMILY_CALL, AdminCommands.FAMILY_CALL)
                } catch (e: Throwable) {
                    if (isFatal(e)) throw e
                    platform.log.error("Reloading $key failed", e)
                    null
                }
                draw(source, key, answer)
            }
        }
    }

    /** What a reload answered ([reloadForFamily]), as `reload`'s replies. */
    private fun draw(source: CommandSource, plugin: String, answer: Any?) {
        val parts = answer as? Array<*>
        val count = parts?.get(0) as? Int ?: return reply(source, CoreMessages.reloadFailed, "plugin" to plugin)
        reply(
            source, CoreMessages.reloadDone, "plugin" to plugin, "count" to count,
            "has_one" to Placeholder.section(count == 1), "has_many" to Placeholder.section(count != 1),
        )
        for (problem in parts[1] as Array<*>) reply(source, CoreMessages.reloadProblem, "problem" to problem.toString())
        val reasons = parts[3] as Array<*>
        (parts[2] as Array<*>).forEachIndexed { i, module -> reply(source, CoreMessages.reloadModuleOff, "module" to module.toString(), "reason" to reasons[i].toString()) }
    }

    fun debug(source: CommandSource, debug: Debug) {
        reply(source, CoreMessages.debugChecking, "plugin" to pluginName)
        debug.check().onSettled { results, _ ->
            val health = results.orEmpty()
            for (result in health) text.render(source, result.message, result.placeholders)?.let(source::reply)
            platform.scheduler.async {
                val published = try {
                    debug.publish(debug.report(health))
                } catch (e: Throwable) {
                    if (isFatal(e)) throw e
                    platform.log.error("The debug report of $pluginName failed", e)
                    pendingOf(DebugResult.Failed("it threw ${e::class.simpleName}: ${e.message}"))
                }
                published.onSettled { result, error ->
                    when (result) {
                        is DebugResult.Uploaded -> reply(source, CoreMessages.debugUploaded, "url" to result.url)
                        is DebugResult.Saved ->
                            if (result.uploadError == null) {
                                reply(source, CoreMessages.debugSavedLocally, "file" to result.file)
                                reply(source, CoreMessages.debugShare)
                            } else reply(source, CoreMessages.debugSaved, "reason" to result.uploadError, "file" to result.file)
                        is DebugResult.Failed -> reply(source, CoreMessages.debugFailed, "reason" to result.reason)
                        null -> reply(source, CoreMessages.debugFailed, "reason" to error.toString())
                    }
                }
            }
        }
    }

    fun import(context: CommandContext, imports: Imports, id: String, dryRun: Boolean) {
        val source = context.source
        val name = imports[id]?.displayName ?: id
        val started = imports.start(id, dryRun, object : ImportListener {
            override fun notFound() = reply(source, CoreMessages.importNotFound, "source" to name)

            override fun started(total: Long, done: Long, resumed: Boolean) =
                if (resumed) reply(source, CoreMessages.importResumed, "source" to name, "done" to done, "total" to total)
                else reply(source, CoreMessages.importStarted, "source" to name, "total" to total)

            override fun progress(done: Long, total: Long) =
                reply(source, CoreMessages.importProgress, "source" to name, "done" to done, "total" to total)

            override fun recordFailed(record: String, reason: String) =
                reply(source, CoreMessages.importRecordFailed, "record" to record, "reason" to reason)

            override fun finished(counts: ImportCounts, dryRun: Boolean) =
                if (dryRun) {
                    reply(source, CoreMessages.importDryRun, "source" to name, "importable" to counts.imported, "total" to counts.read, "skipped" to counts.skipped)
                } else {
                    reply(source, CoreMessages.importDone, "source" to name, "imported" to counts.imported, "skipped" to counts.skipped, "failed" to counts.failed)
                }

            override fun stopped(reason: String) = reply(source, CoreMessages.importStopped, "source" to name, "reason" to reason)
        })
        if (!started) context.fail(text.render(source, CoreMessages.importBusy, emptyMap()) ?: Component.EMPTY)
    }

    fun migrate(context: CommandContext, migration: StorageMigration, to: String, force: Boolean) {
        val source = context.source
        val type = if (to == "mysql") DatabaseSettings.Type.MYSQL else DatabaseSettings.Type.SQLITE
        val from = migration.currentType
        if (type == from) context.fail(text.render(source, CoreMessages.migrateSame, mapOf("type" to label(type))) ?: Component.EMPTY)
        val started = migration.run(type, force, object : MigrationListener {
            override fun notEmpty(rows: Map<String, Long>) = reply(
                source, CoreMessages.migrateNotEmpty, "type" to label(type),
                "tables" to rows.entries.joinToString(", ") { "${it.key}: ${it.value}" },
            )

            override fun started() = reply(source, CoreMessages.migrateStarted, "from" to label(from), "type" to label(type))

            override fun copied(table: String, rows: Long) = reply(source, CoreMessages.migrateTable, "rows" to rows, "table" to table)

            override fun finished(rows: Long) = reply(source, CoreMessages.migrateDone, "rows" to rows, "type" to label(type))

            override fun failed(reason: String) =
                reply(source, CoreMessages.migrateFailed, "type" to label(type), "reason" to reason, "from" to label(from))
        })
        if (!started) context.fail(text.render(source, CoreMessages.migrateBusy, emptyMap()) ?: Component.EMPTY)
    }

    fun forget(source: CommandSource, playerData: PlayerDataRegistry, who: String) {
        playerData.resolve(who).onSettled { player, error ->
            if (player == null) {
                if (error != null) platform.log.error("Looking up $who for /$pluginId forget failed", error)
                reply(source, CoreMessages.forgetUnknown, "player" to who)
                return@onSettled
            }
            // The plugin's data may be files or a database: deleting it waits, so not here.
            platform.scheduler.async {
                playerData.forget(player).onSettled { report, failure ->
                    val result = report ?: ForgetReport(0, mapOf("everything" to failure.toString()))
                    if (result.failed.isEmpty()) {
                        platform.log.info("${source.name} had $pluginName forget $who (${player.uuid}): ${result.records} records deleted.")
                        reply(source, CoreMessages.forgetDone, "player" to who, "records" to result.records)
                    } else {
                        platform.log.warn("Forgetting $who (${player.uuid}) in $pluginName failed in part: ${result.failed}")
                        reply(
                            source, CoreMessages.forgetPartly, "player" to who, "records" to result.records,
                            "failed" to result.failed.entries.joinToString("; ") { "${it.key}: ${it.value}" },
                        )
                    }
                }
            }
        }
    }

    private fun label(type: DatabaseSettings.Type): String = when (type) {
        DatabaseSettings.Type.SQLITE -> "SQLite"
        DatabaseSettings.Type.MYSQL -> "MySQL"
    }
}

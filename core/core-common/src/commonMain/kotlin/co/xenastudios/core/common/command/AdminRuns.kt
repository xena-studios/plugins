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
import co.xenastudios.core.common.family.FamilyBoard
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
        platform.scheduler.global {
            val report = try {
                reloader.reload()
            } catch (e: Throwable) {
                if (isFatal(e)) throw e
                platform.log.error("Reloading $pluginName failed", e)
                null
            }
            if (report == null) {
                reply(source, CoreMessages.reloadFailed, "plugin" to pluginName)
                return@global
            }
            val count = report.on.size
            reply(
                source, CoreMessages.reloadDone, "plugin" to pluginName, "count" to count,
                "has_one" to Placeholder.section(count == 1), "has_many" to Placeholder.section(count != 1),
            )
            report.problems.forEach { reply(source, CoreMessages.reloadProblem, "problem" to it) }
            report.failed.forEach { (key, failure) -> reply(source, CoreMessages.reloadModuleOff, "module" to key, "reason" to failure.reason) }
        }
    }

    /**
     * This plugin's reload as `/xena reload` asks for it through the board, on the global
     * thread: reloads now, and answers in the board's values, `[on, problems, modules, reasons]`
     * (a boxed count and three `Array<String>`s), or `[null]` if the reload threw.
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
     * its reload on [board], in name order, and tells [source] how each went in the lines its own
     * `reload` would have.
     */
    fun reloadFamily(source: CommandSource, board: FamilyBoard?) {
        if (board == null) return reply(source, CoreMessages.reloadFailed, "plugin" to "Xena")
        platform.scheduler.global {
            val map = board.map(AdminCommands.FAMILY_MAP)
            val names = map.keys().filter { it != AdminCommands.FAMILY_OWNER }.sortedBy { it.lowercase() }
            for (key in names) {
                val entry = map[key] as? Array<*> ?: continue
                val plugin = entry.getOrNull(0) as? String ?: key
                val handle = entry.getOrNull(1) ?: continue
                val answer = try {
                    board.call(handle, AdminCommands.FAMILY_CALL, AdminCommands.FAMILY_CALL)
                } catch (e: Throwable) {
                    if (isFatal(e)) throw e
                    platform.log.error("Reloading $plugin for /xena reload failed", e)
                    null
                }
                val parts = answer as? Array<*>
                val count = parts?.getOrNull(0) as? Int
                if (count == null) {
                    reply(source, CoreMessages.reloadFailed, "plugin" to plugin)
                    continue
                }
                reply(
                    source, CoreMessages.reloadDone, "plugin" to plugin, "count" to count,
                    "has_one" to Placeholder.section(count == 1), "has_many" to Placeholder.section(count != 1),
                )
                strings(parts.getOrNull(1)).forEach { reply(source, CoreMessages.reloadProblem, "problem" to it) }
                val modules = strings(parts.getOrNull(2))
                val reasons = strings(parts.getOrNull(3))
                modules.forEachIndexed { i, module -> reply(source, CoreMessages.reloadModuleOff, "module" to module, "reason" to reasons.getOrElse(i) { "" }) }
            }
        }
    }

    private fun strings(value: Any?): List<String> = (value as? Array<*>)?.mapNotNull { it as? String }.orEmpty()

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

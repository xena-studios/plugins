package co.xenastudios.core.common.command

import co.xenastudios.core.common.Outcome
import co.xenastudios.core.common.admin.AdminText
import co.xenastudios.core.common.admin.Debug
import co.xenastudios.core.common.admin.HealthChecks
import co.xenastudios.core.common.admin.Imports
import co.xenastudios.core.common.admin.PlayerDataRegistry
import co.xenastudios.core.common.admin.StorageMigration
import co.xenastudios.core.common.i18n.CoreMessages
import co.xenastudios.core.common.locked
import co.xenastudios.core.common.module.Module
import co.xenastudios.core.common.module.ModuleSet
import co.xenastudios.core.common.module.ModuleStatus
import co.xenastudios.core.common.permission.Permission
import co.xenastudios.core.common.permission.PermissionDefault
import co.xenastudios.core.common.permission.PermissionSet
import co.xenastudios.core.common.platform.Platform
import co.xenastudios.core.common.scheduler.global
import co.xenastudios.core.common.text.Component

/** The admin subcommands the core gives every plugin (ROADMAP.md, "Admin commands"). */
public enum class AdminSubcommand(
    /** Its word under the plugin's command: `reload`. */
    public val word: String,
    /** What it does, for the docs. */
    public val description: String,
) {
    /** Every plugin. */
    RELOAD("reload", "Reloads config.yml and the language files, and applies them."),

    /** Every plugin. */
    DEBUG("debug", "Checks the database, dependencies and platform, then prints a paste link for support."),

    /** Plugins with importers. */
    IMPORT("import", "Imports data from another plugin."),

    /** Plugins with a database. */
    MIGRATE("migrate", "Moves the data to another storage type."),

    /** Plugins that keep player data. */
    FORGET("forget", "Deletes everything kept about one player."),
}

/**
 * The admin subcommands, built once in the core, that each plugin mounts under its own root
 * command ([CommandBuilder.mount]): `/<plugin> reload` and `/<plugin> debug` always, and
 * `import`, `migrate` and `forget` when the plugin gives what they run on. Each needs
 * `<plugin>.admin.<subcommand>`, and `<plugin>.admin` grants them all, and [updates], the update
 * notices; [permissions] declares them, so a plugin lists it beside its own permissions.
 *
 * - `reload` runs [reloader] on the global thread, on the next tick (outside the command,
 *   since a reload registers commands again), and tells whoever asked how it went.
 * - `debug` runs [debug]'s health checks and shows them, then uploads its report (or writes
 *   it to a file) off the server's threads and gives the link.
 * - `import <source> [--dry-run]` runs one of [imports]' importers, completing their ids.
 * - `migrate <sqlite|mysql> [--force]` moves the data with [migration] (or what [makeMigration]
 *   makes), once confirmed.
 * - `forget <player>` deletes what [playerData] has about a player, by name or UUID, once
 *   confirmed.
 *
 * Replies are [co.xenastudios.core.common.i18n.CoreMessages], drawn by [text] in the reader's
 * language.
 *
 * [debug], [makeMigration] and [playerData] are made the first time `debug`, `migrate` or `forget` runs, not as the plugin
 * starts: few servers ever run them, and their classes (the report, its paste service, the
 * health checks) would otherwise load at every start (decisions/2026-11-25-a-lighter-core.md).
 * Pass each as an `object : () -> Debug { ... }` rather than a lambda: the JVM links a lambda
 * as it's made, loading the class it returns, which an object's method doesn't until it runs.
 */
public class AdminCommands(
    /** The plugin's id, which the permissions start with. */
    public val pluginId: String,
    /** The plugin's name, as messages show it: `xHomes`. */
    public val pluginName: String,
    private val platform: Platform,
    private val reloader: Reloader,
    /** Makes what `debug` checks and reports, once, as it first runs. By default, only that tasks run where they should. */
    private val debug: () -> Debug = object : () -> Debug {
        override fun invoke() = Debug(platform, pluginName, listOf(HealthChecks.threading(platform)))
    },
    /** The plugin's importers, for `import`; `null` if it has none. */
    private val imports: Imports? = null,
    /** How the plugin's database moves, for `migrate`; `null` if it has no database. */
    private val migration: StorageMigration? = null,
    /**
     * Makes [migration] the first time `migrate` runs, instead: its table declarations and the
     * migration's classes then don't load as the plugin starts. Ignored when [migration] is given.
     */
    private val makeMigration: (() -> StorageMigration)? = null,
    /** Makes what the plugin keeps per player, for `forget`, once, as it first runs; `null` if it keeps nothing. */
    private val playerData: (() -> PlayerDataRegistry)? = null,
    /** Draws the replies for each reader. */
    private val text: AdminText = AdminText.ENGLISH,
) {
    /** The subcommands, in the order they're listed. */
    public val subcommands: List<AdminSubcommand> = AdminSubcommand.entries.filter {
        when (it) {
            AdminSubcommand.RELOAD, AdminSubcommand.DEBUG -> true
            AdminSubcommand.IMPORT -> imports != null
            AdminSubcommand.MIGRATE -> migration != null || makeMigration != null
            AdminSubcommand.FORGET -> playerData != null
        }
    }

    private val declared = object : PermissionSet(pluginId) {}

    private var report: Debug? = null
    private var registry: PlayerDataRegistry? = null
    private var madeMigration: StorageMigration? = migration

    // Made on first use. A command runs on its source's thread, so two may race: each makes its
    // own and one is kept, which is harmless.
    private fun report(): Debug = report ?: debug().also { report = it }

    private fun registry(make: () -> PlayerDataRegistry): PlayerDataRegistry = registry ?: make().also { registry = it }

    // Unlike the others, one is kept for good once made: it knows whether a move is running.
    private fun migration(): StorageMigration = locked(this) { madeMigration ?: makeMigration!!().also { madeMigration = it } }

    /** `<plugin>.admin`, which grants every admin subcommand's permission. */
    public val admin: Permission

    private val bySubcommand: Map<AdminSubcommand, Permission>

    /**
     * `<plugin>.admin.update`: told about a newer version as they join (the core's
     * [co.xenastudios.core.common.update.UpdateChecker]). Granted by [admin], not a subcommand.
     */
    public val updates: Permission

    init {
        val nodes = subcommands.associateWith { "$pluginId.admin.${it.word}" }
        val update = "$pluginId.admin.update"
        admin = declared.declare(
            "$pluginId.admin", "Every admin subcommand of $pluginName, and its update notices.", PermissionDefault.OP,
            (nodes.values + update).associateWith { true }, builtIn = true,
        )
        bySubcommand = subcommands.associateWith { sub ->
            declared.declare(nodes.getValue(sub), "Use /$pluginId ${sub.word}.", PermissionDefault.OP, emptyMap(), builtIn = true)
        }
        updates = declared.declare(update, "Hear about newer versions of $pluginName when joining.", PermissionDefault.OP, emptyMap(), builtIn = true)
    }

    /** The admin permissions: `<plugin>.admin`, one per subcommand, then `<plugin>.admin.update`. */
    public val permissions: PermissionSet get() = declared

    /** The permission [subcommand] needs. */
    public fun permission(subcommand: AdminSubcommand): Permission =
        bySubcommand[subcommand] ?: throw IllegalArgumentException("/$pluginId has no ${subcommand.word}")

    internal fun declare(root: List<String>): List<CommandNode> = subcommands.map { sub ->
        CommandBuilder(root + sub.word, sub.description, permission(sub), emptyList(), builtIn = true).apply {
            when (sub) {
                AdminSubcommand.RELOAD, AdminSubcommand.DEBUG -> executes(Handler(sub))
                AdminSubcommand.IMPORT -> {
                    val source = argument("source", ImportSource(imports!!), "The plugin to import from.")
                    val dryRun = optional("dry-run", ArgumentTypes.choice(DRY_RUN), "Counts what would be imported, changing nothing.")
                    executes(Handler(sub, source, dryRun))
                }
                AdminSubcommand.MIGRATE -> {
                    val to = argument("to", ArgumentTypes.choice("sqlite", "mysql"), "The storage type to move the data to.")
                    val force = optional("force", ArgumentTypes.choice(FORCE), "Replaces what the target database already has.")
                    confirm()
                    executes(Handler(sub, to, force))
                }
                AdminSubcommand.FORGET -> {
                    checkNotNull(playerData)
                    val player = argument("player", ArgumentTypes.playerNameOrUuid, "The player whose data is deleted, online or not.")
                    confirm()
                    executes(Handler(sub, player))
                }
            }
        }.build()
    }

    /**
     * Each subcommand's handler, one class told apart by [sub] rather than a lambda each: the JVM
     * makes a class of every lambda where it's first made, as each plugin starts
     * (decisions/2026-11-25-a-lighter-core.md). [args] are the subcommand's own arguments, in order.
     */
    private inner class Handler(private val sub: AdminSubcommand, private vararg val args: Argument<String>) : CommandHandler {
        override fun run(context: CommandContext) {
            val runs = runs()
            when (sub) {
                AdminSubcommand.RELOAD -> runs.reload(context.source)
                AdminSubcommand.DEBUG -> runs.debug(context.source, report())
                AdminSubcommand.IMPORT -> runs.import(context, imports!!, context[args[0]], context.getOrNull(args[1]) != null)
                AdminSubcommand.MIGRATE -> runs.migrate(context, migration(), context[args[0]], context.getOrNull(args[1]) != null)
                AdminSubcommand.FORGET -> runs.forget(context.source, registry(playerData!!), context[args[0]])
            }
        }
    }

    // What the subcommands do, made as the first one runs: few servers run them, and their code
    // would otherwise load as every plugin starts (decisions/2026-11-25-a-lighter-core.md).
    private var runs: AdminRuns? = null

    private fun runs(): AdminRuns = runs ?: AdminRuns(pluginId, pluginName, platform, reloader, text).also { runs = it }

    /** `import`'s first argument: the id of a registered importer, completed from them. */
    private class ImportSource(private val imports: Imports) : ArgumentType<String> {
        override val name: String get() = "choice"
        override val choices: List<String> get() = imports.ids

        override fun parse(input: String, source: CommandSource): Outcome<String, ArgumentError> =
            imports.ids.firstOrNull { it.equals(input, ignoreCase = true) }?.let { Outcome.Ok(it) }
                ?: Outcome.Err(ArgumentError.NotAChoice(imports.ids))
    }

    private companion object {
        const val DRY_RUN = "--dry-run"
        const val FORCE = "--force"
    }
}

/**
 * Reloads a plugin, for `/<plugin> reload`: reads its config and language files again and
 * applies them. Called on the global thread.
 */
public fun interface Reloader {
    /** Reloads, and says how it went. */
    public fun reload(): ReloadReport
}

/**
 * How a reload went: [problems] with the files (each already logged), the modules [on] after
 * it, and those that [failed] with why.
 */
public class ReloadReport(
    public val problems: List<String>,
    public val on: List<String>,
    public val failed: Map<String, ModuleStatus.Failed>,
) {
    /** The report in English, as plain lines; `/<plugin> reload` draws it from the lang files ([CoreMessages.reloadDone]). */
    public fun english(pluginName: String): Component {
        val lines = mutableListOf("Reloaded $pluginName: ${on.size} ${if (on.size == 1) "module" else "modules"} on.")
        problems.forEach { lines += "Problem: $it" }
        failed.forEach { (key, failure) -> lines += "Module $key is off: ${failure.reason}" }
        return Component.text(lines.joinToString("\n"))
    }
}

/**
 * The usual reload: [reloadFiles] reads the config and language files again (and returns the
 * problems found), then [modules] is synced to the modules the new config [wanted]s: new ones
 * turned on, gone ones off, the rest reloaded in place or replaced ([Module.reload]). The
 * plugin rebuilds its command tree and syncs its [CommandRegistrar] in [reloadFiles] too, so
 * command changes apply.
 */
public class ModuleReloader(
    private val modules: ModuleSet,
    private val reloadFiles: () -> List<String>,
    private val wanted: () -> Map<String, () -> Module>,
) : Reloader {
    override fun reload(): ReloadReport {
        val problems = reloadFiles()
        val now = wanted()
        modules.sync(now)
        // Only the modules still wanted: one that failed before and is now off by config isn't news.
        return ReloadReport(problems, modules.active, modules.failed.filterKeys { it in now })
    }
}

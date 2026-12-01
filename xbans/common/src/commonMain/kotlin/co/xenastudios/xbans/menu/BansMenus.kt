package co.xenastudios.xbans.menu

import co.xenastudios.core.api.Pending
import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.map
import co.xenastudios.core.api.pendingOf
import co.xenastudios.core.common.Outcome
import co.xenastudios.core.common.command.CommandSource
import co.xenastudios.core.common.config.Config
import co.xenastudios.core.common.i18n.CoreMessages
import co.xenastudios.core.common.i18n.Language
import co.xenastudios.core.common.i18n.MessageKey
import co.xenastudios.core.common.menu.Choice
import co.xenastudios.core.common.menu.Flow
import co.xenastudios.core.common.menu.FlowContext
import co.xenastudios.core.common.menu.FlowKey
import co.xenastudios.core.common.menu.FlowKit
import co.xenastudios.core.common.menu.Flows
import co.xenastudios.core.common.menu.Icon
import co.xenastudios.core.common.menu.ListControl
import co.xenastudios.core.common.menu.ListScreen
import co.xenastudios.core.common.menu.MenuMessages
import co.xenastudios.core.common.menu.MenuText
import co.xenastudios.core.common.menu.Menus
import co.xenastudios.core.common.menu.PickedPlayer
import co.xenastudios.core.common.menu.PlayerDirectory
import co.xenastudios.core.common.menu.Steps
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.common.text.Markup
import co.xenastudios.core.common.text.Placeholder
import co.xenastudios.xbans.Args
import co.xenastudios.xbans.Commands
import co.xenastudios.xbans.Done
import co.xenastudios.xbans.Power
import co.xenastudios.xbans.XBansMenuMessages
import co.xenastudios.xbans.XBansMessages
import co.xenastudios.xbans.XBansPlugin
import co.xenastudios.xbans.api.PunishmentType
import co.xenastudios.xbans.config.XBansConfig
import co.xenastudios.xbans.config.XBansMenusConfig
import co.xenastudios.xbans.date
import co.xenastudios.xbans.fill
import co.xenastudios.xbans.model.Entry
import co.xenastudios.xbans.model.Length
import co.xenastudios.xbans.of
import co.xenastudios.xbans.reply
import co.xenastudios.xbans.store.alts
import co.xenastudios.xbans.store.newest
import co.xenastudios.xbans.store.record
import co.xenastudios.xbans.store.reportList
import co.xenastudios.xbans.Reports
import co.xenastudios.xbans.send
import co.xenastudios.core.api.onSettled
import kotlin.concurrent.Volatile
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds

/**
 * xBans' menus (decisions/2026-11-30-xbans-menus.md): `/punish`, `/history`, `/alts`, on the
 * core's shared flows. Made the first time one opens, never as the server starts.
 *
 * A menu has no rules of its own. Every confirm builds the [Args] the matching command would
 * read and goes through the same [co.xenastudios.xbans.Actions] entry as that command, as the
 * viewer, at the moment it's confirmed: the command's permission, the template's, the staff
 * limits and weights, the ladder, the events, the announcements and the network all come from
 * there. What a screen greys out is a hint that saves a click; the confirm decides.
 */
internal class BansMenus(private val plugin: XBansPlugin) {
    private val server get() = plugin.server
    private val config: Config get() = plugin.config

    /** The platform's chest menus; `null` on a proxy, Minestom or Hytale, where the menus name their command instead. */
    private val menus: Menus? = server.menus()

    @Volatile
    private var loaded: Config? = null

    /** `menus.yml`, read when the first menu opens and again after a reload. */
    val settings: Config get() = loaded ?: plugin.menusFile().also { loaded = it }

    private val text = Words(this)

    val flows: Flows = Flows(FlowKit(menus, plugin.platform.scheduler, text, { XBansMenusConfig.screens.style(settings) }, log = plugin.log))

    // Who the player picker lists: who's online, as the server shows them to the viewer (vanish).
    private val directory = PlayerDirectory.of(
        { server.online().mapNotNull { player -> server.name(player)?.let { PickedPlayer(player, it) } } },
        plugin.cache,
    ) { viewer, target -> server.canSee(viewer, target) ?: (plugin.cache?.isVanished(target) != true) }

    /** `/xbans reload`: every menu closes, so nothing picked before it is applied after; `menus.yml` is read again. */
    fun reloaded() {
        flows.closeAll()
        loaded = null
    }

    /** The plugin stopping: every menu and question closes. */
    fun stop() {
        flows.closeAll()
        menus?.closeAll()
    }

    // ---- words ----

    /** [message] for [viewer], as a menu line. */
    fun line(viewer: PlayerRef, message: MessageKey, vararg placeholders: Pair<String, Any>): Component =
        line(plugin.texts.language(viewer), message, placeholders.toList())

    private fun line(language: Language, message: MessageKey, placeholders: List<Pair<String, Any>>): Component {
        val translations = plugin.texts.translations
        // xBans' chat messages start with <prefix>; a menu line has none.
        val text = translations.text(own(message), language).removePrefix("<prefix>").trimStart()
        if (text.isBlank()) return Component.EMPTY
        return Markup.parse(text, translations.theme.tags, legacy = true).render(plugin.texts.fill(placeholders, language))
    }

    /** Why [done] didn't go ahead, for [viewer], or `null` if it did (its announcement tells them). */
    fun why(viewer: PlayerRef, done: Done?): Component? {
        val language = plugin.texts.language(viewer)
        return when (done) {
            is Done.Made, is Done.Lifted -> null
            is Done.Refused -> line(language, done.message, done.placeholders + (done.entry?.let { plugin.texts.of(it, plugin.now()) } ?: emptyList()))
            Done.Cancelled -> line(language, XBansMessages.cancelled, emptyList())
            Done.NotReady -> line(language, XBansMessages.notReady, emptyList())
            is Done.Failed, null -> line(language, XBansMessages.failed, emptyList())
        }
    }

    /** The viewer as the commands see a player who typed one: their permissions read as they are now. */
    fun source(viewer: PlayerRef): CommandSource = Viewer(plugin, viewer)

    private class Viewer(private val plugin: XBansPlugin, override val player: PlayerRef) : CommandSource {
        override val name: String get() = plugin.server.name(player) ?: player.toString()

        override fun hasPermission(node: String): Boolean = plugin.server.hasPermission(player, node)

        override fun reply(message: Component) = plugin.server.send(player, message)
    }

    private class Words(private val menus: BansMenus) : MenuText {
        override fun line(viewer: PlayerRef, message: MessageKey, placeholders: Map<String, Placeholder>): Component =
            menus.line(viewer, message, *placeholders.map { it.key to (it.value as Any) }.toTypedArray())

        override fun send(viewer: PlayerRef, message: MessageKey, placeholders: Map<String, Placeholder>) {
            val texts = menus.plugin.texts
            texts.translations.render(own(message), texts.language(viewer), placeholders)?.let { menus.plugin.server.send(viewer, it) }
        }
    }

    private fun item(key: co.xenastudios.core.common.config.ConfigKey<String>): String = settings[key]

    // ---- /punish ----

    /** What `/punish`'s second step picked: a template by name, or Custom (`null`), with the newest id the record had seen. */
    class What(val template: String?, val newest: Long) {
        override fun equals(other: Any?): Boolean = other is What && other.template == template

        override fun hashCode(): Int = template.hashCode()
    }

    val punish: Flow by lazy { punishFlow() }

    private fun punishFlow(): Flow = Flow.build("/" + XBansConfig.commands.ban.command + " <player> [template] [reason]", { ctx ->
        val target = ctx.picks[TARGET]
        if (target == null) line(ctx.viewer, XBansMenuMessages.punishTitleNone) else line(ctx.viewer, XBansMenuMessages.punishTitle, "player" to target.name)
    }) {
        step(Steps.player(TARGET, { line(it.viewer, XBansMenuMessages.stepPlayer) }, directory))
        pick(WHAT, { line(it.viewer, XBansMenuMessages.stepWhat) }) { ctx -> whatFor(ctx) }
        choose(TYPE, { line(it.viewer, XBansMenuMessages.stepType) }, skip = { it[WHAT]?.template != null }) { ctx -> types(ctx) }
        step(
            Steps.duration(
                DURATION, { line(it.viewer, XBansMenuMessages.stepDuration) },
                presets = { settings[XBansMenusConfig.punish.durations].filter { !it.permanent }.map { it.millis.milliseconds } },
                limit = { ctx -> cap(ctx, kindOf(ctx.picks[TYPE]).type) },
                skip = { it[WHAT]?.template != null || !kindOf(it[TYPE]).temp },
            ),
        )
        step(
            Steps.reason(
                REASON, { line(it.viewer, XBansMenuMessages.stepReason) },
                presets = { settings[XBansMenusConfig.punish.reasons] }, required = false,
                skip = { it[WHAT]?.template != null },
            ),
        )
        choose(ANNOUNCE, { line(it.viewer, XBansMenuMessages.stepSilent) }) { ctx -> announce(ctx) }
        choose(SCOPE, { line(it.viewer, XBansMenuMessages.stepScope) }, skip = { !network() || typeOf(it) == PunishmentType.WARN || typeOf(it) == PunishmentType.KICK }) { ctx -> scopes(ctx) }
        confirm { ctx -> confirm(ctx) }
    }

    private fun network(): Boolean = config[XBansConfig.network.enabled]

    private fun typeOf(picks: co.xenastudios.core.common.menu.Picks): PunishmentType? {
        val template = picks[WHAT]?.template
        if (template != null) return config[XBansConfig.templates][template]?.type
        return picks[TYPE]?.let { kindOf(it).type }
    }

    /** Opens `/punish` for [source]'s player, with [name]'s player picked when given. */
    fun openPunish(source: CommandSource, name: String?) {
        val viewer = source.player ?: return plugin.texts.reply(source, CoreMessages.commandPlayersOnly)
        if (name == null) {
            flows.start(viewer, punish)
            return
        }
        plugin.actions().resolve(source, name, ips = false, ids = false) { target ->
            val id = target.id ?: return@resolve
            plugin.platform.scheduler.run(Where.on(viewer)) { punishFor(viewer, PickedPlayer(id, target.name)) }
        }
    }

    fun punishFor(viewer: PlayerRef, player: PickedPlayer): Boolean = flows.start(viewer, punish, TARGET.picked(player, Component.text(player.name)))

    // The player's record, their history and alts, each template with what it gives them now, and Custom.
    private fun whatFor(ctx: FlowContext): Pending<List<Choice<What>>> {
        val viewer = ctx.viewer
        val target = ctx.picks[TARGET] ?: return pendingOf(emptyList())
        val backend = plugin.backend ?: return pendingOf(listOf(Choice.shown(Icon("minecraft:barrier", name = line(viewer, XBansMessages.notReady)))))
        val now = plugin.now()
        val templates = config[XBansConfig.templates]
        // Read here, on the viewer's thread: what the viewer may do, as hints. The confirm checks again.
        val source = source(viewer)
        val power = Power.of(source, config, server)
        val refusals = templates.mapValues { (name, template) ->
            commandRefusal(source, Commands.Kind(template.type.name.lowercase(), template.type, false, false))
                ?: template.permissionFor(name).takeIf { !source.hasPermission(it) }?.let { line(viewer, XBansMenuMessages.needs, "permission" to it) }
        }
        val history = config[XBansConfig.commands.history.permission].let { it.isEmpty() || source.hasPermission(it) } && config[XBansConfig.commands.history.enabled]
        val alts = config[XBansConfig.ips.enabled] && config[XBansConfig.commands.alts.enabled] &&
            config[XBansConfig.commands.alts.permission].let { it.isEmpty() || source.hasPermission(it) }
        val since = templates.mapValues { (_, t) -> if (t.expireLadder.permanent) 0L else now - t.expireLadder.millis }
        val local = if (server.proxy) null else plugin.serverName
        val ban = backend.active.ban(target.player, null, local, now)
        val mute = backend.active.mute(target.player, null, local, now)
        return backend.record(target.player, since, now - 90.days.inWholeMilliseconds, now).map { read ->
            val record = (read as? Outcome.Ok)?.value
            val out = ArrayList<Choice<What>>()
            val lore = ArrayList<Component>()
            if (server.isOnline(target.player)) {
                lore += line(viewer, MenuMessages.online)
            } else {
                lore += record?.lastSeen?.let { line(viewer, XBansMenuMessages.recordOffline, "date" to plugin.texts.date(it)) } ?: line(viewer, XBansMenuMessages.recordNeverSeen)
            }
            ban?.let { lore += line(plugin.texts.language(viewer), XBansMenuMessages.recordBan, plugin.texts.of(it, now)) }
            mute?.let { lore += line(plugin.texts.language(viewer), XBansMenuMessages.recordMute, plugin.texts.of(it, now)) }
            if (record != null) {
                lore += line(viewer, XBansMenuMessages.recordWarnings, "count" to record.warnings)
                lore += line(viewer, XBansMenuMessages.recordRecent, "count" to record.recent)
            }
            out += Choice.shown(Icon.head(target.player, target.name, lore = lore))
            out += Choice.action(Icon(item(XBansMenusConfig.items.history), name = line(viewer, XBansMenuMessages.history), lore = listOf(line(viewer, XBansMenuMessages.historyHint)))) { c ->
                history(c.viewer, target, 0) { back -> punishFor(back.viewer, target) }
            }.refusing(if (history) null else line(viewer, XBansMenuMessages.needs, "permission" to config[XBansConfig.commands.history.permission]))
            if (config[XBansConfig.ips.enabled]) {
                out += Choice.action(Icon(item(XBansMenusConfig.items.alts), name = line(viewer, XBansMenuMessages.alts), lore = listOf(line(viewer, XBansMenuMessages.altsHint)))) { c ->
                    alts(c.viewer, target) { back -> punishFor(back.viewer, target) }
                }.refusing(if (alts) null else line(viewer, XBansMenuMessages.needs, "permission" to config[XBansConfig.commands.alts.permission]))
            }
            val newest = record?.newest ?: Long.MAX_VALUE
            val icons = settings[XBansMenusConfig.items.templates]
            for ((name, template) in templates) {
                val ladder = template.ladder.ifEmpty { listOf(Length.PERMANENT) }
                val count = record?.ladder?.get(name) ?: 0
                val length = ladder[minOf(count, ladder.size - 1)]
                val kind = Commands.Kind(template.type.name.lowercase(), template.type, false, template.ip)
                val gives = line(viewer, XBansMenuMessages.what, "type" to typeWord(viewer, kind), "length" to lengthWord(viewer, length, template.type))
                val refused = refusals[name] ?: overLimit(viewer, power, template.type, length, templateLength = true)
                val icon = Icon(
                    icons[name] ?: typeItem(kind), name = Component.text(name),
                    lore = listOf(
                        line(viewer, XBansMenuMessages.templateGives, "what" to gives),
                        line(viewer, XBansMenuMessages.templateCount, "count" to count + 1, "template" to name),
                        line(viewer, XBansMenuMessages.templateReason, "reason" to template.reason),
                    ),
                )
                out += Choice(What(name, newest), icon, Component.text(name)).refusing(refused)
            }
            out += Choice(
                What(null, newest),
                Icon(item(XBansMenusConfig.items.custom), name = line(viewer, XBansMenuMessages.custom), lore = listOf(line(viewer, XBansMenuMessages.customHint))),
                line(viewer, XBansMenuMessages.custom),
            )
            out
        }
    }

    // Custom's types: each greyed out with why when its command is off or not the viewer's.
    private fun types(ctx: FlowContext): List<Choice<String>> {
        val source = source(ctx.viewer)
        val ips = config[XBansConfig.ips.enabled]
        return KINDS.filter { ips || !it.ip }.map { kind ->
            val word = typeWord(ctx.viewer, kind)
            Choice(kind.name, Icon(typeItem(kind), name = word), word).refusing(commandRefusal(source, kind))
        }
    }

    private fun commandRefusal(source: CommandSource, kind: Commands.Kind): Component? {
        val viewer = source.player!!
        val section = Commands.section(kind)
        if (!config[section.enabled]) return line(viewer, XBansMenuMessages.off, "command" to "/" + section.command)
        val node = config[section.permission]
        if (node.isNotEmpty() && !source.hasPermission(node)) return line(viewer, XBansMenuMessages.needs, "permission" to node)
        return null
    }

    private fun cap(ctx: FlowContext, type: PunishmentType): Duration? {
        val power = Power.of(source(ctx.viewer), config, server) ?: return null
        return power.cap(type)?.millis?.milliseconds
    }

    private fun overLimit(viewer: PlayerRef, power: Power?, type: PunishmentType, length: Length, templateLength: Boolean): Component? {
        if (power == null || templateLength && power.bypassTemplates) return null
        val cap = power.cap(type) ?: return null
        return if (length > cap) line(viewer, MenuMessages.overLimit, "limit" to cap.shown()) else null
    }

    private fun announce(ctx: FlowContext): List<Choice<String>> {
        val viewer = ctx.viewer
        val silentFirst = config[XBansConfig.punishing.silentByDefault]
        val public = Choice(PUBLIC, Icon(item(XBansMenusConfig.items.public), name = line(viewer, XBansMenuMessages.publicly), lore = listOf(line(viewer, XBansMenuMessages.publicHint)), glow = !silentFirst), line(viewer, XBansMenuMessages.publicly))
        val silent = Choice(SILENT, Icon(item(XBansMenusConfig.items.silent), name = line(viewer, XBansMenuMessages.silent), lore = listOf(line(viewer, XBansMenuMessages.silentHint)), glow = silentFirst), line(viewer, XBansMenuMessages.silent))
        val node = plugin.permissions.extraSilent.node
        val extra = Choice(EXTRA_SILENT, Icon(item(XBansMenusConfig.items.extraSilent), name = line(viewer, XBansMenuMessages.extraSilent), lore = listOf(line(viewer, XBansMenuMessages.extraSilentHint))), line(viewer, XBansMenuMessages.extraSilent))
            .refusing(if (server.hasPermission(viewer, node)) null else line(viewer, XBansMenuMessages.needs, "permission" to node))
        return if (silentFirst) listOf(silent, public, extra) else listOf(public, silent, extra)
    }

    // On a network: every server or this one. The config's default needs nothing; the other needs xbans.scope, as server: does.
    private fun scopes(ctx: FlowContext): List<Choice<String>> {
        val viewer = ctx.viewer
        val node = plugin.permissions.scope.node
        val may = server.hasPermission(viewer, node)
        val globalFirst = config[XBansConfig.scopes.defaultScope] == XBansConfig.DefaultScope.GLOBAL
        val needs = line(viewer, XBansMenuMessages.needs, "permission" to node)
        val everywhere = Choice(EVERYWHERE, Icon(item(XBansMenusConfig.items.everywhere), name = line(viewer, XBansMenuMessages.everywhere)), line(viewer, XBansMenuMessages.everywhere))
            .refusing(if (globalFirst || may) null else needs)
        val hereWord = line(viewer, XBansMenuMessages.here, "server" to plugin.serverName)
        val here = Choice(HERE, Icon(item(XBansMenusConfig.items.here), name = hereWord), hereWord).refusing(if (!globalFirst || may) null else needs)
        return if (globalFirst) listOf(everywhere, here) else listOf(here, everywhere)
    }

    /**
     * The confirm: what `/ban Steve hacking -s` (or `/tempmute Steve 1d -p spam`) would read, through
     * the same entry, as the viewer, now.
     */
    private fun confirm(ctx: FlowContext): Pending<Component?> {
        val viewer = ctx.viewer
        val picks = ctx.picks
        val target = picks[TARGET] ?: return pendingOf(line(viewer, XBansMessages.failed))
        val what = picks[WHAT] ?: return pendingOf(line(viewer, XBansMessages.failed))
        val name = what.template
        var length: Length? = null
        val kind = if (name != null) {
            val template = config[XBansConfig.templates][name] ?: return pendingOf(line(viewer, XBansMenuMessages.templateGone, "template" to name))
            base(template.type)
        } else {
            val picked = kindOf(picks[TYPE])
            val duration = picks[DURATION]
            if (picked.temp && duration != null && !duration.isInfinite()) length = Length(duration.inWholeMilliseconds)
            // A temporary one picked as permanent is the permanent command's.
            if (picked.temp && length == null) KINDS.first { it.type == picked.type && !it.temp && it.ip == picked.ip } else picked
        }
        val announce = picks[ANNOUNCE]
        // The scope typed only when it isn't the default, as a command without server: is.
        val globalDefault = config[XBansConfig.scopes.defaultScope] == XBansConfig.DefaultScope.GLOBAL
        val scope = when (picks[SCOPE]) {
            EVERYWHERE -> if (globalDefault) null else "*"
            HERE -> if (globalDefault) "local" else null
            else -> null
        }
        val args = Args(
            if (kind.type == PunishmentType.KICK) target.name else target.player.toString(),
            silent = announce == SILENT, extraSilent = announce == EXTRA_SILENT, publicFlag = announce == PUBLIC,
            ip = false, scope = scope, length = length, template = name, reason = picks[REASON]?.takeIf { it.isNotBlank() }, badLength = null,
        )
        return plugin.actions().punish(source(viewer), kind, args, newerThan = what.newest).map { done -> why(viewer, done) }
    }

    private fun typeWord(viewer: PlayerRef, kind: Commands.Kind): Component = line(viewer, when (kind.name) {
        "tempban" -> XBansMenuMessages.typeTempBan
        "ipban", "tempipban" -> XBansMenuMessages.typeIpBan
        "mute" -> XBansMenuMessages.typeMute
        "tempmute" -> XBansMenuMessages.typeTempMute
        "ipmute", "tempipmute" -> XBansMenuMessages.typeIpMute
        "warn" -> XBansMenuMessages.typeWarn
        "kick" -> XBansMenuMessages.typeKick
        else -> if (kind.type == PunishmentType.MUTE) XBansMenuMessages.typeMute else XBansMenuMessages.typeBan
    })

    private fun lengthWord(viewer: PlayerRef, length: Length, type: PunishmentType): Component = when {
        type == PunishmentType.KICK -> Component.EMPTY
        length.permanent -> line(viewer, MenuMessages.permanent)
        else -> Component.text(length.shown())
    }

    private fun typeItem(kind: Commands.Kind): String {
        val i = XBansMenusConfig.items
        return item(when (kind.name) {
            "tempban" -> i.tempban
            "ipban", "tempipban" -> i.ipban
            "mute" -> i.mute
            "tempmute" -> i.tempmute
            "ipmute", "tempipmute" -> i.ipmute
            "warn" -> i.warn
            "kick" -> i.kick
            else -> if (kind.type == PunishmentType.MUTE) (if (kind.ip) i.ipmute else i.mute) else if (kind.ip) i.ipban else i.ban
        })
    }

    // ---- /history ----

    /** Opens `/history`'s menu for [source]'s player, about [name]. */
    fun openHistory(source: CommandSource, name: String) {
        val viewer = source.player ?: return
        plugin.actions().resolve(source, name, ips = false, ids = false) { target ->
            val id = target.id ?: return@resolve
            plugin.platform.scheduler.run(Where.on(viewer)) { history(viewer, PickedPlayer(id, target.name), 0, null) }
        }
    }

    /** [target]'s punishments, newest first, with the [filter]'s type or in force only; an active one the viewer may lift, lifted from here. */
    fun history(viewer: PlayerRef, target: PickedPlayer, filter: Int, back: ((FlowContext) -> Unit)?): Boolean {
        val type = FILTER_TYPES.getOrNull(filter)
        val activeOnly = filter == FILTER_ACTIVE
        val filterIcon = Icon(
            item(XBansMenusConfig.items.filter),
            name = line(viewer, XBansMenuMessages.filter, "what" to line(viewer, FILTER_WORDS[filter])),
            lore = listOf(line(viewer, XBansMenuMessages.filterHint)),
        )
        val slot = settings[XBansMenusConfig.lookups.filterSlot]
        val screen = ListScreen<Entry>(
            line(viewer, XBansMenuMessages.historyTitle, "player" to target.name),
            choices = { ctx -> entries(ctx.viewer, target, type, activeOnly) },
            controls = listOf(ListControl(slot, filterIcon) { ctx -> history(ctx.viewer, target, (filter + 1) % FILTER_WORDS.size, back) }),
            back = back,
        ) { ctx, choice, _ ->
            val entry = choice.value ?: return@ListScreen
            lift(ctx.viewer, entry)
        }
        return flows.list(viewer, screen, "/" + XBansConfig.commands.history.command + " " + target.name)
    }

    private fun entries(viewer: PlayerRef, target: PickedPlayer, type: PunishmentType?, activeOnly: Boolean): Pending<List<Choice<Entry>>> {
        val backend = plugin.backend ?: return pendingOf(emptyList())
        val source = source(viewer)
        // Who may lift what, as hints: the command's permission, read here on the viewer's thread.
        val lifts = HashMap<PunishmentType, Boolean>()
        for (each in listOf(PunishmentType.BAN, PunishmentType.MUTE, PunishmentType.WARN)) {
            val section = Commands.revokeSection(each)
            lifts[each] = config[section.enabled] && config[section.permission].let { it.isEmpty() || source.hasPermission(it) }
        }
        val language = plugin.texts.language(viewer)
        return backend.newest(target.player, type, HISTORY_LIMIT).map { read ->
            val now = plugin.now()
            val entries = (read as? Outcome.Ok)?.value.orEmpty().filter { !activeOnly || it.active(now) }
            entries.map { entry ->
                val placeholders = plugin.texts.of(entry, now)
                val active = entry.active(now)
                val liftable = active && lifts[entry.type] == true
                val lore = arrayListOf(
                    line(language, XBansMenuMessages.entryReason, placeholders),
                    line(language, XBansMenuMessages.entryBy, placeholders),
                )
                if (entry.type.lasts) lore += line(language, XBansMenuMessages.entryLength, placeholders)
                if (network()) lore += line(language, XBansMenuMessages.entryScope, placeholders)
                if (liftable) lore += line(language, XBansMenuMessages.entryLift, emptyList())
                val kind = Commands.Kind(entry.type.name.lowercase(), entry.type, false, entry.punishment.ipBased)
                val icon = Icon(if (active || !entry.type.lasts) typeItem(kind) else item(XBansMenusConfig.items.ended), name = line(language, XBansMenuMessages.entry, placeholders), lore = lore, glow = active)
                val label = line(language, XBansMenuMessages.entry, placeholders)
                if (liftable) Choice(entry, icon, label, words = entry.punishment.reason + " " + entry.punishment.staffName) else Choice(null, icon, label)
            }
        }
    }

    // Lifting one from /history: a reason, then the confirm, through the same entry as /unban #id.
    private fun lift(viewer: PlayerRef, entry: Entry) {
        val id = entry.id
        val section = Commands.revokeSection(entry.type)
        val flow = Flow.build("/" + section.command + " #" + id + " [reason]", { ctx -> line(ctx.viewer, XBansMenuMessages.liftTitle, "id" to id.toString()) }) {
            step(Steps.reason(REASON, { line(it.viewer, XBansMenuMessages.stepReason) }, presets = { settings[XBansMenusConfig.punish.revokeReasons] }, required = false))
            confirm { ctx ->
                val args = Args("#$id", false, false, false, false, null, null, null, ctx.picks[REASON]?.takeIf { it.isNotBlank() }, null)
                plugin.actions().revoke(source(ctx.viewer), entry.type, args).map { done -> why(ctx.viewer, done) }
            }
        }
        flows.start(viewer, flow)
    }

    // ---- /alts ----

    /** Opens `/alts`' menu for [source]'s player, about [name]. */
    fun openAlts(source: CommandSource, name: String) {
        val viewer = source.player ?: return
        plugin.actions().resolve(source, name, ips = false, ids = false) { target ->
            val id = target.id ?: return@resolve
            plugin.platform.scheduler.run(Where.on(viewer)) { alts(viewer, PickedPlayer(id, target.name), null) }
        }
    }

    /** The accounts sharing an IP with [target], each with its state; clicking one opens its `/punish`. */
    fun alts(viewer: PlayerRef, target: PickedPlayer, back: ((FlowContext) -> Unit)?): Boolean {
        val screen = ListScreen<PickedPlayer>(
            line(viewer, XBansMenuMessages.altsTitle, "player" to target.name),
            choices = { ctx -> altChoices(ctx.viewer, target) },
            back = back,
        ) { ctx, choice, _ ->
            val alt = choice.value ?: return@ListScreen
            punishFor(ctx.viewer, alt)
        }
        return flows.list(viewer, screen, "/" + XBansConfig.commands.alts.command + " " + target.name)
    }

    private fun altChoices(viewer: PlayerRef, target: PickedPlayer): Pending<List<Choice<PickedPlayer>>> {
        val backend = plugin.backend ?: return pendingOf(emptyList())
        val punishNode = config[XBansConfig.commands.punish.permission]
        val mayPunish = config[XBansConfig.commands.punish.enabled] && (punishNode.isEmpty() || server.hasPermission(viewer, punishNode))
        return backend.alts(target.player, null).map { read ->
            val now = plugin.now()
            val local = if (server.proxy) null else plugin.serverName
            (read as? Outcome.Ok)?.value.orEmpty().filter { it.id != null && it.id != target.player }.map { alt ->
                val id = alt.id!!
                val state = when {
                    backend.active.ban(id, null, local, now) != null -> XBansMessages.altBanned
                    backend.active.mute(id, null, local, now) != null -> XBansMessages.altMuted
                    server.isOnline(id) -> XBansMessages.altOnline
                    else -> XBansMessages.altOffline
                }
                val lore = listOf(line(viewer, state), if (mayPunish) line(viewer, XBansMenuMessages.altPunish) else Component.EMPTY).filter { it != Component.EMPTY }
                val player = PickedPlayer(id, alt.name)
                val icon = Icon.head(id, alt.name, lore = lore)
                if (mayPunish) Choice(player, icon, Component.text(alt.name)) else Choice(null, icon, Component.text(alt.name))
            }
        }
    }

    // ---- /report and /reports ----

    private val reportFlow: Flow by lazy {
        Flow.build("/" + XBansConfig.commands.report.command + " <player> <reason>", { ctx ->
            val target = ctx.picks[TARGET]
            if (target == null) line(ctx.viewer, XBansMenuMessages.reportTitleNone) else line(ctx.viewer, XBansMenuMessages.reportTitle, "player" to target.name)
        }) {
            step(Steps.player(TARGET, { line(it.viewer, XBansMenuMessages.stepPlayer) }, directory))
            step(Steps.reason(REASON, { line(it.viewer, XBansMenuMessages.stepReason) }, presets = { config[XBansConfig.reports.reasons] }, required = true))
            // What /report <player> <reason> does, as the viewer.
            confirm { ctx ->
                val target = ctx.picks[TARGET]!!
                plugin.reports().report(source(ctx.viewer), target.player.toString(), ctx.picks[REASON].orEmpty()).map { done -> done?.let { why(ctx.viewer, it) } }
            }
        }
    }

    /** `/report [player]` without a reason: the reasons from the config, or one typed, then the confirm. */
    fun openReport(source: CommandSource, name: String?) {
        val viewer = source.player ?: return
        if (name == null) {
            flows.start(viewer, reportFlow)
            return
        }
        plugin.actions().resolve(source, name, ips = false, ids = false) { target ->
            val id = target.id ?: return@resolve
            plugin.platform.scheduler.run(Where.on(viewer)) { flows.start(viewer, reportFlow, TARGET.picked(PickedPlayer(id, target.name), Component.text(target.name))) }
        }
    }

    /** `/reports`: the open reports, newest first (or the closed ones); clicking one says what can be done with it. */
    fun openReports(source: CommandSource) {
        val viewer = source.player ?: return
        reports(viewer, closed = false)
    }

    fun reports(viewer: PlayerRef, closed: Boolean): Boolean {
        val filterIcon = Icon(
            item(XBansMenusConfig.items.filter),
            name = line(viewer, XBansMenuMessages.filter, "what" to line(viewer, if (closed) XBansMenuMessages.filterClosed else XBansMenuMessages.filterOpen)),
            lore = listOf(line(viewer, XBansMenuMessages.filterHint)),
        )
        val screen = ListScreen<co.xenastudios.xbans.api.Report>(
            line(viewer, XBansMenuMessages.reportsTitle),
            choices = { ctx -> reportChoices(ctx.viewer, closed) },
            controls = listOf(ListControl(settings[XBansMenusConfig.lookups.filterSlot], filterIcon) { ctx -> reports(ctx.viewer, !closed) }),
        ) { ctx, choice, _ ->
            val report = choice.value ?: return@ListScreen
            reportActions(ctx.viewer, report)
        }
        return flows.list(viewer, screen, "/" + XBansConfig.commands.reports.command + " list")
    }

    private fun reportChoices(viewer: PlayerRef, closed: Boolean): Pending<List<Choice<co.xenastudios.xbans.api.Report>>> {
        val backend = plugin.backend ?: return pendingOf(emptyList())
        val language = plugin.texts.language(viewer)
        return backend.reportList(closed, Reports.LIMIT).map { read ->
            (read as? Outcome.Ok)?.value.orEmpty().map { report ->
                val placeholders = plugin.reports().placeholders(report)
                val lore = arrayListOf(
                    line(language, XBansMenuMessages.reportsReason, placeholders),
                    line(language, XBansMenuMessages.reportsBy, placeholders),
                    line(language, XBansMenuMessages.reportsWhere, placeholders),
                )
                report.claimedByName?.let { lore += line(language, XBansMenuMessages.reportsClaimed, listOf("staff" to it)) }
                if (!report.isOpen) lore += line(language, XBansMenuMessages.reportsClosedBy, placeholders)
                if (report.isOpen) lore += line(language, XBansMenuMessages.reportsHint, emptyList())
                val name = line(language, XBansMenuMessages.reportsEntry, placeholders)
                val icon = Icon.head(report.target, report.targetName, name = name, lore = lore)
                if (report.isOpen) Choice(report, icon, name, words = report.targetName + " " + report.reporterName + " " + report.reason) else Choice(null, icon, name)
            }
        }
    }

    // One open report: teleport to them, claim it, close it (with a note), or punish them through /punish.
    private fun reportActions(viewer: PlayerRef, report: co.xenastudios.xbans.api.Report) {
        val placeholders = arrayOf<Pair<String, Any>>("player" to report.targetName, "id" to report.id.toString())
        val choices = listOf(
            Choice(TELEPORT, Icon("minecraft:ender_pearl", name = line(viewer, XBansMenuMessages.reportTeleport, *placeholders))),
            Choice(CLAIM, Icon("minecraft:name_tag", name = line(viewer, XBansMenuMessages.reportClaim))),
            Choice(CLOSE, Icon("minecraft:lime_dye", name = line(viewer, XBansMenuMessages.reportClose))),
            Choice(PUNISH, Icon(item(XBansMenusConfig.items.ban), name = line(viewer, XBansMenuMessages.reportPunish, *placeholders))),
        )
        val screen = ListScreen<String>(
            line(viewer, XBansMenuMessages.reportActions, *placeholders),
            choices = { pendingOf(choices) },
            searchable = false,
            back = { ctx -> reports(ctx.viewer, closed = false) },
        ) { ctx, choice, _ ->
            val who = ctx.viewer
            when (choice.value) {
                TELEPORT -> {
                    menus?.viewing(who)?.close()
                    // The viewer's own /tp, with their own permission.
                    if (!server.runAs(who, "tp " + report.targetName)) plugin.texts.send(who, XBansMenuMessages.reportCantTeleport, "player" to report.targetName)
                }
                CLAIM -> plugin.reports().claim(source(who), report.id).onSettled { done, _ ->
                    if (done != null) plugin.actions().tell(source(who), done)
                    plugin.platform.scheduler.run(Where.on(who)) { reports(who, closed = false) }
                }
                CLOSE -> closeReport(who, report)
                PUNISH -> punishFor(who, PickedPlayer(report.target, report.targetName))
            }
        }
        flows.list(viewer, screen, "/" + XBansConfig.commands.reports.command + " list")
    }

    // Closing a report: a note (or none), then the confirm, as /reports close <id> [note].
    private fun closeReport(viewer: PlayerRef, report: co.xenastudios.xbans.api.Report) {
        val flow = Flow.build("/" + XBansConfig.commands.reports.command + " close " + report.id + " [note]", { ctx -> line(ctx.viewer, XBansMenuMessages.reportCloseTitle, "id" to report.id.toString()) }) {
            step(Steps.reason(REASON, { line(it.viewer, XBansMenuMessages.reportNote) }, presets = { settings[XBansMenusConfig.punish.closeNotes] }, required = false))
            confirm { ctx ->
                plugin.reports().close(source(ctx.viewer), report.id, ctx.picks[REASON]).map { done -> done?.let { why(ctx.viewer, it) } }
            }
        }
        flows.start(viewer, flow)
    }

    companion object {
        private const val TELEPORT = "teleport"
        private const val CLAIM = "claim"
        private const val CLOSE = "close"
        private const val PUNISH = "punish"

        /**
         * xBans' own copy of a core menu word ([MenuMessages], `core.menu.*`), which is what its
         * `lang/` files and translations hold (decisions/2026-11-30-xbans-menus.md); xBans' own as they are.
         */
        fun own(message: MessageKey): MessageKey = if (message.bundle === XBansMessages) message else XBansMessages.catalog[message.key] ?: message

        val TARGET = FlowKey<PickedPlayer>("player")
        val WHAT = FlowKey<What>("what")
        val TYPE = FlowKey<String>("type")
        val DURATION = FlowKey<Duration>("duration")
        val REASON = FlowKey<String>("reason")
        val ANNOUNCE = FlowKey<String>("announce")
        val SCOPE = FlowKey<String>("scope")

        const val PUBLIC = "public"
        const val SILENT = "silent"
        const val EXTRA_SILENT = "extra-silent"
        const val EVERYWHERE = "everywhere"
        const val HERE = "here"

        /** At most this many of a player's punishments in `/history`'s menu, newest first; the command pages through all. */
        const val HISTORY_LIMIT = 360

        /** `/punish`'s Custom types, by the command each is. */
        val KINDS: List<Commands.Kind> = listOf(
            Commands.Kind("ban", PunishmentType.BAN, false, false),
            Commands.Kind("tempban", PunishmentType.BAN, true, false),
            Commands.Kind("ipban", PunishmentType.BAN, false, true),
            Commands.Kind("mute", PunishmentType.MUTE, false, false),
            Commands.Kind("tempmute", PunishmentType.MUTE, true, false),
            Commands.Kind("ipmute", PunishmentType.MUTE, false, true),
            Commands.Kind("warn", PunishmentType.WARN, false, false),
            Commands.Kind("kick", PunishmentType.KICK, false, false),
        )

        fun kindOf(name: String?): Commands.Kind = KINDS.firstOrNull { it.name == name } ?: KINDS[0]

        fun base(type: PunishmentType): Commands.Kind = KINDS.first { it.type == type && !it.temp && !it.ip }

        // /history's filters in turn: everything, each type, in force only.
        private val FILTER_TYPES = listOf(null, PunishmentType.BAN, PunishmentType.MUTE, PunishmentType.WARN, PunishmentType.KICK)
        private const val FILTER_ACTIVE = 5
        private val FILTER_WORDS = listOf(
            XBansMenuMessages.filterAll, XBansMenuMessages.filterBans, XBansMenuMessages.filterMutes,
            XBansMenuMessages.filterWarnings, XBansMenuMessages.filterKicks, XBansMenuMessages.filterActive,
        )
    }
}

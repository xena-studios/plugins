package co.xenastudios.xstats.minestom

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.api.WorldRef
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.text.Component
import co.xenastudios.core.minestom.MinestomPlatform
import co.xenastudios.core.minestom.MinestomRenderer
import co.xenastudios.core.minestom.MinestomWorlds
import co.xenastudios.core.minestom.onlinePlayer
import co.xenastudios.core.minestom.ref
import co.xenastudios.xstats.BoardHost
import co.xenastudios.xstats.store.Store
import net.minestom.server.coordinate.Pos
import net.minestom.server.entity.Entity
import net.minestom.server.entity.EntityType
import net.minestom.server.entity.metadata.display.AbstractDisplayMeta
import net.minestom.server.entity.metadata.display.TextDisplayMeta
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.floor
import net.kyori.adventure.text.Component as AdventureComponent

/**
 * Leaderboards in the world on Minestom, as text displays (`EntityType.TEXT_DISPLAY` with its
 * [TextDisplayMeta]), no hologram library: Fabric's and Sponge's boards, made simpler by Minestom
 * saving no entities. A board's display is made in its instance (the world a board names: the
 * name the program gave it, else its UUID) the first time its text is shown after a start, kept
 * here by the board's id, and taken away when the board is removed or the server stops; there's
 * nothing saved with a chunk to find again or clean up. Placing one loads its chunk, as Minestom
 * does for any entity. All of it on the server thread.
 */
internal class MinestomBoards(private val platform: MinestomPlatform) : BoardHost {
    // Each board's display, by the board's id.
    private val displays = ConcurrentHashMap<Int, Entity>()

    private val texts = ConcurrentHashMap<Int, AdventureComponent>()

    private val waiting = ConcurrentHashMap.newKeySet<Int>()

    @Volatile
    private var rows: Set<Int> = emptySet()

    override fun spot(player: PlayerRef): Store.BoardRow? {
        val online = onlinePlayer(player) ?: return null
        val instance = online.instance ?: return null
        val at = online.position
        return Store.BoardRow(0, instance.ref.name, floor(at.x()) + 0.5, floor(at.y()) + 2.5, floor(at.z()) + 0.5, 0f, "", "")
    }

    override fun hasWorld(world: String): Boolean = MinestomWorlds.find(WorldRef.of(world)) != null

    override fun show(row: Store.BoardRow, text: Component) {
        texts[row.id] = MinestomRenderer.draw(text)
        if (!waiting.add(row.id)) return
        platform.scheduler.run(Where.Global) {
            waiting.remove(row.id)
            place(row)
        }
    }

    private fun place(row: Store.BoardRow) {
        val text = texts[row.id] ?: return
        val instance = MinestomWorlds.find(WorldRef.of(row.world)) ?: return
        val shown = displays[row.id]
        if (shown != null && !shown.isRemoved && shown.instance === instance) {
            shown.editEntityMeta(TextDisplayMeta::class.java) { it.text = text }
            return
        }
        shown?.remove()
        val display = Entity(EntityType.TEXT_DISPLAY)
        display.setNoGravity(true)
        display.editEntityMeta(TextDisplayMeta::class.java) { meta ->
            // It turns to face whoever looks, upright.
            meta.billboardRenderConstraints = AbstractDisplayMeta.BillboardConstraints.VERTICAL
            meta.text = text
        }
        displays[row.id] = display
        display.setInstance(instance, Pos(row.x, row.y, row.z, row.yaw, 0f))
    }

    override fun remove(row: Store.BoardRow) {
        texts.remove(row.id)
        platform.scheduler.run(Where.Global) { displays.remove(row.id)?.remove() }
    }

    override fun listen(rows: List<Store.BoardRow>) {
        val ids = rows.mapTo(HashSet()) { it.id }
        this.rows = ids
        // A board gone (removed on another server of the network, or by a reload): its display too.
        platform.scheduler.run(Where.Global) {
            for (id in displays.keys.toList()) if (id !in this.rows) displays.remove(id)?.remove()
        }
    }

    /** Every display taken away, as the server stops. */
    fun close() {
        for (id in displays.keys.toList()) displays.remove(id)?.remove()
        texts.clear()
    }
}

package co.xenastudios.xteleport.hytale

import co.xenastudios.xteleport.BlockKind
import kotlin.math.PI
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * What xTeleport makes of Hytale's blocks and rotations, the parts of its Hytale adapter that need
 * no running server. No client joins a server in CI; booting runs a real /rtp search.
 */
class HytaleTeleportServerTest {
    private fun has(kind: Int, flag: Int) = kind and flag == flag

    @Test
    fun blocks() {
        assertEquals(BlockKind.AIR, HytaleTeleportServer.kindOf(solid = false, damage = 0, fluid = null, fluidDamage = 0))
        val stone = HytaleTeleportServer.kindOf(solid = true, damage = 0, fluid = null, fluidDamage = 0)
        assertTrue(has(stone, BlockKind.SOLID) && has(stone, BlockKind.FULL))
        assertFalse(has(stone, BlockKind.HURTS))
        // Thorns and the like: a block that deals damage.
        assertTrue(has(HytaleTeleportServer.kindOf(solid = false, damage = 2, fluid = null, fluidDamage = 0), BlockKind.HURTS))
        val water = HytaleTeleportServer.kindOf(solid = false, damage = 0, fluid = "Water_Source", fluidDamage = 0)
        assertTrue(has(water, BlockKind.WATER) && has(water, BlockKind.LIQUID))
        assertFalse(has(water, BlockKind.HURTS))
        // Lava by its damage, or by its name.
        assertTrue(has(HytaleTeleportServer.kindOf(solid = false, damage = 0, fluid = "Lava_Source", fluidDamage = 0), BlockKind.HURTS))
        assertTrue(has(HytaleTeleportServer.kindOf(solid = false, damage = 0, fluid = "Poison", fluidDamage = 5), BlockKind.HURTS))
    }

    @Test
    fun rotationsAreRadiansInHytalesOrder() {
        val turn = HytaleTeleportServer.rotation(yaw = 180f, pitch = 30f)
        assertEquals(PI.toFloat(), turn.yaw(), 1e-6f)
        assertEquals((PI / 6).toFloat(), turn.pitch(), 1e-6f)
        assertEquals(180f, HytaleTeleportServer.degrees(PI.toFloat()), 1e-4f)
    }

    @Test
    fun whatHytaleHasnt() {
        assertFalse(HytaleTeleportServer.FEATURES.actionBar)
        assertFalse(HytaleTeleportServer.FEATURES.spawnOnJoin)
        assertEquals("world", HytaleTeleportServer.MAIN)
        assertEquals(320, HytaleTeleportServer.HEIGHT)
    }
}

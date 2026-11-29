/**
 * The world hooks' mixins (DECISIONS.md, "The world hooks"): each marks what's happening around
 * one of Minecraft's methods (a player using an item, an explosion, an entity's tick) for
 * {@link co.xenastudios.core.neoforge.world.WorldPoints}, or hands it a change. A method's start
 * always pushes one entry and its end pops one, so the two pair up with nothing carried between
 * them: Forge 1.20.1 has no MixinExtras, whose {@code @Share} platform-fabric's copies use for
 * that. A handler that hands over a change reads {@code WorldPoints.heard} first. Only mixins in
 * this package: Mixin loads it as its own.
 */
package co.xenastudios.core.neoforge.mixin;

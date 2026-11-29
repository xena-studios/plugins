package co.xenastudios.xlimbo.velocity;

import co.xenastudios.core.loader.velocity.VelocityBootstrap;

/** The main class: the core's Java shim for Velocity, pointed at xLimbo's Kotlin entry point. */
public final class XLimboVelocityBootstrap extends VelocityBootstrap {
    @Override
    protected String entryPoint() {
        return "co.xenastudios.xlimbo.velocity.XLimboVelocity";
    }
}

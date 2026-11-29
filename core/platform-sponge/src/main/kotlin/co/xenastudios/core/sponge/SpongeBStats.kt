package co.xenastudios.core.sponge

import org.spongepowered.plugin.PluginContainer
import java.nio.file.Path

/**
 * bStats' Sponge [org.bstats.sponge.Metrics] for [platform]'s plugin under [serviceId]
 * ([SpongePlatform.metrics]), made as its Guice factory would be: with the plugin's container,
 * its logger and Sponge's shared `config/` folder, where bStats keeps `bStats/config.conf`.
 * A class of its own, so a jar without bStats fails as this is made, where that's caught.
 */
internal class SpongeBStats(platform: SpongePlatform, serviceId: Int) : AutoCloseable {
    private val metrics: org.bstats.sponge.Metrics

    init {
        val container = platform.bootstrap.container
        val factory = org.bstats.sponge.Metrics.Factory::class.java
            .getDeclaredConstructor(PluginContainer::class.java, org.apache.logging.log4j.Logger::class.java, Path::class.java)
            .apply { isAccessible = true }
            .newInstance(container, container.logger(), platform.configRoot)
        metrics = factory.make(serviceId)
    }

    override fun close() {
        metrics.shutdown()
    }
}

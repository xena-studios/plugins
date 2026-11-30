package co.xenastudios.core.hytale

/**
 * bStats' Hytale [org.bstats.hytale.Metrics] for [bootstrap]'s plugin under [serviceId]
 * ([HytalePlatform.metrics]). A class of its own, so a jar without bStats fails as this is made,
 * where that's caught.
 */
internal class HytaleBStats(bootstrap: HytaleBootstrap, serviceId: Int) : AutoCloseable {
    private val metrics = org.bstats.hytale.Metrics(bootstrap, serviceId)

    override fun close() {
        metrics.shutdown()
    }
}

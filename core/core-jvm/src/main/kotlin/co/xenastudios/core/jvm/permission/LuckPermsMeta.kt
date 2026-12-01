package co.xenastudios.core.jvm.permission

import co.xenastudios.core.api.PlayerRef
import co.xenastudios.core.common.permission.PlayerMeta
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import java.util.UUID
import kotlin.concurrent.Volatile
import kotlin.uuid.toJavaUuid

/**
 * Meta values from LuckPerms' own API, on any platform LuckPerms runs on (Bukkit, Fabric,
 * NeoForge, Forge, Sponge, Velocity, BungeeCord, and the ports to others): the user's cached meta,
 * which LuckPerms keeps for every online player and works out from their groups by weight.
 *
 * Through reflection on LuckPerms' public interfaces, so no plugin needs LuckPerms' API to build
 * or to load: a server without LuckPerms never loads this class past [find]. The API is found
 * through the class loader that can see LuckPerms ([find]'s `loader`): on Bukkit, LuckPerms'
 * own plugin's, as a plugin's loader sees only the plugins it depends on.
 */
public class LuckPermsMeta private constructor(
    private val provider: Method,
    private val userManager: Method,
    private val getUser: Method,
    private val cachedData: Method,
    private val metaData: Method,
    private val metaValue: Method,
) : PlayerMeta {

    // LuckPerms' API object, once it's there: LuckPermsProvider.get() throws until it's enabled.
    @Volatile
    private var api: Any? = null

    override fun value(player: PlayerRef, key: String): String? = value(player.uuid.toJavaUuid(), key)

    /** [uuid]'s meta value for [key], or `null` if none is set, they aren't loaded (offline), or LuckPerms isn't enabled. */
    public fun value(uuid: UUID, key: String): String? = try {
        val luckPerms = api ?: provider.invoke(null).also { api = it }
        val user = getUser.invoke(userManager.invoke(luckPerms), uuid) ?: return null
        metaValue.invoke(metaData.invoke(cachedData.invoke(user)), key) as String?
    } catch (e: InvocationTargetException) {
        // LuckPerms not enabled yet (or any longer): no value, as for a server without it.
        if (e.cause is IllegalStateException) null else throw e.cause ?: e
    }

    public companion object {
        private const val API = "net.luckperms.api"

        /**
         * LuckPerms' meta through [loader], or `null` if LuckPerms isn't there (or its API is too
         * old to have `CachedMetaData.getMetaValue`, which 5.0 added).
         */
        @JvmStatic
        public fun find(loader: ClassLoader?): LuckPermsMeta? = try {
            fun type(name: String): Class<*> = Class.forName("$API.$name", false, loader)
            val luckPerms = type("LuckPerms")
            val users = type("model.user.UserManager")
            val user = type("model.user.User")
            val data = type("cacheddata.CachedDataManager")
            val meta = type("cacheddata.CachedMetaData")
            LuckPermsMeta(
                type("LuckPermsProvider").getMethod("get"),
                luckPerms.getMethod("getUserManager"),
                users.getMethod("getUser", UUID::class.java),
                user.getMethod("getCachedData"),
                data.getMethod("getMetaData"),
                meta.getMethod("getMetaValue", String::class.java),
            )
        } catch (e: ClassNotFoundException) {
            null
        } catch (e: NoSuchMethodException) {
            null
        } catch (e: LinkageError) {
            null
        }

        /**
         * [first]'s value where it has one, else [then]'s: a platform's own meta (Sponge's options,
         * Fabric's option API) with LuckPerms' API behind it.
         */
        @JvmStatic
        public fun either(first: PlayerMeta, then: PlayerMeta?): PlayerMeta =
            if (then == null) first else PlayerMeta { player, key -> first.value(player, key) ?: then.value(player, key) }
    }
}


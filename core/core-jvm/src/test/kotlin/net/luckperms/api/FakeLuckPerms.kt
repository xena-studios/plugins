// A stand-in for LuckPerms' API, with the same names, for LuckPermsMetaTest: only the methods
// LuckPermsMeta calls, as LuckPerms 5 declares them.
package net.luckperms.api

import net.luckperms.api.cacheddata.CachedDataManager
import net.luckperms.api.cacheddata.CachedMetaData
import net.luckperms.api.model.user.User
import net.luckperms.api.model.user.UserManager
import java.util.UUID

interface LuckPerms {
    fun getUserManager(): UserManager
}

class LuckPermsProvider {
    companion object {
        /** Each user's meta, by uuid; `null` until "LuckPerms" is enabled, when get() throws as LuckPerms' does. */
        @Volatile
        var users: Map<UUID, Map<String, String>>? = null

        @JvmStatic
        fun get(): LuckPerms {
            val all = users ?: throw IllegalStateException("The LuckPerms API isn't loaded yet!")
            return object : LuckPerms {
                override fun getUserManager(): UserManager = object : UserManager {
                    override fun getUser(uniqueId: UUID): User? = all[uniqueId]?.let { meta ->
                        object : User {
                            override fun getCachedData(): CachedDataManager = object : CachedDataManager {
                                override fun getMetaData(): CachedMetaData = object : CachedMetaData {
                                    override fun getMetaValue(key: String): String? = meta[key]
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

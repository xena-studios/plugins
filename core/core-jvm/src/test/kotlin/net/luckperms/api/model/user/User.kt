package net.luckperms.api.model.user

import net.luckperms.api.cacheddata.CachedDataManager
import java.util.UUID

interface User {
    fun getCachedData(): CachedDataManager
}

interface UserManager {
    fun getUser(uniqueId: UUID): User?
}

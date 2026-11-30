package net.luckperms.api.cacheddata

interface CachedDataManager {
    fun getMetaData(): CachedMetaData
}

interface CachedMetaData {
    fun getMetaValue(key: String): String?
}

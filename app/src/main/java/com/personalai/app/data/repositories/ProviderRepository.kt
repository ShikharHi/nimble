package com.personalai.app.data.repositories

import com.personalai.app.ApiConfig
import com.personalai.app.AppDb
import com.personalai.app.SecretStore
import com.personalai.app.data.preferences.AppPreferences

/** Provider profile storage; credentials are kept separately in Android Keystore-backed storage. */
class ProviderRepository(
    private val database: AppDb,
    private val secrets: SecretStore,
    private val preferences: AppPreferences
) {
    fun all(): List<ApiConfig> = database.providers()
    fun activeId(): String = preferences.getString("active_provider", "")
    fun setActiveId(id: String?) {
        if (id.isNullOrBlank()) preferences.remove("active_provider")
        else preferences.putString("active_provider", id)
    }
    fun activeConfig(): ApiConfig? {
        val id = activeId()
        if (id.isEmpty()) return null
        return database.providers().firstOrNull { it.id == id }?.also {
            it.token = secrets.get("token_$id")
        }
    }
    fun readToken(providerId: String?): String = secrets.get("token_${providerId.orEmpty()}")
    fun save(config: ApiConfig) {
        require(!config.id.isNullOrBlank()) { "Provider ID is required." }
        secrets.put("token_${config.id}", config.token)
        database.saveProvider(config)
    }
    fun delete(providerId: String?) {
        database.deleteProvider(providerId)
        if (!providerId.isNullOrBlank()) secrets.remove("token_$providerId")
        if (providerId != null && providerId == activeId()) setActiveId("")
    }
}

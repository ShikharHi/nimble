package com.personalai.app.data.repositories;

import com.personalai.app.ApiConfig;
import com.personalai.app.AppDb;
import com.personalai.app.SecretStore;
import com.personalai.app.data.preferences.AppPreferences;

import java.util.List;

/** Provider profile and encrypted credential persistence. UI code never reads tokens directly. */
public final class ProviderRepository {
    private final AppDb database;
    private final SecretStore secrets;
    private final AppPreferences preferences;

    public ProviderRepository(AppDb database, SecretStore secrets, AppPreferences preferences) {
        this.database = database;
        this.secrets = secrets;
        this.preferences = preferences;
    }

    public List<ApiConfig> all() {
        return database.providers();
    }

    public String activeId() {
        return preferences.getString("active_provider", "");
    }

    public void setActiveId(String id) {
        if (id == null || id.trim().isEmpty()) {
            preferences.remove("active_provider");
        } else {
            preferences.putString("active_provider", id);
        }
    }

    public ApiConfig activeConfig() throws Exception {
        String id = activeId();
        if (id.isEmpty()) return null;
        for (ApiConfig config : database.providers()) {
            if (id.equals(config.id)) {
                config.token = secrets.get("token_" + config.id);
                return config;
            }
        }
        return null;
    }

    public String readToken(String providerId) throws Exception {
        return secrets.get("token_" + providerId);
    }

    public void save(ApiConfig config) throws Exception {
        if (config == null || config.id == null || config.id.trim().isEmpty()) {
            throw new IllegalArgumentException("Provider ID is required.");
        }
        // Persist the credential in Keystore-backed storage, never in config_json.
        secrets.put("token_" + config.id, config.token);
        database.saveProvider(config);
    }

    public void delete(String providerId) {
        database.deleteProvider(providerId);
        secrets.remove("token_" + providerId);
        if (providerId != null && providerId.equals(activeId())) setActiveId("");
    }
}

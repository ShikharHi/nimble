package com.personalai.app;

import com.personalai.app.data.preferences.AppPreferences;
import com.personalai.app.data.repositories.ProviderRepository;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public final class ProviderRepositoryTest {
    private AppDb database;
    private ProviderRepository repository;

    @Before public void setUp() {
        RuntimeEnvironment.getApplication().deleteDatabase("personal_ai.db");
        database = new AppDb(RuntimeEnvironment.getApplication());
        AppPreferences preferences = new AppPreferences(RuntimeEnvironment.getApplication());
        preferences.remove("active_provider");
        repository = new ProviderRepository(database,
                new SecretStore(RuntimeEnvironment.getApplication()), preferences);
    }

    @After public void tearDown() {
        if (database != null) database.close();
        RuntimeEnvironment.getApplication().deleteDatabase("personal_ai.db");
    }

    @Test public void savesProfileAndPersistsActiveSelectionSeparately() throws Exception {
        ApiConfig config = new ApiConfig();
        config.id = "provider-one";
        config.name = "Local test provider";
        config.baseUrl = "http://127.0.0.1:11434/v1";
        config.model = "test-model";
        config.token = "";

        repository.save(config);
        repository.setActiveId(config.id);

        assertEquals("provider-one", repository.activeId());
        assertEquals(1, repository.all().size());
        assertEquals("Local test provider", repository.activeConfig().name);
        assertEquals("", repository.activeConfig().token);
    }

    @Test public void deletingActiveProviderRemovesProfileAndActivePointer() throws Exception {
        ApiConfig config = new ApiConfig();
        config.id = "provider-two";
        config.name = "Disposable";
        config.baseUrl = "https://example.com/v1";
        config.model = "test-model";
        config.token = "";
        repository.save(config);
        repository.setActiveId(config.id);

        repository.delete(config.id);

        assertEquals("", repository.activeId());
        assertEquals(0, repository.all().size());
        assertNull(repository.activeConfig());
    }
}

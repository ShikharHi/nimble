package com.personalai.app;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import com.personalai.app.ui.providers.ProvidersScreen;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, qualifiers = "w320dp-h480dp")
public final class ProvidersScreenTest {
    @Test public void emptyStateOffersProviderCreation() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        CapturingListener listener = new CapturingListener();
        ProvidersScreen screen = screen(activity, Collections.emptyList(), "", listener);

        assertNotNull(findText(screen.view(), "No providers connected"));
        findText(screen.view(), "Add your first provider").performClick();
        assertEquals(1, listener.adds);
    }

    @Test public void activeProviderIsMarkedAndOtherProviderCanBeSelected() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        ApiConfig active = provider("one", "Provider One");
        ApiConfig other = provider("two", "Provider Two");
        CapturingListener listener = new CapturingListener();
        ProvidersScreen screen = screen(activity, java.util.Arrays.asList(active, other), "one", listener);

        assertNotNull(findText(screen.view(), "IN USE"));
        findText(screen.view(), "Use").performClick();
        assertEquals("two", listener.usedId);
    }

    private ProvidersScreen screen(Activity activity, List<ApiConfig> providers, String active,
                                   CapturingListener listener) {
        return new ProvidersScreen(activity, 0xff212121, 0xff2a2a2a, 0xff424242,
                0xffeeeeee, 0xffaaaaaa, 0xffeeeeee, providers, active, listener);
    }

    private ApiConfig provider(String id, String name) {
        ApiConfig config = new ApiConfig();
        config.id = id;
        config.name = name;
        config.model = "test-model";
        config.baseUrl = "https://example.com/v1";
        return config;
    }

    private TextView findText(View view, String value) {
        if (view instanceof TextView && value.equals(((TextView) view).getText().toString())) {
            return (TextView) view;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                TextView found = findText(group.getChildAt(i), value);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static final class CapturingListener implements ProvidersScreen.Listener {
        int adds;
        String usedId;
        @Override public void onBack() {}
        @Override public void onAddProvider() { adds++; }
        @Override public void onUseProvider(ApiConfig config) { usedId = config.id; }
        @Override public void onEditProvider(ApiConfig config) {}
        @Override public void onMore(ApiConfig config) {}
    }
}

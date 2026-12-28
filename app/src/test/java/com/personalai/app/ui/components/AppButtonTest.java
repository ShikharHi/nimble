package com.personalai.app.ui.components;

import android.app.Activity;
import android.graphics.drawable.Drawable;
import android.widget.Button;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public final class AppButtonTest {
    @Test public void buttonsDoNotOverrideTheHeightChosenByTheirParent() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();

        Button chip = AppButton.text(activity, "All", v -> {}, 0xffeeeeee,
                0xff303030, 0xffeeeeee, 0xff555555);
        Button icon = AppButton.icon(activity, "Back", v -> {}, 0xffeeeeee,
                0xffeeeeee, 0xff303030, 0xff555555);

        assertEquals(0, chip.getMinimumHeight());
        assertEquals(0, icon.getMinimumHeight());
        assertEquals(0, chip.getMinimumWidth());
        assertEquals(0, icon.getMinimumWidth());
    }

    @Test public void iconButtonHasARealSizedDrawableAndAccessibleLabel() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();

        Button button = AppButton.icon(activity, "Back", v -> {}, 0xffeeeeee,
                0xffeeeeee, 0xff303030, 0xff555555);

        Drawable drawable = button.getCompoundDrawables()[1];
        assertNotNull(drawable);
        assertEquals(Math.round(21 * activity.getResources().getDisplayMetrics().density),
                drawable.getBounds().width());
        assertEquals("Back", button.getContentDescription());
    }
}

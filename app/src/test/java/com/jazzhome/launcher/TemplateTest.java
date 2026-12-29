package com.jazzhome.launcher;

import static org.junit.Assert.*;

import android.app.Application;
import android.view.View;
import java.util.ArrayList;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = {26, 33})
public class TemplateTest {
    /** Presses the button that carries this name; the name itself is only a part of it. */
    private static void press(View root, String label) {
        ArrayList<View> found = new ArrayList<>();
        root.findViewsWithText(found, label, View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION);
        for (View v : found) if (label.contentEquals(v.getContentDescription()) && v.performClick()) return;
        fail("no key " + label);
    }

    @Test public void templateButtonsWork() {
        Application app = RuntimeEnvironment.getApplication();
        for (int i = 1; i < ThemedHome.NAMES.length; i++) {
            Prefs.of(app).edit().clear().putInt("template", i).commit();
            MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
            View root = a.findViewById(android.R.id.content);
            for (String label : new String[] { "พักหน้าจอ", "ปรับแต่ง", "แอปทั้งหมด", "บ้าน", "ที่ทำงาน" }) { press(root, label); a.build(); }
            while (org.robolectric.Shadows.shadowOf(app).getNextStartedActivity() != null) { }
            Prefs.of(app).edit().putString("place_home", "13.700000,100.500000").commit();
            press(root, "บ้าน");
            assertEquals("google.navigation:q=13.700000,100.500000", org.robolectric.Shadows.shadowOf(a).getNextStartedActivity().getDataString());
            a.setOff();
            a.getSystemService(android.media.AudioManager.class).setStreamVolume(android.media.AudioManager.STREAM_MUSIC, 5, 0);
            press(root, "แสงจอ");
            a.toggleMute();
            assertTrue(a.muted());
            a.toggleMute();
            assertFalse(a.muted());
            assertEquals(5, a.loudness());
        }
    }
}

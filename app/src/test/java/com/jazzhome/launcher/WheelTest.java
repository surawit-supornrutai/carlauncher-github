package com.jazzhome.launcher;

import static org.junit.Assert.*;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import java.io.File;
import java.io.FileOutputStream;
import java.time.Duration;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowSystemClock;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = {26, 33})
public class WheelTest {
    @Test public void stepsGrowButNeverLookBackwards() {
        assertEquals(0, WheelView.step(0, 33), 0);
        assertEquals(5 / 3.6 / 1.92 * 360 * .033, WheelView.step(5, 33), 1.5); // true when slow
        float before = 0;
        for (int v = 1; v <= 200; v++) {
            float s = WheelView.step(v, 33);
            assertTrue(s >= before && s < 36);
            before = s;
        }
        assertTrue(WheelView.step(200, 100) < 36); // also on a unit that manages few frames
    }

    @Test public void turnsWithSpeedAndStopsWithoutNews() throws Exception {
        for (int side = 0; side < 3; side++) {
            CarView v = new CarView(RuntimeEnvironment.getApplication(), 0xFFE5203B, side, false);
            v.measure(View.MeasureSpec.makeMeasureSpec(900, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(520, View.MeasureSpec.EXACTLY));
            v.layout(0, 0, 900, 520);
            assertEquals(2, ((ViewGroup) v).getChildCount());
            Bitmap rest = shot(v);
            save(rest, side + "-rest");
            assertTrue(rest.sameAs(shot(v)));
            for (int i = 0; i < 20; i++) {
                v.roll(i < 10 ? 12 : 90);
                ShadowSystemClock.advanceBy(Duration.ofMillis(33));
                Bitmap b = shot(v);
                if (i > 2) assertFalse("side " + side + " frame " + i, b.sameAs(rest));
                save(b, side + "-" + i);
            }
            for (int i = 0; i < 100; i++) { ShadowSystemClock.advanceBy(Duration.ofMillis(100)); shot(v); } // GPS is gone
            Bitmap still = shot(v);
            ShadowSystemClock.advanceBy(Duration.ofMillis(500));
            assertTrue(still.sameAs(shot(v)));
        }
    }

    private static Bitmap shot(View v) {
        Bitmap b = Bitmap.createBitmap(900, 520, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(0xFF6A5A70);
        v.draw(c);
        return b;
    }

    private static void save(Bitmap b, String name) throws Exception {
        File f = new File("build/shots/wheel-" + android.os.Build.VERSION.SDK_INT + "-" + name + ".png");
        f.getParentFile().mkdirs();
        try (FileOutputStream o = new FileOutputStream(f)) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
    }
}

package com.jazzhome.launcher;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** The sums and the choice of gauges, without a screen. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class DialTest {
    private final android.app.Application app = RuntimeEnvironment.getApplication();

    @Test public void readsEveryAnswerByTheStandard() {
        assertEquals(35f, Obd.number("410F4B", "0F"), 0);
        assertEquals(-40f, Obd.number("410F00", "0F"), 0);
        assertEquals(100f, Obd.number("4111FF", "11"), 0);
        assertEquals(0f, Obd.number("410E80", "0E"), 0);
        assertEquals(-64f, Obd.number("410E00", "0E"), 0);
        assertEquals(0f, Obd.number("410680", "06"), 0);
        assertEquals(-100f, Obd.number("410700", "07"), 0);
        assertEquals(101f, Obd.number("410B65", "0B"), 0);
        assertEquals(60f, Obd.number("410D3C", "0D"), 0);
        assertEquals(2.56f, Obd.number("41100100", "10"), .001f);
        assertEquals(1f, Obd.number("41448000", "44"), 0);
        assertEquals(.45f, Obd.number("41145AFF", "14"), .001f);
        assertEquals(12.8f, Obd.number("415E0100", "5E"), .001f);
        assertNull(Obd.number("415E01", "5E")); // half an answer is none
        assertNull(Obd.number("NO DATA", "0F"));
    }

    @Test public void readsTheSameValuesAsTheGaugeInTheCar() {
        assertEquals(1f, Obd.number("412480006000", "24"), 0);
        assertEquals(1f, Obd.number("413480008000", "34"), 0);
        assertEquals(82f, Obd.number("4167037A6F", "67"), 0);
        assertEquals(71f, Obd.radiator("4167037A6F"), 0);
        assertNull(Obd.radiator("4167017A00")); // only one sensor
        assertEquals(5f, Obd.number("009\r0:416803 2D 2E 00\r1:00000055555555", "68"), 0); // a real CR-V
        assertEquals(400f, Obd.number("413C1130", "3C"), .01f);
        assertEquals(33f, Obd.number("414649", "46"), 0);
    }

    private static Float fluid(String reply) { return Obd.fluid(reply, "222201"); }

    /** Answers of real cars, collected by OBDb/Honda-Fit. */
    @Test public void readsTheGearboxOfRealCars() {
        assertEquals(69f, Obd.fluid("027\r0:6223019E7FEF\r1:60000000031F00\r2:0000000B265200\r3:3119247C442B00\r4:64386D8D008446\r5:00000000005555", "222301"), 0); // Fit 2019, warm
        assertEquals(14f, Obd.fluid("027\r0:6223019E7FEF\r1:60000000032C00\r2:000000102A5400\r3:31194066462D00\r4:63A5368F00AE35\r5:00000000005555", "222301"), 0); // Fit 2018, cold
        assertEquals(29f, Obd.fluid("027\r0:622201FFFFFF\r1:8000000002F900\r2:00029F08245000\r3:31192F72321F92\r4:6381458E000000\r5:00000000005555", "222201"), 0); // Fit 2013
    }

    @Test public void gearboxAnswerMustBeWhole() {
        String good = "024\r0:622201000000\r1:00000000000000\r2:00000000000000\r3:00000000000000\r4:00005600000000\r5:00000000000000\r\r";
        assertEquals(46f, fluid(good), 0);
        assertEquals(46f, fluid(good.replace("0:622201", "0: 62 22 01 ")), 0);
        assertNull(fluid(good.replace("2:00000000000000\r", ""))); // a line is missing
        assertNull(fluid(good.replace("3:", "2:")));
        assertNull(fluid(good.replace("0:622201", "0:622203")));
        assertNull(fluid(good.replace("4:00005600", "4:0000FF00")));
        assertNull(fluid("012\r" + good)); // two answers in one
        assertNull(fluid("7F2231")); assertNull(fluid("NO DATA")); assertNull(fluid(""));
    }

    @Test public void learnsWhatTheCarTellsFromEveryComputer() {
        boolean[] c = new boolean[256];
        Obd.mark(c, 0, "410080000000\r410000000001\r\r", "00");
        assertTrue(c[1]);
        assertTrue(c[0x20]);
        assertFalse(c[2]);
        Obd.mark(c, 0x40, "414010000000", "40");
        assertTrue(c[0x44]);
        Obd.mark(c, 0x20, "NO DATA", "20");
        for (int i = 0x21; i <= 0x40; i++) assertFalse(c[i]);
    }

    @Test public void withoutAReaderOnlyGpsIsOffered() {
        Obd.stop();
        List<Dial> l = Dial.big(app);
        assertEquals(Dial.BIG, l.size());
        for (Dial d : l) assertFalse(d.name, d.engine());
        for (Dial d : Dial.all()) assertFalse(d.name, d.engine());
        for (Dial d : Dial.values()) if (d.engine()) assertNull(d.name, d.value()); // never a made-up number
        assertEquals(0, Dial.asks(l).length);
    }

    @Test public void choosingKeepsSixDifferentOnes() {
        assertEquals(Dial.SPEED, Dial.big(app).get(0));
        Dial.choose(app, 0, Dial.TOP); // on the page already: they change places
        List<Dial> l = Dial.big(app);
        assertEquals(Dial.TOP, l.get(0));
        assertEquals(Dial.SPEED, l.get(3));
        assertEquals(6, new java.util.HashSet<>(l).size());
    }

    @Test public void aStrangeSavedChoiceDoesNoHarm() {
        Prefs.of(app).edit().putString("dials_gps", "HEADING,NOTHING,HEADING,RPM,,TOP").commit();
        List<Dial> l = Dial.big(app);
        assertEquals(6, new java.util.HashSet<>(l).size());
        assertEquals(Dial.HEADING, l.get(0));
        for (Dial d : l) assertTrue(d.name, d.known());
    }

    @Test public void redIsForTheEngineOnly() {
        assertTrue(Dial.WATER.bad((float) Obd.HOT));
        assertFalse(Dial.WATER.bad(90f));
        assertTrue(Dial.RPM.bad(6.5f));
        assertTrue(Dial.VOLT.bad(11.5f));
        assertFalse(Dial.VOLT.bad(14.2f));
        assertFalse(Dial.WATER.bad(null));
        for (Dial d : Arrays.asList(Dial.SPEED, Dial.AVERAGE, Dial.TOP)) assertFalse(d.bad(300f)); // the owner wants no warning for speed
    }

    @Test public void wordsOnTheDials() {
        assertEquals("--", Dial.SPEED.text(null));
        assertEquals("เหนือ", Dial.HEADING.unit(359f));
        assertEquals("ตะวันออก", Dial.HEADING.unit(90f));
        assertEquals("2.0", Dial.RPM.text(2f));
    }

    @Test public void theOldChoiceOfTheMapIsKept() {
        assertEquals("", Prefs.startOpen(app));
        Prefs.of(app).edit().putBoolean("start_map", true).commit();
        assertEquals("maps", Prefs.startOpen(app));
        Prefs.of(app).edit().putString("start_open", "").commit();
        assertEquals("", Prefs.startOpen(app));
    }
}

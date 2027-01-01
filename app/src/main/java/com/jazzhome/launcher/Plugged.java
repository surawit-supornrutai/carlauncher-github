package com.jazzhome.launcher;

import android.app.Activity;
import android.os.Bundle;

/**
 * Never seen. Android starts it when a USB reader is plugged in, and with that lets this app use the cable without asking again:
 * in a car the power of the USB socket goes off with every stop.
 */
public final class Plugged extends Activity {
    @Override protected void onCreate(Bundle b) { super.onCreate(b); finish(); }
}

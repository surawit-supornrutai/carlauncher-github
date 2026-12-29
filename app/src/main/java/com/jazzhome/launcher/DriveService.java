package com.jazzhome.launcher;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.IBinder;

/** Keeps counting the trip while another app, such as a map, is on the screen. */
public class DriveService extends Service implements LocationListener {
    private boolean listening;

    @Override public int onStartCommand(Intent intent, int flags, int id) {
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("drive", "ทริป", NotificationManager.IMPORTANCE_LOW));
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        try {
            startForeground(1, new Notification.Builder(this, "drive").setSmallIcon(R.drawable.ic_nav)
                .setContentTitle("กำลังวัดความเร็วและระยะทาง").setContentIntent(open).build());
        } catch (RuntimeException e) { // Android refused, e.g. the permission was just taken away
            stopSelf();
            return START_NOT_STICKY;
        }
        Drive.load(this);
        Start.listen(this);
        if (!listening) {
            try {
                getSystemService(LocationManager.class).requestLocationUpdates(LocationManager.GPS_PROVIDER, 500, 0, this);
                listening = true;
            } catch (SecurityException | IllegalArgumentException e) { // no permission, or a unit without GPS
                stopSelf();
            }
        }
        return START_NOT_STICKY;
    }

    @Override public void onLocationChanged(Location l) { Drive.onFix(this, l); }
    // Android 8 to 10 call these and crash if they are missing.
    @Override public void onStatusChanged(String provider, int status, Bundle extras) { }
    @Override public void onProviderEnabled(String provider) { }
    @Override public void onProviderDisabled(String provider) { }

    @Override public void onDestroy() {
        getSystemService(LocationManager.class).removeUpdates(this);
        Drive.save(this);
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}

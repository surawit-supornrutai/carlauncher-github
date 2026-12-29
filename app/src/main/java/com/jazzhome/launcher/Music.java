package com.jazzhome.launcher;

import android.content.ComponentName;
import android.content.Context;
import android.graphics.Bitmap;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSession;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.provider.Settings;
import android.view.KeyEvent;
import java.util.List;

/** What is playing in any music app, and the buttons that control it. */
final class Music {
    private final Context context;
    private final ComponentName access;
    private MediaSession.Token shown;
    private MediaController watched;
    private boolean changed;
    /** Reading a song copies its cover picture, so do it only when the player says something changed. */
    private final MediaController.Callback onChange = new MediaController.Callback() {
        @Override public void onMetadataChanged(MediaMetadata m) { changed = true; }
    };
    boolean allowed, playing;
    String title, artist, player;
    Bitmap cover;
    long duration; // milliseconds, 0 when the player does not say

    Music(Context c) { context = c; access = new ComponentName(c, MusicAccess.class); }

    void refresh() {
        String on = Settings.Secure.getString(context.getContentResolver(), "enabled_notification_listeners");
        allowed = on != null && (":" + on + ":").contains(":" + access.flattenToString() + ":");
        MediaController c = pick();
        playing = c != null && isPlaying(c);
        if (c == null ? watched != null : watched == null || !c.getSessionToken().equals(watched.getSessionToken())) {
            if (watched != null) watched.unregisterCallback(onChange);
            if (c != null) c.registerCallback(onChange);
            watched = c;
            changed = true;
        }
        if (!changed) return;
        changed = false;
        title = artist = player = null;
        cover = null;
        duration = 0;
        if (c == null) return;
        player = c.getPackageName();
        MediaMetadata m = c.getMetadata();
        if (m == null) return;
        title = first(m.getString(MediaMetadata.METADATA_KEY_TITLE), m.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE));
        artist = first(m.getString(MediaMetadata.METADATA_KEY_ARTIST), m.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE));
        duration = Math.max(0, m.getLong(MediaMetadata.METADATA_KEY_DURATION));
        cover = m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
        if (cover == null) cover = m.getBitmap(MediaMetadata.METADATA_KEY_ART);
        if (cover == null) cover = m.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
    }

    /** The player that makes sound; else the one we showed last, so Play resumes what Pause stopped. */
    private MediaController pick() {
        if (!allowed) return null;
        List<MediaController> all;
        try { all = context.getSystemService(MediaSessionManager.class).getActiveSessions(access); }
        catch (SecurityException e) { return null; } // switched on, but Android has not connected it yet
        MediaController best = null;
        for (MediaController c : all) {
            if (isPlaying(c)) { best = c; break; }
            if (best == null || c.getSessionToken().equals(shown)) best = c;
        }
        shown = best == null ? null : best.getSessionToken();
        return best;
    }

    private static boolean isPlaying(MediaController c) {
        PlaybackState s = c.getPlaybackState();
        return s != null && (s.getState() == PlaybackState.STATE_PLAYING || s.getState() == PlaybackState.STATE_BUFFERING);
    }

    private static String first(String a, String b) { return a != null && !a.trim().isEmpty() ? a : b; }

    /** How far the song is, from 0 to 1, or -1 when unknown. */
    float progress() {
        PlaybackState s = watched == null ? null : watched.getPlaybackState();
        if (s == null || duration <= 0 || s.getPosition() < 0) return -1;
        long at = s.getPosition();
        if (s.getState() == PlaybackState.STATE_PLAYING) at += (long) ((android.os.SystemClock.elapsedRealtime() - s.getLastPositionUpdateTime()) * s.getPlaybackSpeed());
        return Math.max(0, Math.min(1, at / (float) duration));
    }

    void seek(float to) {
        PlaybackState s = watched == null ? null : watched.getPlaybackState();
        if (s != null && duration > 0 && (s.getActions() & PlaybackState.ACTION_SEEK_TO) != 0) watched.getTransportControls().seekTo((long) (to * duration));
    }

    void toggle() {
        MediaController c = pick();
        if (c == null) key(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
        else if (isPlaying(c)) c.getTransportControls().pause();
        else c.getTransportControls().play();
    }

    void skip(boolean forward) {
        MediaController c = pick();
        if (c == null) key(forward ? KeyEvent.KEYCODE_MEDIA_NEXT : KeyEvent.KEYCODE_MEDIA_PREVIOUS);
        else if (forward) c.getTransportControls().skipToNext();
        else c.getTransportControls().skipToPrevious();
    }

    /** Works without any permission: the same signal as a button on a headset. */
    private void key(int code) {
        AudioManager am = context.getSystemService(AudioManager.class);
        am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, code));
        am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, code));
    }
}

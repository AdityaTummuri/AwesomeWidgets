package com.adityatummuri.awesomewidgets.aw;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.media.session.MediaController;
import android.os.SystemClock;
import android.view.KeyEvent;

/** Minute ticks, system events and music buttons for the AwesomeWidgets presets. */
public final class AwReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context ctx, Intent intent) {
        String a = intent.getAction();
        PendingResult r = goAsync();
        if (AwWidgets.MUSIC.equals(a)) {
            music(ctx, intent.getStringExtra("cmd"));
            AwWidgets.refresh(ctx, AwWidgets.NEEDS_MUSIC, r::finish);
            return;
        }
        AwWidgets.refresh(ctx, 0, r::finish);
    }

    static void music(Context ctx, String cmd) {
        if (cmd == null) cmd = "PLAY_PAUSE";
        AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
        if (cmd.equals("VOLUME_UP") || cmd.equals("VOLUME_DOWN")) {
            am.adjustStreamVolume(AudioManager.STREAM_MUSIC,
                    cmd.equals("VOLUME_UP") ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI);
            return;
        }
        MediaController c = AwMusic.controller(ctx);
        if (c != null) {
            MediaController.TransportControls t = c.getTransportControls();
            switch (cmd) {
                case "NEXT": t.skipToNext(); return;
                case "PREVIOUS": t.skipToPrevious(); return;
                case "PLAY": t.play(); return;
                case "PAUSE": t.pause(); return;
                default: {
                    android.media.session.PlaybackState s = c.getPlaybackState();
                    if (s != null && s.getState() == android.media.session.PlaybackState.STATE_PLAYING) t.pause();
                    else t.play();
                    return;
                }
            }
        }
        // Without notification access, a media key still reaches the last music app.
        int key;
        switch (cmd) {
            case "NEXT": key = KeyEvent.KEYCODE_MEDIA_NEXT; break;
            case "PREVIOUS": key = KeyEvent.KEYCODE_MEDIA_PREVIOUS; break;
            default: key = KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE;
        }
        long t = SystemClock.uptimeMillis();
        am.dispatchMediaKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_DOWN, key, 0));
        am.dispatchMediaKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_UP, key, 0));
    }
}

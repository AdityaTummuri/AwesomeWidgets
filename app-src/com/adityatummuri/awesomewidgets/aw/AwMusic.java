package com.adityatummuri.awesomewidgets.aw;

import android.content.ComponentName;
import android.content.Context;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.Collections;
import java.util.List;

/**
 * Notification access lets widgets see what any music app is playing (Spotify, YouTube Music,
 * Metrolist...) and the latest notification. Nothing is stored or sent anywhere.
 */
public final class AwMusic extends NotificationListenerService {
    static volatile AwMusic instance;
    private final Handler main = new Handler(Looper.getMainLooper());
    private MediaController watched;
    private final Runnable refresh = () -> AwWidgets.refresh(this, AwWidgets.NEEDS_MUSIC);
    private final Runnable refreshNotes = () -> AwWidgets.refresh(this, AwWidgets.NEEDS_NOTIFICATIONS);

    private final MediaController.Callback cb = new MediaController.Callback() {
        @Override public void onPlaybackStateChanged(PlaybackState state) { later(); }
        @Override public void onMetadataChanged(MediaMetadata metadata) { later(); }
        @Override public void onSessionDestroyed() { watch(); later(); }
    };

    private final MediaSessionManager.OnActiveSessionsChangedListener sessions = list -> { watch(); later(); };

    void later() {
        main.removeCallbacks(refresh);
        main.postDelayed(refresh, 400);
    }

    @Override public void onListenerConnected() {
        instance = this;
        try {
            MediaSessionManager m = (MediaSessionManager) getSystemService(Context.MEDIA_SESSION_SERVICE);
            m.addOnActiveSessionsChangedListener(sessions, new ComponentName(this, AwMusic.class), main);
        } catch (Exception ignored) {}
        watch();
        later();
    }

    @Override public void onListenerDisconnected() {
        try {
            MediaSessionManager m = (MediaSessionManager) getSystemService(Context.MEDIA_SESSION_SERVICE);
            m.removeOnActiveSessionsChangedListener(sessions);
        } catch (Exception ignored) {}
        if (watched != null) watched.unregisterCallback(cb);
        watched = null;
        instance = null;
    }

    @Override public void onNotificationPosted(StatusBarNotification sbn) {
        main.removeCallbacks(refreshNotes);
        main.postDelayed(refreshNotes, 800);
    }

    @Override public void onNotificationRemoved(StatusBarNotification sbn) {
        main.removeCallbacks(refreshNotes);
        main.postDelayed(refreshNotes, 800);
    }

    void watch() {
        MediaController c = controller(this);
        if (c == watched) return;
        if (watched != null) watched.unregisterCallback(cb);
        watched = c;
        if (c != null) c.registerCallback(cb, main);
    }

    /** The music session to show: the one playing, else the most recent. Null without notification access. */
    static MediaController controller(Context ctx) {
        try {
            MediaSessionManager m = (MediaSessionManager) ctx.getSystemService(Context.MEDIA_SESSION_SERVICE);
            List<MediaController> list = m.getActiveSessions(new ComponentName(ctx, AwMusic.class));
            for (MediaController c : list) {
                PlaybackState s = c.getPlaybackState();
                if (s != null && s.getState() == PlaybackState.STATE_PLAYING) return c;
            }
            return list.isEmpty() ? null : list.get(0);
        } catch (SecurityException e) {
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    static boolean allowed(Context ctx) {
        String flat = android.provider.Settings.Secure.getString(ctx.getContentResolver(), "enabled_notification_listeners");
        return flat != null && flat.contains(ctx.getPackageName());
    }

    /** Current notifications, newest first (empty without notification access). */
    static List<StatusBarNotification> notes() {
        AwMusic m = instance;
        if (m == null) return Collections.emptyList();
        try {
            StatusBarNotification[] a = m.getActiveNotifications();
            if (a == null) return Collections.emptyList();
            List<StatusBarNotification> out = new java.util.ArrayList<>();
            for (StatusBarNotification n : a) {
                if (n.isOngoing() || n.getPackageName().equals(m.getPackageName())) continue;
                if (n.getNotification().extras.getCharSequence(android.app.Notification.EXTRA_TITLE) == null) continue;
                out.add(n);
            }
            Collections.sort(out, (x, y) -> Long.compare(y.getPostTime(), x.getPostTime()));
            return out;
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }
}

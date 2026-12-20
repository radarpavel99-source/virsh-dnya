package ua.virsh.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.IBinder;

/** Keeps Bible listening alive in the background and shows a player in the notifications. */
public class PlayerService extends Service {
    static final String CH = "player";
    private MediaSession session;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        String act = i == null ? null : i.getAction();
        if ("toggle".equals(act) || "stop".equals(act) || "next".equals(act)) {
            MainActivity.playerCmd(act);
            if ("stop".equals(act)) { stopForeground(STOP_FOREGROUND_REMOVE); stopSelf(); }
            return START_NOT_STICKY;
        }
        String title = i == null ? "" : i.getStringExtra("title");
        boolean playing = i != null && i.getBooleanExtra("playing", true);
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CH, "Прослуховування Біблії", NotificationManager.IMPORTANCE_LOW));
        if (session == null) {
            session = new MediaSession(this, "virsh");
            session.setCallback(new MediaSession.Callback() {
                @Override public void onPlay() { MainActivity.playerCmd("toggle"); }
                @Override public void onPause() { MainActivity.playerCmd("toggle"); }
                @Override public void onStop() { MainActivity.playerCmd("stop"); }
                @Override public void onSkipToNext() { MainActivity.playerCmd("next"); }
            });
            session.setActive(true);
        }
        session.setPlaybackState(new PlaybackState.Builder()
            .setActions(PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_STOP | PlaybackState.ACTION_SKIP_TO_NEXT)
            .setState(playing ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED, 0, 1f).build());
        session.setMetadata(new android.media.MediaMetadata.Builder()
            .putString(android.media.MediaMetadata.METADATA_KEY_TITLE, title)
            .putString(android.media.MediaMetadata.METADATA_KEY_ARTIST, "Вірш дня · Біблія").build());
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(this, CH)
            .setSmallIcon(R.drawable.ic_note)
            .setContentTitle(title)
            .setContentText("Вірш дня · Біблія")
            .setContentIntent(open)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(playing)
            .addAction(new Notification.Action.Builder(null, playing ? "Пауза" : "Грати", pi("toggle", 1)).build())
            .addAction(new Notification.Action.Builder(null, "Далі", pi("next", 3)).build())
            .addAction(new Notification.Action.Builder(null, "Стоп", pi("stop", 2)).build())
            .setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()).setShowActionsInCompactView(0, 1, 2))
            .build();
        if (Build.VERSION.SDK_INT >= 29) startForeground(7, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        else startForeground(7, n);
        return START_NOT_STICKY;
    }

    private PendingIntent pi(String act, int code) {
        return PendingIntent.getService(this, code, new Intent(this, PlayerService.class).setAction(act), PendingIntent.FLAG_IMMUTABLE);
    }

    @Override public void onDestroy() { if (session != null) session.release(); super.onDestroy(); }
}

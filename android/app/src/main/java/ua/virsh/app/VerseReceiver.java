package ua.virsh.app;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import java.io.InputStream;
import java.util.Calendar;
import org.json.JSONArray;

/** Verse of the day: a daily notification that shows on the lock screen. */
public class VerseReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())) { schedule(c); return; }
        show(c);
    }

    static boolean enabled(Context c) { return c.getSharedPreferences("votd", 0).getBoolean("on", true); }

    static void schedule(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent p = PendingIntent.getBroadcast(c, 5, new Intent(c, VerseReceiver.class), PendingIntent.FLAG_IMMUTABLE);
        am.cancel(p);
        if (!enabled(c)) { c.getSystemService(NotificationManager.class).cancel(8); return; }
        int h = c.getSharedPreferences("votd", 0).getInt("hour", 7);
        Calendar t = Calendar.getInstance();
        t.set(Calendar.HOUR_OF_DAY, h); t.set(Calendar.MINUTE, 0); t.set(Calendar.SECOND, 0);
        if (t.getTimeInMillis() <= System.currentTimeMillis()) t.add(Calendar.DAY_OF_YEAR, 1);
        am.setInexactRepeating(AlarmManager.RTC_WAKEUP, t.getTimeInMillis(), AlarmManager.INTERVAL_DAY, p);
    }

    static void show(Context c) {
        if (!enabled(c)) return;
        try {
            InputStream in = c.getAssets().open("bible/votd.json");
            byte[] b = new byte[in.available()]; int n = 0; while (n < b.length) { int r = in.read(b, n, b.length - n); if (r < 0) break; n += r; } in.close();
            JSONArray a = new JSONArray(new String(b, "UTF-8"));
            int day = Calendar.getInstance().get(Calendar.DAY_OF_YEAR) + Calendar.getInstance().get(Calendar.YEAR) * 7;
            JSONArray v = a.getJSONArray(day % a.length());
            String text = v.getString(0), ref = v.getString(1);
            NotificationManager nm = c.getSystemService(NotificationManager.class);
            NotificationChannel ch = new NotificationChannel("votd", "Вірш дня", NotificationManager.IMPORTANCE_DEFAULT);
            ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC); ch.setSound(null, null);
            nm.createNotificationChannel(ch);
            PendingIntent open = PendingIntent.getActivity(c, 6, new Intent(c, MainActivity.class).putExtra("votd", text + "|" + ref), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            nm.notify(8, new Notification.Builder(c, "votd")
                .setSmallIcon(R.drawable.ic_note)
                .setContentTitle("Вірш дня · " + ref)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text + "\n— " + ref))
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setContentIntent(open).setAutoCancel(false).build());
            /* reading plan reminder */
            android.content.SharedPreferences pr = c.getSharedPreferences("votd", 0);
            JSONArray plan = new JSONArray(pr.getString("plan", "[]"));
            if (plan.length() == 365) {
                Calendar d = Calendar.getInstance(); d.set(Calendar.HOUR_OF_DAY, 0); d.set(Calendar.MINUTE, 0); d.set(Calendar.SECOND, 0); d.set(Calendar.MILLISECOND, 0);
                int i = (int) Math.round((d.getTimeInMillis() - pr.getLong("planStart", 0)) / 86400000.0);
                if (i >= 0 && i < 365) nm.notify(9, new Notification.Builder(c, "votd").setSmallIcon(R.drawable.ic_note)
                    .setContentTitle("План читання · день " + (i + 1)).setContentText(plan.getString(i))
                    .setContentIntent(PendingIntent.getActivity(c, 7, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE))
                    .setAutoCancel(true).build());
            }
        } catch (Exception ignored) { }
    }
}

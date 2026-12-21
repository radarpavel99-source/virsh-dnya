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

    private static String asset(Context c, String name) throws Exception {
        try (InputStream in = c.getAssets().open(name)) {
            java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream(); byte[] b = new byte[16384]; int r;
            while ((r = in.read(b)) > 0) o.write(b, 0, r); return o.toString("UTF-8");
        }
    }

    /** Orthodox Easter (Julian computus) as a Gregorian date */
    static Calendar easter(int y) {
        int a = y % 4, b = y % 7, cc = y % 19, d = (19 * cc + 15) % 30, e = (2 * a + 4 * b - d + 34) % 7;
        int month = (d + e + 114) / 31, day = (d + e + 114) % 31 + 1;
        Calendar k = Calendar.getInstance(); k.clear(); k.set(y, month - 1, day); k.add(Calendar.DAY_OF_MONTH, 13); return k;
    }

    static String feast(Calendar t) {
        int m = t.get(Calendar.MONTH) + 1, d = t.get(Calendar.DAY_OF_MONTH);
        if (m == 12 && d == 25) return "christmas";
        if (m == 1 && d == 1) return "newyear";
        if (m == 1 && d == 6) return "epiphany";
        if (m == 3 && d == 25) return "annunciation";
        if (m == 8 && d == 6) return "transfiguration";
        if (m == 12 && d == 6) return "stnicholas";
        if (m == 5 && t.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY && d >= 8 && d <= 14) return "mother";
        Calendar e = easter(t.get(Calendar.YEAR));
        Calendar t0 = Calendar.getInstance(); t0.clear(); t0.set(t.get(Calendar.YEAR), t.get(Calendar.MONTH), d);
        long diff = Math.round((t0.getTimeInMillis() - e.getTimeInMillis()) / 86400000.0);
        if (diff == 0) return "easter";
        if (diff == -7) return "palm";
        if (diff == -2) return "goodfriday";
        if (diff == 39) return "ascension";
        if (diff == 49) return "pentecost";
        return null;
    }

    /** today's verse: {text, reference, title} — a festive one on church holidays */
    static String[] today(Context c) throws Exception {
        Calendar now = Calendar.getInstance();
        String f = feast(now);
        if (f != null) {
            JSONArray v = new org.json.JSONObject(asset(c, "bible/feasts.json")).getJSONArray(f);
            return new String[]{v.getString(0), v.getString(1), v.getString(2)};
        }
        JSONArray a = new JSONArray(asset(c, "bible/votd.json"));
        int day = now.get(Calendar.DAY_OF_YEAR) + now.get(Calendar.YEAR) * 7;
        JSONArray v = a.getJSONArray(day % a.length());
        return new String[]{v.getString(0), v.getString(1), "Вірш дня"};
    }

    static void show(Context c) {
        VerseWidget.updateAll(c);
        if (!enabled(c)) return;
        try {
            String[] v0 = today(c);
            String text = v0[0], ref = v0[1];
            NotificationManager nm = c.getSystemService(NotificationManager.class);
            NotificationChannel ch = new NotificationChannel("votd", "Вірш дня", NotificationManager.IMPORTANCE_DEFAULT);
            ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC); ch.setSound(null, null);
            nm.createNotificationChannel(ch);
            PendingIntent open = PendingIntent.getActivity(c, 6, new Intent(c, MainActivity.class).putExtra("votd", text + "|" + ref), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            nm.notify(8, new Notification.Builder(c, "votd")
                .setSmallIcon(R.drawable.ic_note)
                .setContentTitle(v0[2] + " · " + ref)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text + "\n— " + ref))
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setContentIntent(open).setAutoCancel(false).build());
            /* reading plan reminder */
            android.content.SharedPreferences pr = c.getSharedPreferences("votd", 0);
            JSONArray plan = new JSONArray(pr.getString("plan", "[]"));
            if (plan.length() > 0) {
                Calendar d = Calendar.getInstance(); d.set(Calendar.HOUR_OF_DAY, 0); d.set(Calendar.MINUTE, 0); d.set(Calendar.SECOND, 0); d.set(Calendar.MILLISECOND, 0);
                int i = (int) Math.round((d.getTimeInMillis() - pr.getLong("planStart", 0)) / 86400000.0);
                if (i >= 0 && i < plan.length()) nm.notify(9, new Notification.Builder(c, "votd").setSmallIcon(R.drawable.ic_note)
                    .setContentTitle("План читання · день " + (i + 1)).setContentText(plan.getString(i))
                    .setContentIntent(PendingIntent.getActivity(c, 7, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE))
                    .setAutoCancel(true).build());
            }
        } catch (Exception ignored) { }
    }
}

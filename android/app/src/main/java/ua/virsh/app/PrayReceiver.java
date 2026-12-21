package ua.virsh.app;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import java.util.Calendar;

/** Daily prayer reminder at the chosen hour, with the prayer of the day. */
public class PrayReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())) { schedule(c); return; }
        PrayWidget.updateAll(c);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("pray", "Молитва дня", NotificationManager.IMPORTANCE_DEFAULT));
        PendingIntent open = PendingIntent.getActivity(c, 13, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        String text = PrayWidget.today(c);
        nm.notify(12, new Notification.Builder(c, "pray").setSmallIcon(R.drawable.ic_note)
            .setContentTitle("Час молитви 🙏").setContentText(text)
            .setStyle(new Notification.BigTextStyle().bigText(text))
            .setContentIntent(open).setAutoCancel(true).build());
    }

    static void schedule(Context c) {
        android.content.SharedPreferences p = c.getSharedPreferences("pray", 0);
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent pi = PendingIntent.getBroadcast(c, 14, new Intent(c, PrayReceiver.class), PendingIntent.FLAG_IMMUTABLE);
        am.cancel(pi);
        if (p.getInt("hour", -1) < 0) return;
        Calendar t = Calendar.getInstance();
        t.set(Calendar.HOUR_OF_DAY, p.getInt("hour", 18)); t.set(Calendar.MINUTE, 0); t.set(Calendar.SECOND, 0);
        if (t.getTimeInMillis() <= System.currentTimeMillis()) t.add(Calendar.DAY_OF_YEAR, 1);
        am.setInexactRepeating(AlarmManager.RTC_WAKEUP, t.getTimeInMillis(), AlarmManager.INTERVAL_DAY, pi);
    }
}

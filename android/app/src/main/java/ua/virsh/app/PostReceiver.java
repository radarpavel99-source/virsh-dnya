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

/** Publishing calendar: "time to post a video" on the chosen weekdays at the chosen hour. */
public class PostReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())) { schedule(c); return; }
        android.content.SharedPreferences p = c.getSharedPreferences("post", 0);
        int mask = p.getInt("days", 0);
        int dow = Calendar.getInstance().get(Calendar.DAY_OF_WEEK); // 1 = Sunday
        int bit = dow == Calendar.SUNDAY ? 6 : dow - 2;             // 0 = Monday
        if ((mask & (1 << bit)) == 0) return;
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("post", "Календар публікацій", NotificationManager.IMPORTANCE_DEFAULT));
        PendingIntent open = PendingIntent.getActivity(c, 11, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        nm.notify(10, new Notification.Builder(c, "post").setSmallIcon(R.drawable.ic_note)
            .setContentTitle("Час викласти відео 🎬")
            .setContentText("Сьогодні день публікації — зробіть відео з віршем для TikTok.")
            .setContentIntent(open).setAutoCancel(true).build());
    }

    static void schedule(Context c) {
        android.content.SharedPreferences p = c.getSharedPreferences("post", 0);
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent pi = PendingIntent.getBroadcast(c, 12, new Intent(c, PostReceiver.class), PendingIntent.FLAG_IMMUTABLE);
        am.cancel(pi);
        if (p.getInt("days", 0) == 0) return;
        Calendar t = Calendar.getInstance();
        t.set(Calendar.HOUR_OF_DAY, p.getInt("hour", 18)); t.set(Calendar.MINUTE, 0); t.set(Calendar.SECOND, 0);
        if (t.getTimeInMillis() <= System.currentTimeMillis()) t.add(Calendar.DAY_OF_YEAR, 1);
        am.setInexactRepeating(AlarmManager.RTC_WAKEUP, t.getTimeInMillis(), AlarmManager.INTERVAL_DAY, pi);
    }
}

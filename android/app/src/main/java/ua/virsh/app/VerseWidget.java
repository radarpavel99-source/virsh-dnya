package ua.virsh.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

/** Home-screen widget with the verse of the day. */
public class VerseWidget extends AppWidgetProvider {
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { draw(c, m, ids); }

    static void updateAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, VerseWidget.class));
        if (ids.length > 0) draw(c, m, ids);
    }

    /** Widget colours: "dark" (cherry), "black" or "light", chosen in the app. */
    static void theme(Context c, RemoteViews r) {
        String t = c.getSharedPreferences("pray", 0).getString("theme", "dark");
        boolean light = "light".equals(t);
        r.setInt(R.id.w_root, "setBackgroundResource", light ? R.drawable.widget_bg_light : "black".equals(t) ? R.drawable.widget_bg_black : R.drawable.widget_bg);
        r.setTextColor(R.id.w_title, light ? 0xffb3542f : 0xffffb08a);
        r.setTextColor(R.id.w_text, light ? 0xff2a1520 : 0xfffff3f0);
        r.setTextColor(R.id.w_ref, light ? 0xffc2185b : 0xffff8597);
        r.setTextColor(R.id.w_read, light ? 0xff2a1520 : 0xfffff3f0);
        r.setTextColor(R.id.w_video, light ? 0xff2a1520 : 0xfffff3f0);
    }

    private static void draw(Context c, AppWidgetManager m, int[] ids) {
        String[] v;
        try { v = VerseReceiver.today(c); } catch (Exception e) { return; }
        PendingIntent open = PendingIntent.getActivity(c, 4, new Intent(c, MainActivity.class).putExtra("votd", v[0] + "|" + v[1]),
            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent read = PendingIntent.getActivity(c, 5, new Intent(c, MainActivity.class).putExtra("votd", v[0] + "|" + v[1] + "|read"),
            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        for (int id : ids) {
            RemoteViews r = new RemoteViews(c.getPackageName(), R.layout.widget);
            r.setTextViewText(R.id.w_title, v[2]);
            r.setTextViewText(R.id.w_text, "«" + v[0] + "»");
            r.setTextViewText(R.id.w_ref, v[1]);
            r.setOnClickPendingIntent(R.id.w_root, open);
            r.setOnClickPendingIntent(R.id.w_video, open);
            r.setOnClickPendingIntent(R.id.w_read, read);
            theme(c, r);
            m.updateAppWidget(id, r);
        }
    }
}

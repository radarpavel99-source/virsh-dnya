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

    private static void draw(Context c, AppWidgetManager m, int[] ids) {
        String[] v;
        try { v = VerseReceiver.today(c); } catch (Exception e) { return; }
        PendingIntent open = PendingIntent.getActivity(c, 4, new Intent(c, MainActivity.class).putExtra("votd", v[0] + "|" + v[1]),
            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        for (int id : ids) {
            RemoteViews r = new RemoteViews(c.getPackageName(), R.layout.widget);
            r.setTextViewText(R.id.w_title, v[2]);
            r.setTextViewText(R.id.w_text, "«" + v[0] + "»");
            r.setTextViewText(R.id.w_ref, v[1]);
            r.setOnClickPendingIntent(R.id.w_root, open);
            m.updateAppWidget(id, r);
        }
    }
}

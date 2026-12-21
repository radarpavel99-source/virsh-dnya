package ua.virsh.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;
import org.json.JSONArray;
import java.util.Calendar;

/** Home-screen widget with the prayer of the day. */
public class PrayWidget extends AppWidgetProvider {
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { draw(c, m, ids); }

    static void updateAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, PrayWidget.class));
        if (ids.length > 0) draw(c, m, ids);
    }

    /** Same choice as the app: day of the year (0-based) modulo the number of prayers. */
    static String today(Context c) {
        try {
            JSONArray a = new JSONArray(c.getSharedPreferences("pray", 0).getString("list", "[]"));
            if (a.length() == 0) return "Господи, дякую Тобі за цей день. Амінь.";
            return a.getString((Calendar.getInstance().get(Calendar.DAY_OF_YEAR) - 1) % a.length());
        } catch (Exception e) { return "Господи, дякую Тобі за цей день. Амінь."; }
    }

    private static void draw(Context c, AppWidgetManager m, int[] ids) {
        PendingIntent open = PendingIntent.getActivity(c, 15, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        String p = today(c);
        for (int id : ids) {
            RemoteViews r = new RemoteViews(c.getPackageName(), R.layout.widget);
            r.setTextViewText(R.id.w_title, "Молитва дня 🙏");
            r.setTextViewText(R.id.w_text, p);
            r.setTextViewText(R.id.w_ref, "");
            r.setOnClickPendingIntent(R.id.w_root, open);
            VerseWidget.theme(c, r);
            m.updateAppWidget(id, r);
        }
    }
}

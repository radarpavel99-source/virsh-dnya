package ua.virsh.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.provider.Settings;
import androidx.core.content.FileProvider;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import org.json.JSONArray;
import org.json.JSONObject;

/** Checks the latest GitHub release and offers to install a newer APK. Tags look like v5 (= versionCode 5). */
class Updater {
    static final String LATEST = "https://api.github.com/repos/radarpavel99-source/virsh-dnya/releases/latest";
    private final Activity a;

    Updater(Activity a) { this.a = a; }

    void check(boolean manual) {
        new Thread(() -> {
            try {
                JSONObject rel = new JSONObject(get(LATEST));
                int remote = Integer.parseInt(rel.getString("tag_name").replaceAll("[^0-9]", ""));
                PackageInfo pi = a.getPackageManager().getPackageInfo(a.getPackageName(), 0);
                long local = pi.getLongVersionCode();
                String apk = null;
                JSONArray as = rel.getJSONArray("assets");
                for (int i = 0; i < as.length(); i++) {
                    JSONObject o = as.getJSONObject(i);
                    if (o.getString("name").endsWith(".apk")) apk = o.getString("browser_download_url");
                }
                String name = rel.optString("name", "v" + remote), notes = rel.optString("body", "");
                if (remote > local && apk != null) {
                    final String url = apk;
                    a.runOnUiThread(() -> new AlertDialog.Builder(a)
                            .setTitle("Є нова версія: " + name)
                            .setMessage(notes.isEmpty() ? "Оновити застосунок зараз?" : notes)
                            .setPositiveButton("Оновити", (d, w) -> download(url))
                            .setNegativeButton("Пізніше", null).show());
                } else if (manual) {
                    toast("У вас найновіша версія (" + pi.versionName + ")");
                }
            } catch (Exception e) {
                if (manual) toast("Не вдалося перевірити оновлення. Перевірте інтернет.");
            }
        }).start();
    }

    private void download(String url) {
        ProgressDialog pd = new ProgressDialog(a);
        pd.setMessage("Завантажую оновлення…");
        pd.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);
        pd.setCancelable(false);
        pd.show();
        new Thread(() -> {
            try {
                File dir = new File(a.getCacheDir(), "updates");
                dir.mkdirs();
                File f = new File(dir, "update.apk");
                HttpURLConnection c = open(url);
                int total = c.getContentLength();
                try (InputStream in = c.getInputStream(); FileOutputStream out = new FileOutputStream(f)) {
                    byte[] buf = new byte[65536];
                    int n, done = 0;
                    while ((n = in.read(buf)) > 0) {
                        out.write(buf, 0, n);
                        done += n;
                        if (total > 0) { int p = (int) (done * 100L / total); a.runOnUiThread(() -> pd.setProgress(p)); }
                    }
                }
                a.runOnUiThread(() -> { pd.dismiss(); install(f); });
            } catch (Exception e) {
                a.runOnUiThread(() -> { pd.dismiss(); toast("Не вдалося завантажити: " + e.getMessage()); });
            }
        }).start();
    }

    private void install(File f) {
        if (!a.getPackageManager().canRequestPackageInstalls()) {
            toast("Дозвольте встановлення оновлень для «Вірш дня», потім поверніться назад");
            a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + a.getPackageName())));
            pending = f;
            return;
        }
        Uri u = FileProvider.getUriForFile(a, "ua.virsh.app.files", f);
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(u, "application/vnd.android.package-archive");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        a.startActivity(i);
    }

    private File pending;

    /** Call from onResume: finishes an install that waited for the permission screen. */
    void resume() {
        if (pending != null && a.getPackageManager().canRequestPackageInstalls()) { File f = pending; pending = null; install(f); }
    }

    private void toast(String m) { a.runOnUiThread(() -> android.widget.Toast.makeText(a, m, android.widget.Toast.LENGTH_LONG).show()); }

    private static HttpURLConnection open(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(30000);
        c.setInstanceFollowRedirects(true);
        c.setRequestProperty("User-Agent", "virsh-dnya-app");
        c.setRequestProperty("Accept", "application/vnd.github+json");
        return c;
    }

    private static String get(String url) throws Exception {
        HttpURLConnection c = open(url);
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
            return b.toString("UTF-8");
        }
    }
}

package ua.virsh.app;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.Manifest;
import android.content.pm.PackageManager;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.webkit.PermissionRequest;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import androidx.webkit.WebViewAssetLoader;
import java.io.OutputStream;
import java.util.Locale;

public class MainActivity extends Activity {
    static MainActivity self;
    /** a button in the notification player: hand it to the page */
    static void playerCmd(String c) {
        MainActivity a = self;
        if (a != null && a.web != null) a.web.post(() -> a.web.evaluateJavascript("window.playerCmd&&playerCmd('" + c + "')", null));
    }
    private WebView web;
    private AudioStore audio;
    private boolean lastImage = false;
    private final AudioStore.Cb audioCb = (t, d) -> web.post(() -> web.evaluateJavascript("window.audioEvent&&audioEvent(" + org.json.JSONObject.quote(t) + "," + org.json.JSONObject.quote(d) + ")", null));
    private Uri lastUri;
    private ValueCallback<Uri[]> pick;
    private Updater updater;
    private TextToSpeech tts;
    private boolean ttsReady;
    private PermissionRequest micRequest;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        self = this;
        if (android.os.Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 11);
        VerseReceiver.schedule(this);
        VerseWidget.updateAll(this);
        web = new WebView(this);
        setContentView(web);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        audio = new AudioStore(getFilesDir());
        final WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
                .addPathHandler("/audio/", new WebViewAssetLoader.InternalStoragePathHandler(this, audio.dir())).build();
        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                return loader.shouldInterceptRequest(r.getUrl());
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(PermissionRequest r) {
                runOnUiThread(() -> {
                    boolean wantsMic = false;
                    for (String res : r.getResources()) if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(res)) wantsMic = true;
                    if (!wantsMic) { r.deny(); return; }
                    if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                        r.grant(new String[]{PermissionRequest.RESOURCE_AUDIO_CAPTURE});
                    } else {
                        micRequest = r;
                        requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 9);
                    }
                });
            }

            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (pick != null) pick.onReceiveValue(null);
                pick = cb;
                Intent i = new Intent(Intent.ACTION_GET_CONTENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                String[] t = p.getAcceptTypes();
                i.setType(t != null && t.length > 0 && !t[0].isEmpty() ? t[0] : "*/*");
                try { startActivityForResult(Intent.createChooser(i, "Оберіть файл"), 7); }
                catch (Exception e) { pick = null; return false; }
                return true;
            }
        });
        web.addJavascriptInterface(new Bridge(), "AndroidBridge");
        if (state != null) web.restoreState(state);
        else web.loadUrl("https://appassets.androidplatform.net/assets/index.html");
        tts = new TextToSpeech(this, st -> ttsReady = st == TextToSpeech.SUCCESS);
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override public void onStart(String id) { js("start", id); }
            @Override public void onDone(String id) { if (id.equals("tofile")) fileDone(true); else js("done", id); }
            @Override public void onError(String id) { if (id.equals("tofile")) fileDone(false); else js("error", id); }
        });
        if (!BuildConfig.PLAY) { updater = new Updater(this); updater.check(false); }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == 7 && pick != null) {
            Uri u = (res == RESULT_OK && data != null) ? data.getData() : null;
            pick.onReceiveValue(u == null ? null : new Uri[]{u});
            pick = null;
        }
        if (req == 8) {
            String t = "";
            if (res == RESULT_OK && data != null) {
                java.util.ArrayList<String> r = data.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS);
                if (r != null && !r.isEmpty()) t = r.get(0);
            }
            web.evaluateJavascript("window.voiceResult&&voiceResult(" + org.json.JSONObject.quote(t) + ")", null);
        }
    }

    /* a voice-over spoken by the phone's voice: hand the WAV to the page */
    private void fileDone(boolean ok) {
        String b64 = "";
        try {
            java.io.File f = new java.io.File(getCacheDir(), "voice.wav");
            if (ok) b64 = Base64.encodeToString(java.nio.file.Files.readAllBytes(f.toPath()), Base64.NO_WRAP);
        } catch (Exception ignored) { }
        final String data = b64;
        web.post(() -> web.evaluateJavascript("window.ttsFileDone&&ttsFileDone('" + data + "')", null));
    }

    private void js(String type, String id) {
        web.post(() -> web.evaluateJavascript("window.ttsEvent&&ttsEvent('" + type + "','" + id.replaceAll("[^A-Za-z0-9]", "") + "')", null));
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        if (code == 9 && micRequest != null) {
            if (res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED) micRequest.grant(new String[]{PermissionRequest.RESOURCE_AUDIO_CAPTURE});
            else micRequest.deny();
            micRequest = null;
        }
    }

    @Override protected void onDestroy() { stopService(new Intent(this, PlayerService.class)); if (self == this) self = null; if (tts != null) tts.shutdown(); super.onDestroy(); }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i); setIntent(i);
        if (i.hasExtra("votd") && web != null) web.evaluateJavascript("window.openVotd&&openVotd()", null);
    }


    @Override protected void onResume() { super.onResume(); if (updater != null) updater.resume(); }

    @Override protected void onSaveInstanceState(Bundle out) { super.onSaveInstanceState(out); web.saveState(out); }

    @Override public void onBackPressed() { if (web.canGoBack()) web.goBack(); else super.onBackPressed(); }

    class Bridge {
        /* video saved in pieces: a whole video as one base64 string can run the phone out of memory */
        private OutputStream partOut; private Uri partUri;

        @JavascriptInterface
        public String saveBegin(String filename, String mime) {
            try {
                saveAbort();
                String type = (mime == null || mime.isEmpty()) ? "video/webm" : mime.split(";")[0];
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.Video.Media.DISPLAY_NAME, filename.replace("virsh", "virsh_" + System.currentTimeMillis()));
                cv.put(MediaStore.Video.Media.MIME_TYPE, type);
                cv.put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/BibleVerses");
                partUri = getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, cv);
                if (partUri == null) return "не вдалося створити файл";
                partOut = getContentResolver().openOutputStream(partUri);
                return "ok";
            } catch (Exception e) { return String.valueOf(e.getMessage()); }
        }

        @JavascriptInterface
        public String saveChunk(String b64) {
            try { partOut.write(Base64.decode(b64, Base64.DEFAULT)); return "ok"; }
            catch (Exception e) { saveAbort(); return String.valueOf(e.getMessage()); }
        }

        @JavascriptInterface
        public String saveEnd() {
            try { partOut.close(); partOut = null; lastUri = partUri; lastImage = false; return "ok"; }
            catch (Exception e) { return String.valueOf(e.getMessage()); }
        }

        private void saveAbort() {
            try { if (partOut != null) partOut.close(); } catch (Exception ignored) { }
            if (partOut != null && partUri != null) try { getContentResolver().delete(partUri, null, null); } catch (Exception ignored) { }
            partOut = null;
        }

        @JavascriptInterface
        public String saveVideo(String b64, String filename, String mime) {
            try {
                byte[] data = Base64.decode(b64, Base64.DEFAULT);
                String type = (mime == null || mime.isEmpty()) ? "video/webm" : mime.split(";")[0];
                String name = filename.replace("virsh", "virsh_" + System.currentTimeMillis());
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.Video.Media.DISPLAY_NAME, name);
                cv.put(MediaStore.Video.Media.MIME_TYPE, type);
                cv.put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/BibleVerses");
                ContentResolver cr = getContentResolver();
                Uri uri = cr.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, cv);
                if (uri == null) return "не вдалося створити файл";
                try (OutputStream os = cr.openOutputStream(uri)) { os.write(data); }
                lastUri = uri; lastImage = false;
                return "ok";
            } catch (Exception e) {
                return String.valueOf(e.getMessage());
            }
        }

        @JavascriptInterface
        public String saveImage(String b64, String filename) {
            try {
                byte[] data = Base64.decode(b64, Base64.DEFAULT);
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.Images.Media.DISPLAY_NAME, filename);
                cv.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                cv.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/BibleVerses");
                ContentResolver cr = getContentResolver();
                Uri uri = cr.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
                if (uri == null) return "не вдалося створити файл";
                try (OutputStream os = cr.openOutputStream(uri)) { os.write(data); }
                lastUri = uri; lastImage = true;
                return "ok";
            } catch (Exception e) { return String.valueOf(e.getMessage()); }
        }

        @JavascriptInterface
        public String ttsSpeak(String id, String text, String lang, float rate) {
            if (!ttsReady) return "init";
            int r = tts.setLanguage(Locale.forLanguageTag(lang));
            if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) return "missing";
            tts.setSpeechRate(rate);
            android.speech.tts.Voice v = bestVoice(lang);
            if (v != null && !v.equals(tts.getVoice())) tts.setVoice(v);
            tts.setPitch(pitch());
            /* calmer reading: a pause after every verse, like a person taking a breath */
            int r2 = tts.speak(text.replaceAll("\\s*[—–]\\s*", ", "), TextToSpeech.QUEUE_ADD, null, id);
            tts.playSilentUtterance(id.endsWith("h") ? 700 : 450, TextToSpeech.QUEUE_ADD, id + "p");
            return r2 == TextToSpeech.SUCCESS ? "ok" : "error";
        }

        /* the most natural voice for a language: the one the user picked, else the highest quality one (network voices are neural) */
        private android.speech.tts.Voice bestVoice(String lang) {
            java.util.Set<android.speech.tts.Voice> all;
            try { all = tts.getVoices(); } catch (Exception e) { return null; }
            if (all == null) return null;
            String want = getSharedPreferences("tts", MODE_PRIVATE).getString(lang, "");
            String l2 = lang.substring(0, 2);
            android.speech.tts.Voice best = null; int bs = -1;
            for (android.speech.tts.Voice v : all) {
                if (!v.getLocale().getLanguage().equals(l2)) continue;
                if (v.getFeatures() != null && v.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)) continue;
                if (v.getName().equals(want)) return v;
                int sc = (female() && isFemale(v.getName()) ? 100000 : 0) + v.getQuality() * 10 + (v.isNetworkConnectionRequired() ? 5 : 0) - v.getLatency();
                if (sc > bs) { bs = sc; best = v; }
            }
            return best;
        }

        private boolean female() { return getSharedPreferences("tts", MODE_PRIVATE).getBoolean("female", true); }
        private boolean isFemale(String n) { return n.toLowerCase().matches(".*(female|smtf|-x-(hfd|sfg|iob|iog|tpc|tpf|ruc|rue|gba|gbc|gbg|cfn)).*"); }
        private float pitch() { return female() ? 1.05f : 0.96f; }

        @JavascriptInterface
        public void ttsFemale(boolean on) { getSharedPreferences("tts", MODE_PRIVATE).edit().putBoolean("female", on).apply(); }

        @JavascriptInterface
        public boolean ttsIsFemale() { return female(); }

        @JavascriptInterface
        public String ttsVoices(String lang) {
            org.json.JSONArray a = new org.json.JSONArray();
            try {
                String l2 = lang.substring(0, 2);
                for (android.speech.tts.Voice v : tts.getVoices()) {
                    if (!v.getLocale().getLanguage().equals(l2)) continue;
                    if (v.getFeatures() != null && v.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)) continue;
                    org.json.JSONObject o = new org.json.JSONObject();
                    o.put("name", v.getName()); o.put("q", v.getQuality()); o.put("net", v.isNetworkConnectionRequired()); o.put("f", isFemale(v.getName()));
                    a.put(o);
                }
                android.speech.tts.Voice b = bestVoice(lang);
                return new org.json.JSONObject().put("list", a).put("cur", b == null ? "" : b.getName()).toString();
            } catch (Exception e) { return "{\"list\":[],\"cur\":\"\"}"; }
        }

        @JavascriptInterface
        public void ttsSetVoice(String lang, String name) {
            getSharedPreferences("tts", MODE_PRIVATE).edit().putString(lang, name).apply();
        }

        @JavascriptInterface
        public String ttsSample(String lang, String text) {
            if (!ttsReady) return "init";
            tts.stop(); tts.setLanguage(Locale.forLanguageTag(lang)); tts.setSpeechRate(0.95f); tts.setPitch(pitch());
            android.speech.tts.Voice v = bestVoice(lang); if (v != null) tts.setVoice(v);
            return tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "sample") == TextToSpeech.SUCCESS ? "ok" : "error";
        }

        @JavascriptInterface
        public void playerShow(String title, boolean playing) {
            Intent i = new Intent(MainActivity.this, PlayerService.class).putExtra("title", title).putExtra("playing", playing);
            try { startForegroundService(i); } catch (Exception ignored) { }
        }

        @JavascriptInterface
        public void playerHide() { stopService(new Intent(MainActivity.this, PlayerService.class)); }

        @JavascriptInterface
        public void votdSet(boolean on, int hour) {
            getSharedPreferences("votd", 0).edit().putBoolean("on", on).putInt("hour", hour).apply();
            VerseReceiver.schedule(MainActivity.this);
            if (on) VerseReceiver.show(MainActivity.this);
        }

        @JavascriptInterface
        public void postSet(int days, int hour) {
            getSharedPreferences("post", 0).edit().putInt("days", days).putInt("hour", hour).apply();
            PostReceiver.schedule(MainActivity.this);
        }

        @JavascriptInterface
        public void prayList(String json) {
            getSharedPreferences("pray", 0).edit().putString("list", json).apply();
            PrayWidget.updateAll(MainActivity.this);
        }

        @JavascriptInterface
        public void praySet(int hour) {
            getSharedPreferences("pray", 0).edit().putInt("hour", hour).apply();
            PrayReceiver.schedule(MainActivity.this);
        }

        @JavascriptInterface
        public void widgetTheme(String t) {
            getSharedPreferences("pray", 0).edit().putString("theme", t).apply();
            VerseWidget.updateAll(MainActivity.this);
            PrayWidget.updateAll(MainActivity.this);
        }

        @JavascriptInterface
        public void planSet(long start, String labels) {
            getSharedPreferences("votd", 0).edit().putLong("planStart", start).putString("plan", labels).apply();
        }

        /* voice search: the phone's own speech recognition */
        @JavascriptInterface
        public void voiceInput(String lang) {
            runOnUiThread(() -> {
                Intent i = new Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
                i.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
                i.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, lang);
                i.putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, "Скажіть місце або слово");
                try { startActivityForResult(i, 8); }
                catch (Exception e) { web.evaluateJavascript("window.voiceResult&&voiceResult('')", null); }
            });
        }

        /* share this app's own APK file (copied to cache so FileProvider can serve it) */
        @JavascriptInterface
        public void shareApk() {
            if (BuildConfig.PLAY) return;
            new Thread(() -> {
                try {
                    java.io.File dir = new java.io.File(getCacheDir(), "updates");
                    dir.mkdirs();
                    java.io.File f = new java.io.File(dir, "Virsh-dnya.apk");
                    try (java.io.InputStream in = new java.io.FileInputStream(getApplicationInfo().sourceDir);
                         java.io.OutputStream os = new java.io.FileOutputStream(f)) {
                        byte[] b = new byte[65536]; int r; while ((r = in.read(b)) > 0) os.write(b, 0, r);
                    }
                    Uri u = androidx.core.content.FileProvider.getUriForFile(MainActivity.this, getPackageName() + ".files", f);
                    Intent i = new Intent(Intent.ACTION_SEND);
                    i.setType("application/vnd.android.package-archive");
                    i.putExtra(Intent.EXTRA_STREAM, u);
                    i.putExtra(Intent.EXTRA_TEXT, "Вірш дня — додаток для відео з біблійними віршами. Нові версії: https://github.com/radarpavel99-source/virsh-dnya/releases/latest");
                    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    runOnUiThread(() -> startActivity(Intent.createChooser(i, "Поділитися додатком")));
                } catch (Exception e) { android.util.Log.e("virsh", "shareApk", e); }
            }).start();
        }

        /* backup through the share sheet, e.g. to Google Drive */
        @JavascriptInterface
        public String shareText(String text, String filename) {
            try {
                java.io.File dir = new java.io.File(getCacheDir(), "updates");
                dir.mkdirs();
                java.io.File f = new java.io.File(dir, filename);
                try (java.io.FileOutputStream os = new java.io.FileOutputStream(f)) { os.write(text.getBytes("UTF-8")); }
                Uri u = androidx.core.content.FileProvider.getUriForFile(MainActivity.this, getPackageName() + ".files", f);
                Intent i = new Intent(Intent.ACTION_SEND);
                i.setType("application/json");
                i.putExtra(Intent.EXTRA_STREAM, u);
                i.putExtra(Intent.EXTRA_SUBJECT, filename);
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                runOnUiThread(() -> startActivity(Intent.createChooser(i, "Зберегти копію на…")));
                return "ok";
            } catch (Exception e) { return String.valueOf(e.getMessage()); }
        }

        @JavascriptInterface
        public String saveText(String text, String filename) {
            try {
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.Downloads.DISPLAY_NAME, filename);
                cv.put(MediaStore.Downloads.MIME_TYPE, "application/json");
                cv.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                if (uri == null) return "не вдалося створити файл";
                try (OutputStream os = getContentResolver().openOutputStream(uri)) { os.write(text.getBytes("UTF-8")); }
                return "ok";
            } catch (Exception e) { return String.valueOf(e.getMessage()); }
        }

        @JavascriptInterface
        public String votdGet() {
            android.content.SharedPreferences p = getSharedPreferences("votd", 0);
            return (p.getBoolean("on", true) ? "1" : "0") + "," + p.getInt("hour", 7);
        }

        @JavascriptInterface
        public String takeVotd() {
            String v = getIntent() == null ? null : getIntent().getStringExtra("votd");
            if (v != null) getIntent().removeExtra("votd");
            return v == null ? "" : v;
        }

        @JavascriptInterface
        public String ttsToFile(String text, String lang, float rate) {
            if (!ttsReady) return "init";
            int r = tts.setLanguage(Locale.forLanguageTag(lang));
            if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) return "missing";
            android.speech.tts.Voice v = bestVoice(lang); if (v != null) tts.setVoice(v);
            tts.setSpeechRate(rate); tts.setPitch(pitch());
            java.io.File f = new java.io.File(getCacheDir(), "voice.wav");
            return tts.synthesizeToFile(text.replaceAll("\\s*[—–]\\s*", ", "), null, f, "tofile") == TextToSpeech.SUCCESS ? "ok" : "error";
        }

        @JavascriptInterface
        public String httpGet(String url) { return url.startsWith("https://4.dbt.io/") ? AudioStore.get(url) : "ERR:host"; }
        @JavascriptInterface
        public void musicGet(String name, String url) {
            if (!name.matches("[a-z0-9]{1,40}") || !url.startsWith("https://archive.org/download/")) return;
            audio.music(name, url, (n, r) -> web.post(() -> web.evaluateJavascript("window.musDone&&musDone(" + org.json.JSONObject.quote(n) + "," + org.json.JSONObject.quote(r) + ")", null)));
        }

        @JavascriptInterface
        public String audioList() { return audio.list(); }

        @JavascriptInterface
        public void audioDelete(String key) { audio.delete(key); }

        @JavascriptInterface
        public void audioFromUrl(String url, String defKey, int defBook) { audio.fromUrl(url, defKey, defBook, audioCb); }

        @JavascriptInterface
        public void audioLibrivox(int book, int chapter) { audio.librivox(book, chapter, audioCb); }

        @JavascriptInterface
        public void ttsStop() { if (tts != null) tts.stop(); }

        @JavascriptInterface
        public void ttsSettings() {
            runOnUiThread(() -> {
                try { startActivity(new Intent("com.android.settings.TTS_SETTINGS")); }
                catch (Exception e) { try { startActivity(new Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)); } catch (Exception ignored) { } }
            });
        }

        @JavascriptInterface
        public void checkUpdates() { if (updater != null) updater.check(true); }

        @JavascriptInterface
        public boolean isPlay() { return BuildConfig.PLAY; }

        @JavascriptInterface
        public String version() {
            try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception e) { return ""; }
        }

        @JavascriptInterface
        public void copyText(String text) {
            runOnUiThread(() -> {
                android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                if (cm != null) cm.setPrimaryClip(android.content.ClipData.newPlainText("Опис", text));
            });
        }

        /** Opens the chosen app with the last saved video; "missing" if it is not installed (then shows the system chooser). */
        @JavascriptInterface
        public String shareTo(String target, String caption) {
            if (lastUri == null) return "немає відео";
            String[] pkgs;
            switch (target) {
                case "tiktok": pkgs = new String[]{"com.zhiliaoapp.musically", "com.ss.android.ugc.trill"}; break;
                case "instagram": pkgs = new String[]{"com.instagram.android"}; break;
                case "telegram": pkgs = new String[]{"org.telegram.messenger", "org.telegram.messenger.web", "org.thunderdog.challegram"}; break;
                case "viber": pkgs = new String[]{"com.viber.voip"}; break;
                case "whatsapp": pkgs = new String[]{"com.whatsapp", "com.whatsapp.w4b"}; break;
                case "messenger": pkgs = new String[]{"com.facebook.orca", "com.facebook.mlite"}; break;
                case "facebook": pkgs = new String[]{"com.facebook.katana", "com.facebook.lite"}; break;
                default: pkgs = new String[0];
            }
            String found = null;
            for (String p : pkgs) {
                try { getPackageManager().getPackageInfo(p, 0); found = p; break; } catch (PackageManager.NameNotFoundException ignored) { }
            }
            final String pkg = found;
            runOnUiThread(() -> {
                Intent i = new Intent(Intent.ACTION_SEND);
                i.setType(lastImage ? "image/*" : "video/*");
                i.putExtra(Intent.EXTRA_STREAM, lastUri);
                i.putExtra(Intent.EXTRA_TEXT, caption);
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                if (pkg != null) {
                    i.setPackage(pkg);
                    try { startActivity(i); return; } catch (Exception ignored) { i.setPackage(null); }
                }
                startActivity(Intent.createChooser(i, "Поділитися відео"));
            });
            return pkg != null || pkgs.length == 0 ? "ok" : "missing";
        }

        @JavascriptInterface
        public void shareLast() {
            if (lastUri == null) return;
            runOnUiThread(() -> {
                Intent i = new Intent(Intent.ACTION_SEND);
                i.setType(lastImage ? "image/*" : "video/*");
                i.putExtra(Intent.EXTRA_STREAM, lastUri);
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivity(Intent.createChooser(i, "Поділитися відео"));
            });
        }
    }
}

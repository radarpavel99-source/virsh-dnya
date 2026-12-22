package ua.virsh.app;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.json.JSONArray;
import org.json.JSONObject;

/** Audio Bible files kept in the app's storage as audio/<book>.<chapter>.mp3 (book 0-65, chapter from 1). */
class AudioStore {
    interface Cb { void on(String type, String data); }
    private final File dir;
    AudioStore(File filesDir) { dir = new File(filesDir, "audio"); dir.mkdirs(); }
    File dir() { return dir; }

    String list() {
        JSONArray a = new JSONArray();
        String[] n = dir.list();
        if (n != null) for (String s : n) if (s.endsWith(".mp3")) a.put(s.substring(0, s.length() - 4));
        return a.toString();
    }

    void delete(String key) { new File(dir, key + ".mp3").delete(); }

    /** background music track from archive.org into audio/music/<name>.mp3 */
    void music(String name, String url, Cb cb) {
        new Thread(() -> {
            File md = new File(dir, "music"); md.mkdirs();
            File f = new File(md, name + ".mp3"), tmp = new File(md, name + ".part");
            try {
                if (!f.exists()) {
                    HttpURLConnection c = open(url);
                    try (InputStream in = c.getInputStream(); OutputStream o = new java.io.FileOutputStream(tmp)) { copy(in, o); }
                    if (!tmp.renameTo(f)) throw new Exception("rename");
                }
                cb.on(name, "ok");
            } catch (Exception e) { tmp.delete(); cb.on(name, "ERR:" + e.getMessage()); }
        }).start();
    }

    /** small GET for JSON APIs (Bible Brain); returns body or "ERR:..." */
    static String get(String url) {
        try {
            HttpURLConnection c = open(url);
            int code = c.getResponseCode();
            InputStream in = code < 400 ? c.getInputStream() : c.getErrorStream();
            java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
            if (in != null) copy(in, o);
            String b = o.toString("UTF-8");
            return code < 400 ? b : "ERR:" + code + " " + b;
        } catch (Exception e) { return "ERR:" + e.getMessage(); }
    }

    private static HttpURLConnection open(String url) throws Exception {
        for (int i = 0; i < 6; i++) {
            HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(20000); c.setReadTimeout(60000);
            c.setRequestProperty("User-Agent", "VirshDnya/1.0 (Android)");
            c.setInstanceFollowRedirects(false);
            int code = c.getResponseCode();
            if (code >= 300 && code < 400) { url = new URL(new URL(url), c.getHeaderField("Location")).toString(); c.disconnect(); continue; }
            if (code != 200) throw new Exception("HTTP " + code);
            return c;
        }
        throw new Exception("забагато перенаправлень");
    }

    private static void copy(InputStream in, OutputStream out) throws Exception {
        byte[] b = new byte[65536]; int r; while ((r = in.read(b)) > 0) out.write(b, 0, r);
    }

    /** last two numbers of a file name = book (1-66) and chapter; one number = chapter of defBook */
    private static String keyOf(String name, int defBook) {
        String base = name.replaceAll(".*/", "").replaceAll("\\.[^.]+$", "");
        Matcher m = Pattern.compile("\\d+").matcher(base);
        java.util.ArrayList<Integer> n = new java.util.ArrayList<>();
        while (m.find()) { try { n.add(Integer.parseInt(m.group())); } catch (Exception ignored) { } }
        if (n.size() >= 2) { int b = n.get(n.size() - 2), c = n.get(n.size() - 1); if (b >= 1 && b <= 66 && c >= 1) return (b - 1) + "." + c; }
        if (n.size() >= 1 && defBook >= 0 && n.get(n.size() - 1) >= 1) return defBook + "." + n.get(n.size() - 1);
        return null;
    }

    /** a .zip of chapter files, or one audio file for defKey */
    void fromUrl(String url, String defKey, int defBook, Cb cb) {
        new Thread(() -> {
            try {
                cb.on("progress", "Завантажую…");
                HttpURLConnection c = open(url);
                File tmp = new File(dir.getParentFile(), "dl.tmp");
                long total = c.getContentLengthLong(), got = 0; long last = 0;
                try (InputStream in = new BufferedInputStream(c.getInputStream()); OutputStream out = new FileOutputStream(tmp)) {
                    byte[] b = new byte[65536]; int r;
                    while ((r = in.read(b)) > 0) { out.write(b, 0, r); got += r;
                        if (got - last > 1_000_000) { last = got; cb.on("progress", "Завантажено " + (got >> 20) + " МБ" + (total > 0 ? " з " + (total >> 20) + " МБ" : "")); } }
                }
                byte[] head = new byte[4];
                try (InputStream in = new java.io.FileInputStream(tmp)) { in.read(head); }
                int n = 0;
                if (head[0] == 'P' && head[1] == 'K') {
                    cb.on("progress", "Розпаковую…");
                    try (ZipInputStream z = new ZipInputStream(new java.io.FileInputStream(tmp))) {
                        ZipEntry e;
                        while ((e = z.getNextEntry()) != null) {
                            String nm = e.getName().toLowerCase();
                            if (e.isDirectory() || !nm.matches(".*\\.(mp3|m4a|ogg|opus|wav|aac)$")) continue;
                            String key = keyOf(e.getName(), defBook);
                            if (key == null) continue;
                            int us = defKey.indexOf('_'); if (us > 0) key = defKey.substring(0, us + 1) + key;
                            try (OutputStream out = new FileOutputStream(new File(dir, key + ".mp3"))) { copy(z, out); }
                            n++;
                        }
                    }
                    tmp.delete();
                } else {
                    if (!tmp.renameTo(new File(dir, defKey + ".mp3"))) throw new Exception("не вдалося зберегти");
                    n = 1;
                }
                if (n == 0) throw new Exception("в архіві не знайшлося аудіофайлів з номерами книг і розділів у назвах");
                cb.on("ready", list() + "|" + n + "|" + defKey);
            } catch (Exception e) { cb.on("error", String.valueOf(e.getMessage())); }
        }).start();
    }

    /** King James read by LibriVox volunteers (public domain): find the book's recording and fetch one chapter */
    void librivox(int book, int chapter, Cb cb) {
        new Thread(() -> {
            try {
                String key = "en_" + book + "." + chapter;
                if (new File(dir, key + ".mp3").exists()) { cb.on("ready", list() + "|0|" + key); return; }
                cb.on("progress", "Шукаю запис у LibriVox…");
                String num = String.format(java.util.Locale.US, "%02d", book + 1);
                String q = "https://librivox.org/api/feed/audiobooks/?format=json&extended=1&limit=20&title=" + java.net.URLEncoder.encode("^Bible (KJV) " + num, "UTF-8");
                HttpURLConnection c = open(q);
                String body;
                try (InputStream in = c.getInputStream()) { java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream(); copy(in, o); body = o.toString("UTF-8"); }
                JSONArray books = new JSONObject(body).getJSONArray("books");
                String link = null;
                for (int i = 0; i < books.length() && link == null; i++) {
                    JSONObject bk = books.getJSONObject(i);
                    if (!bk.optString("title").startsWith("Bible (KJV) " + num)) continue;
                    JSONArray secs = bk.optJSONArray("sections");
                    if (secs == null) continue;
                    for (int j = 0; j < secs.length(); j++) {
                        JSONObject s = secs.getJSONObject(j);
                        String t = s.optString("title");
                        Matcher m = Pattern.compile("(\\d+)\\s*$").matcher(t);
                        int ch = m.find() ? Integer.parseInt(m.group(1)) : s.optInt("section_number");
                        if (ch == chapter) { link = s.optString("listen_url"); break; }
                    }
                    if (link == null && secs != null && chapter <= secs.length()) link = secs.getJSONObject(chapter - 1).optString("listen_url");
                }
                if (link == null || link.isEmpty()) throw new Exception("для цього розділу запису в LibriVox немає");
                cb.on("progress", "Завантажую аудіо розділу…");
                HttpURLConnection a = open(link);
                File tmp = new File(dir, key + ".part");
                try (InputStream in = a.getInputStream(); OutputStream out = new FileOutputStream(tmp)) { copy(in, out); }
                tmp.renameTo(new File(dir, key + ".mp3"));
                cb.on("ready", list() + "|1|" + key);
            } catch (Exception e) { cb.on("error", String.valueOf(e.getMessage())); }
        }).start();
    }
}

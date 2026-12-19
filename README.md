# Вірш дня

Android app and web page for making vertical 9:16 TikTok videos of Bible verses, with text animation, generated background music and a built-in Bible (Ukrainian Ohienko and Kulish 1903, Russian Synodal, English KJV) with cross-references, verse copying, and import of other translations the user owns (MyBible .SQLite3, Zefania XML, JSON) that stay on the device.

Credits: Kulish 1903 text from seesmof/Open-Bible-API (CC0); cross-references from OpenBible.info (CC BY); SQLite reader sql.js (MIT, see web/lib/sql.js-LICENSE.txt).

- `web/index.html` — the whole app (also runs in a browser).
- `bible/*.json` — Bible texts: an array of books, each an array of chapters, each an array of verse strings. Source: [scrollmapper/bible_databases](https://github.com/scrollmapper/bible_databases).
- `android/` — WebView wrapper with offline fonts, saving to the gallery, sharing and self-update.
- `tools/build_assets.py` — copies the web app and Bible texts into the Android assets.

## Releases and auto-update

Every push to `main` builds a signed APK and publishes it as a GitHub release tagged `v<versionCode>`. The app checks the latest release on start and offers to install a newer one. The repository must be public for the app to see releases.

Signing uses the `ANDROID_KEYSTORE_B64` (or `KEYSTORE_BASE64`) Actions secret (a base64-encoded keystore, password `android`, alias `androiddebugkey`). Keep the same key: Android refuses updates signed with a different one.

## Local build

```
python3 tools/build_assets.py
cd android && gradle assembleRelease
```

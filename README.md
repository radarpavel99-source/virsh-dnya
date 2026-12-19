# Вірш дня

Android app and web page for making vertical 9:16 TikTok videos of Bible verses, with text animation, generated background music and a built-in Bible in four translations (Ukrainian Ohienko, Russian Synodal, English KJV, Polish Gdańska).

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

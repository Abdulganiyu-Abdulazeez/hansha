# Hansha

*Hansha* (反射) means "reflection". It began as an advice generator and is now a reflection app: an Android home-screen card that shows a **Bible verse, Qur'an ayah, quote or proverb** and turns to a new one **every 2 minutes**. Users pick **only one** kind, **all** of them, or a **custom** mix.

| Part | Folder | What it is |
|---|---|---|
| Android app + home-screen card | [`android/`](android) | Kotlin, no UI framework, minSdk 26 (Android 8) |
| Landing page | repo root (`src/`, `index.html`) | Vue 3 + Vite; one page whose job is the APK download |
| Online adages (optional) | [`supabase/`](supabase) | One read-only table |
| Product docs | [`docs/`](docs) | [PRD](docs/PRD.md), [project report](docs/REPORT.md) |

## Landing page

```sh
npm install
npm run dev      # http://localhost:5173
npm run build    # static site in dist/
```

The download buttons point to `/downloads/hansha.apk`, which is served from `public/downloads/hansha.apk`. Copy each new APK there before you deploy. `dist/` can go on any static host (Vercel, Netlify, GitHub Pages).

## Android app

Requirements: JDK 17 and the Android SDK (platform 36, build-tools 36.1.0).

```sh
cd android
./gradlew assembleRelease     # app/build/outputs/apk/release/app-release.apk
./gradlew installDebug        # install on a connected phone or emulator
```

**Signing.** Release builds use `android/keystore.properties` and `android/hansha-release.jks`. Neither is in git. Back up both: without the same key you can't ship an update that installs over the existing app. If they're missing, the release build is signed with the debug key.

**Supabase (optional).** To also pull adages from Supabase, create `android/supabase.properties`:

```properties
url=https://YOUR-PROJECT.supabase.co
key=YOUR_PUBLISHABLE_OR_ANON_KEY
```

Then run [`supabase/migrations/001_adages.sql`](supabase/migrations/001_adages.sql) in the Supabase SQL editor. Without this file the app uses its 36 bundled proverbs.

### How the card works

- `ReflectionWidget` is an `AdapterViewFlipper` with `flipInterval = 120000`, so the launcher turns the card. There are no wake-ups and no battery cost.
- Item *N* of the saved pool runs during the *N*th 2-minute slot of the clock (`slotIndex()` in `Store.kt`). `TickReceiver` (a non-waking alarm) re-aligns the card at each slot. The app opens on the same item, so app and card always match.
- `RefreshWorker` (WorkManager) fetches fresh content every 6 hours on any network.

### Content sources (no API keys)

| Kind | Source |
|---|---|
| Bible | bible-api.com, World English Bible (public domain) |
| Qur'an | api.alquran.cloud, Uthmani Arabic + Saheeh International |
| Quotes | api.quotable.kurokeita.dev, zenquotes.io, dummyjson.com |
| Adages | bundled list + Supabase `adages` table (optional) |

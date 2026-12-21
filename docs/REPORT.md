# Hansha: Project Report

**Date:** 21 December 2026  ·  **Branch:** `feat/hansha-reflections`  ·  **Version:** 1.0.0 (versionCode 1)

## 1. What was asked

Turn the Hansha advice-generator repo into a reflection product:

- An Android app whose home-screen card shows Bible verses, Qur'an ayat, quotes and adages, turning every **2 minutes**
- A preference to show **only one** kind, **all**, or a **custom** mix
- Open-source scripture APIs and the largest free quote sources
- A web landing page whose only job is the APK download
- Supabase if needed
- A white, black and green look that isn't template-like; animations; mobile-first and fully responsive
- The add-to-home-screen prompt shown automatically after setup
- The app opening on the reflection currently on the home screen

## 2. What was delivered

| Deliverable | Location | Status |
|---|---|---|
| Android app + home-screen card | `android/` | Built, signed, tested on the Pixel 9 emulator (Android 16) |
| Release APK (254 KB) | `public/downloads/hansha.apk` | Linked from every download button |
| Landing page (Vue 3 + Vite) | `src/App.vue`, `src/assets/main.css`, `index.html` | Builds; checked at 1009px, 414px, 375px and 320px |
| Supabase schema + seed | `supabase/migrations/001_adages.sql` | Written; **not applied** (see §6) |
| PRD | `docs/PRD.md` | Done |
| README | `README.md` | Rewritten for the new project |

## 3. How it works

```
 ┌──────────── Android phone ────────────┐
 │  MainActivity (settings)              │
 │   └ live card = widget_item.xml       │◄── same layout and clock ──┐
 │                                       │                            │
 │  ReflectionWidget (home screen)       │                            │
 │   └ AdapterViewFlipper, 120 s flips   │                            │
 │   └ TickReceiver: re-aligns each slot │                            │
 │  Store (SharedPreferences)            │── pool[slotIndex(now)] ────┘
 │  RefreshWorker (WorkManager, 6 h) ────┼──► bible-api.com
 └───────────────────────────────────────┘    api.alquran.cloud
                                              Quotable · ZenQuotes · DummyJSON
                                              Supabase adages (optional)
```

**One clock.** Reflection *N* of the saved pool is "current" during the *N*th 2-minute slot since 1970 (`slotIndex()` in `Store.kt`). The app and every card read the same pool in the same order, so they always agree.

**No battery cost.** The launcher's flipper turns the card. `TickReceiver` is an inexact, non-waking alarm: it re-aligns the card at slot boundaries but never wakes the phone. The network is used only during syncs (every 6 h, on preference changes, or on demand).

**Offline.** The last pool is kept on the phone. On first run with no network, a built-in set (36 proverbs plus a few verses, ayat and quotes) is shown.

## 4. Test results

Tested on the Android emulator (Pixel 9, Android 16) with the signed release APK.

| # | Test | Result |
|---|---|---|
| 1 | Install and launch; no crash in logcat | ✅ Pass |
| 2 | First launch syncs from every API | ✅ 60 reflections fetched |
| 3 | App opens on the live card, with countdown | ✅ "Next in 0:21" etc. |
| 4 | **Only one** → Qur'an: only ayat, with Arabic | ✅ Pool of 10 ayat |
| 5 | Add-to-home-screen prompt appears **automatically** after the first preference change | ✅ Android's "Add to home screen" sheet appeared |
| 6 | Card on the home screen shows the **same** reflection as the app | ✅ Both "Adh-Dhaariyat 51:49" |
| 7 | At the 2-minute boundary both turn to the **same** next reflection | ✅ Both "Ash-Shu'araa 26:83" |
| 8 | Button changes to "Card is on your home screen" once placed | ✅ Pass |
| 9 | Android 12+ splash shows the full icon | ✅ Fixed (icon on a black disc) |
| 10 | Landing page: no horizontal scroll at 320 / 375 / 414px | ✅ Pass |
| 11 | Landing page: tap targets ≥ 40px on phones (44px for buttons) | ✅ Pass after enlarging nav links |
| 12 | Landing page: Only one / All / Custom demo filters the preview | ✅ Pass |
| 13 | Landing page: preview turns every 13 s; word reveal works in background tabs | ✅ Pass (a bug that left the text hidden was found and fixed) |
| 14 | Landing page: download button serves the APK and shows its size | ✅ "0.2 MB" |

**Not tested yet:** a real phone (only the emulator); launchers other than Pixel Launcher (Samsung One UI, Xiaomi, Tecno and Infinix all handle widgets a little differently); devices with aggressive battery savers; Android 8–11.

## 5. Problems met and fixed

| Problem | Fix |
|---|---|
| The first message had no repo link, so work started in a temporary folder | Cloned `hansha`, moved everything in, renamed the app Reflect → Hansha, deleted the stale copy |
| No JDK on the machine; the winget installer stalled at an admin prompt | A portable Temurin JDK 17 and Gradle 8.13 in `C:\Users\USER\.jdks` (no admin needed) |
| Corrupt Gradle cache from an interrupted build | Stopped the daemons and cleared `~/.gradle/caches/8.13/transforms` |
| Landing text vanished after the first turn when the tab was in the background | Removed the dependence on `requestAnimationFrame` |
| Supabase free-tier limit (2 active projects) blocked a new project | App works without it; the schema is ready to apply (§6) |
| Splash icon's white line invisible on white | Android 12+ splash icon background set to black; icon scaled into the safe zone |

## 6. Open items

1. **Supabase is not live.** Your org already has 2 active free projects (Eventic, mirror-me). To enable online adages, pause one of those (or upgrade) and create a project, then follow the README. Until then the 36 bundled proverbs are used.
2. **Real-device testing** on the launchers your users have (see §4).
3. **Licensing check before any commercial use:** the World English Bible is public domain; the Saheeh International translation is served by AlQuran Cloud and has its own terms.
4. **Hosting:** the landing page is not deployed yet.
5. The landing page loads Google Fonts. If you prefer no third-party requests, self-host the three fonts.

## 7. External connections and permissions

**Permissions declared:** `INTERNET`, `ACCESS_NETWORK_STATE`. WorkManager adds `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED` and `FOREGROUND_SERVICE` automatically. There are no runtime permission prompts. Placing the card uses Android's own confirm sheet.

| Host | Used for | Key needed |
|---|---|---|
| bible-api.com | Bible verses | No |
| api.alquran.cloud | Qur'an Arabic + English | No |
| api.quotable.kurokeita.dev | Quotes (~2,100) | No |
| zenquotes.io | Quotes | No (rate limited: 5 requests / 30 s) |
| dummyjson.com | Quotes fallback (~1,450) | No |
| *your-project*.supabase.co | Adages (optional) | Publishable/anon key (safe in the app; read-only RLS) |
| fonts.googleapis.com | Landing page fonts only | No |

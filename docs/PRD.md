# Hansha: Product Requirements Document

| | |
|---|---|
| Product | Hansha: an Android app and home-screen card for reflections |
| Platforms | Android 8.0+ (APK); landing page on the web (download only) |
| Version | 1.0.0 |
| Date | 14 December 2026 |
| Status | Built and emulator-tested (see REPORT.md) |

## 1. Summary

Hansha puts a short reflection on the user's Android home screen: a Bible verse, a Qur'an ayah, a quote or a proverb. The card turns to a new reflection every **2 minutes**. The user decides what the card shows: **only one** kind, **all** kinds, or a **custom** mix. The app itself is a settings screen. It opens on the exact reflection the home-screen card is showing at that moment. The website is a single landing page whose only job is getting people to download the APK.

## 2. Problem and goal

People who want scripture or wisdom in their day must open an app on purpose, so most days they don't. The home screen is the screen they see most. Hansha puts the words there, so reading takes a glance and no effort.

**Goals**
1. Within 60 seconds of installing, the user has a working card on the home screen.
2. The card shows only the kinds of reflection the user chose.
3. The card changes every 2 minutes without noticeable battery drain.
4. It works offline once it has synced.

**Non-goals (v1)**: accounts, social sharing, notifications, iOS, Play Store listing, user-written reflections.

## 3. Users

- **The faithful reader**: Christian or Muslim, wants a verse or ayah in front of them through the day. Usually picks **Only one** (Bible or Qur'an).
- **The reflective generalist**: wants a mix of scripture, quotes and proverbs. Picks **All** or **Custom**.
- **The interfaith household**: one phone, several traditions. Picks **Custom** (for example Bible + Qur'an + proverbs).

Primary market: Nigeria and similar mobile-first, Android-majority regions. Sideloaded APKs are common there, and data costs matter.

## 4. User stories

| # | As a… | I want… | So that… |
|---|---|---|---|
| U1 | new user | to choose only one kind, all kinds, or a custom mix | the card fits my faith and taste |
| U2 | new user | to be offered the home-screen card as soon as I set my preference | I don't have to hunt through the widget menu |
| U3 | user | the app to open on the reflection my home screen is showing now | the app and card feel like one thing |
| U4 | user | the card to change every 2 minutes | each glance can show something new |
| U5 | Muslim user | the Arabic shown with the translation, or hidden | I read it the way I prefer |
| U6 | user on limited data | the card to keep working offline | I don't miss reflections without data |
| U7 | visitor to the website | to download the APK in one tap on my phone | I can install it straight away |

## 5. Functional requirements

### 5.1 Preferences
- **FR1** A three-way mode control: *Only one*, *All*, *Custom*.
  - *Only one*: the four kinds act as a single-choice list; tapping one selects only that one.
  - *All*: all four are ticked and locked.
  - *Custom*: any combination; at least one kind must stay ticked (a message explains this).
- **FR2** Kinds: Bible verses, Qur'an ayat, quotes, adages and proverbs.
- **FR3** Toggle: show Arabic text with ayat (default on).
- **FR4** Every change fetches fresh content for the new selection and updates the card immediately.

### 5.2 Home-screen card (widget)
- **FR5** A resizable card (default 4×2 cells, minimum 3×1) showing the kind, the Arabic (when relevant), the text and the reference or author.
- **FR6** The card turns every 2 minutes. Item *N* of the pool runs during the *N*th 2-minute slot of the clock, so the app and every card agree.
- **FR7** Tapping the card opens the app.
- **FR8** Right after the user first sets a preference, the app asks Android to place the card on the home screen. It asks once, and never if a card already exists. A button covers it afterwards.

### 5.3 App screen
- **FR9** The first section is the live card, drawn with the same layout as the home-screen card and showing the same current reflection. Below it: "On your home screen now" and a countdown ("Next in 1:42") with a draining green line.
- **FR10** Then the preferences (FR1 to FR3), a "Fetch new reflections" button and a sync status line ("40 reflections · updated 3 minutes ago").

### 5.4 Content and sync
- **FR11** Sources, all free and without API keys:
  - Bible: bible-api.com (World English Bible, public domain), 10 random verses per sync
  - Qur'an: api.alquran.cloud (Uthmani Arabic + Saheeh International English), 10 random ayat out of 6,236
  - Quotes: Quotable (about 2,100 quotes), ZenQuotes, DummyJSON (about 1,450) as fallback; up to 20 per sync, 280 characters at most
  - Adages: a bundled set of 36 proverbs, plus the Supabase `adages` table when configured
- **FR12** A background sync every 6 hours on any network, plus on demand.
- **FR13** Kinds are interleaved so consecutive cards differ.
- **FR14** Offline fallback: the last synced pool; if there has never been a sync, a built-in set.

### 5.5 Landing page
- **FR15** A single page: hero with a live rotating reflection and phone mockup, an interactive Only one / All / Custom demo, how it works (3 steps), sources, FAQ and a closing download section.
- **FR16** Every download button links to `downloads/reflect.apk` and shows the file size when available.
- **FR17** The demo turns every 13 seconds and says the phone turns every 2 minutes.

## 6. Non-functional requirements

| Area | Requirement |
|---|---|
| Mobile-first | The site works from 320px wide with no horizontal scroll; touch targets are at least 44px on phones. The app is portrait-first and scrolls on small screens. |
| Battery | No wake-ups: the launcher turns the card. A non-waking alarm re-syncs it at slot boundaries. Network only on sync. |
| Data | About 20 small JSON requests per sync, under 100 KB. |
| Privacy | No account, no analytics, no personal data. Preferences stay on the phone. |
| Accessibility | WCAG AA contrast (black on white, white on black); screen-reader labels; the site respects reduced motion. |
| Visual design | White, black and one moss green (#2F6B4E, with #7FB79A on black). Serif for reflection text, sans-serif for the interface. |
| Size | APK under 5 MB (release build, minified). |

## 7. Permissions and external connections

**Android permissions:** `INTERNET` and `ACCESS_NETWORK_STATE` are declared. WorkManager adds `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED` and `FOREGROUND_SERVICE` for its scheduler. There is no runtime permission prompt. Placing the card uses Android's own "Add to home screen" dialog.

**Hosts the app contacts:** `bible-api.com`, `api.alquran.cloud`, `api.quotable.kurokeita.dev`, `zenquotes.io`, `dummyjson.com`, and `<project>.supabase.co` (optional).

## 8. Success metrics

- At least 70% of installs place the card within their first session.
- A card is still on the home screen 7 days after install for at least 50% of users.
- Sync success rate of at least 95%.
- No battery complaints.

## 9. Risks

| Risk | Mitigation |
|---|---|
| A free API goes down or rate-limits | Several quote sources, a bundled offline set, and the pool survives failures |
| Some launchers ignore the flip timer | Clock-aligned re-sync alarm (FR6) |
| Sideloading puts users off | Clear install steps on the landing page; a Play Store listing later |
| Translation licensing | WEB is public domain; Saheeh International is served by AlQuran Cloud. Confirm terms before a commercial launch. |

## 10. Later

Play Store release; iOS widget; lock-screen card; Yoruba, Hausa and Arabic interface; choosing translations; favourites; a daily verse notification (opt-in).

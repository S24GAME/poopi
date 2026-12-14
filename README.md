# Upgrading Self – Life OS

> **Never Give Up. Keep Upgrading Yourself.**

Upgrading Self is a premium, dark-mode-first Android "Life Operating System": one
dashboard for your mind, discipline, learning, career, finance, fitness, health,
Deen (optional), and screen time — with an AI life coach, gamification
(XP, levels, streaks, achievements, challenges), analytics, and a voice coach.
It is offline-first (Room + DataStore) with optional Firebase cloud sync, and
supports **English, Bangla (বাংলা), and Urdu (اردو, RTL)**.

## Modules

| Module | What's inside |
| --- | --- |
| **Command Dashboard** | Overall Life Progress ring, total XP/level/streak, AI Next Best Action, and a bento grid of the 9 life pillars (Mind, Discipline, Learning, Career, Finance, Fitness, Health, Deen, Screen Time). Every pillar card shows progress bar, XP, level, streak, AI feedback, and achievement; tapping opens a detail sheet with daily/weekly/monthly progress. Daily, weekly, and monthly goals can be added for any pillar. |
| **AI Life Coach** | Chat coach with memory of your pillars/goals, auto daily plan generation, honest-audit and motivation actions, voice input, personalities (Calm Mentor, Friendly, Strict Coach) and an optional light-hearted Roast Mode (encouraging, never humiliating). |
| **Learning Lab** | AI Tutor (lesson + flashcards + quiz generation), coding / English / business / AI skills / marketing categories, reading & course tracker, skill progress, and free-resource recommendations. |
| **Career & Earn** | Resume, portfolio, job, internship, scholarship, freelancing, side-hustle and business-plan trackers, plus AI interview practice and roadmap tools. Legitimate paths only — **no earnings are promised or guaranteed**. |
| **Finance Vault** | Income, expenses, budgets, savings goals, emergency fund, assets/liabilities, net worth, financial-freedom progress, report summary, and an AI finance coach. |
| **Fitness & Pose Cam** | Home/gym/strength plans with progressive overload, workout logging, nutrition, water and sleep trackers, exercise progress, and — only with camera permission — CameraX + ML Kit pose detection for rep counting and posture feedback, plus progress-photo AI form review. |
| **Self Defense & SOS** | Situational awareness, escape-first safety education, emergency contacts, quick-dial and SOS SMS intents (you confirm in your dialer/messaging app). |
| **Screen Control** | Real app-usage/screen-time stats (with Usage Access), focus sessions with unlock delay, Do-Not-Disturb notification control, per-app/website focus limits, focus reports, and AI distraction analysis. Privacy-respecting: usage data stays on device unless you sync. |
| **AI Voice Coach** | Scheduled voice reminders (morning motivation, workout, study, hydration, optional prayer, bedtime) via WorkManager + text-to-speech, with Friendly / Strict Coach / Calm Mentor personalities and optional Roast Mode. |
| **Islamic (Deen)** *(optional, toggleable)* | Prayer times (calculated on device, optional coarse location), Quran page tracking, daily hadith, daily dua, tasbih counter including voice tasbih, Islamic goals, and Deen progress. |
| **Analytics** | Daily / weekly / monthly / yearly reports with charts for learning, finance, fitness, screen time, discipline, and overall growth. |
| **XP & Challenges** | XP, levels, achievements, milestone rewards, streaks, and daily/weekly/monthly challenges. |
| **Settings** | Language (English/Bangla/Urdu), dark theme, coach personality, roast mode, Deen module toggle, unlock delay, account and cloud sync. |

The AI also personalizes the **Next Best Action** — Learn, Exercise, Save Money,
Rest, Read, or Practice Skills — from your current pillar progress.

## Tech stack

- **Kotlin + Jetpack Compose (Material 3)**, glassmorphism bento cards, animated
  progress rings, custom fonts (Outfit, Plus Jakarta Sans, JetBrains Mono)
- **minSdk 24, target/compile SDK 36**, applicationId
  `com.aistudio.upgradingself.kmvqzx`
- **Room** (offline database), **DataStore** (settings), **WorkManager** (reminders)
- **Firebase**: Auth (Google Sign-In via Credential Manager), Cloud Firestore
  (sync + security rules in `firestore.rules`), App Check, and
  **Firebase AI Logic (Gemini)** for the coach/tutor/next-best-action features
- **CameraX + ML Kit Pose Detection** for the fitness camera
- Play Services Location (optional, coarse) for prayer times / SOS

## Build it

### Option A — Download a ready APK from GitHub Actions (easiest)

1. Open the repository's **Actions** tab → **Android CI** → latest successful run
   on `main`.
2. Download the **`upgrading-self-debug-apk`** artifact and unzip it.
3. Install `app-debug.apk` on your Android phone (you may need to allow
   "install from unknown sources" for your browser/file manager).

CI runs the unit tests and `assembleDebug` on every push/PR to `main`.
The APK is **debug-signed** (CI generates a throwaway `debug.keystore`), so it is
for testing, not a Play Store release.

### Option B — Android Studio

1. Install Android Studio with **JDK 17** and the **Android 36** SDK platform.
2. Clone/open this project and let Gradle sync.
3. The debug signing config expects `debug.keystore` in the project root
   (git-ignored). If it is missing, generate one:

   ```bash
   keytool -genkeypair -v -keystore debug.keystore -storepass android \
     -keypass android -alias androiddebugkey -keyalg RSA -keysize 2048 \
     -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
   ```

4. Run the `app` configuration on a device/emulator (API 24+).

### Option C — Command line

```bash
./gradlew testDebugUnitTest   # unit tests
./gradlew assembleDebug       # APK at app/build/outputs/apk/debug/
```

## Hosting on Render (backend API + landing page)

Render hosts the **backend** in [`server/`](server/) — the Android app itself
is built by GitHub Actions above and can call this service for AI coaching and
daily plans. The repo is Render-ready via [`render.yaml`](render.yaml):

1. In the [Render Dashboard](https://dashboard.render.com/): **New → Blueprint**,
   connect this GitHub repository. Render reads `render.yaml` automatically
   (Node 20, free plan, `rootDir: server`, health check `/api/health`).
2. Optional but recommended: set **`GEMINI_API_KEY`** in Render →
   Environment (never commit it). With a key, `/api/coach` uses Gemini;
   without one, the built-in rule-based coach answers instead.
3. Deploy. Your service URL will look like
   `https://upgrading-self.onrender.com` — open it for the landing page, or
   check `https://upgrading-self.onrender.com/api/health`.

API endpoints:

| Endpoint | What it does |
| --- | --- |
| `GET /` | Landing page |
| `GET /api/health` | Health check |
| `GET /api/modules` | Pillars + modules list |
| `GET /api/quote?lang=en\|bn\|ur` | Daily motivation |
| `POST /api/coach` | `{message, pillars, personality, language}` → coach reply + Next Best Action |
| `POST /api/plan` | `{pillars}` → daily plan focused on your weakest pillars |

Run it locally with `cd server && npm start` (tests: `npm test`).
Note: Render's free plan sleeps after inactivity, so the first request after
a while can take ~30–60 seconds to wake up.

### Telegram Bot (hosted on Render)

The same Render service runs the **Upgrading Self Telegram Bot** in webhook
mode (`server/telegram.js`, endpoint `POST /telegram/webhook`):

1. On Telegram, open **@BotFather** → `/newbot` → choose a name and username,
   and copy the bot token.
2. In Render → your service → **Environment**, set `TELEGRAM_BOT_TOKEN` to
   that token. **Never commit the token or share it in chat.**
   (`TELEGRAM_WEBHOOK_SECRET` is generated automatically from `render.yaml`.)
3. Deploy/redeploy. On startup the server registers the webhook itself using
   Render's `RENDER_EXTERNAL_URL`, so there is nothing else to configure.
4. Open your bot on Telegram and send `/start`.

Bot commands: `/start`, `/dashboard` (pillar progress, XP, level, streak),
`/coach <message>` (AI Life Coach), `/plan`, `/quote`, `/done` (+25 XP),
`/lang` (English / বাংলা / اردو), `/help` — with inline buttons for
everything. Any normal message also goes to the AI coach.

Bot progress is currently kept in memory, so it resets when the Render
service restarts; add a database (Render Postgres or Firestore) for
permanent progress.

### Telegram Mini App

The Mini App lives at **`/miniapp`** on the same Render service
(`server/public/miniapp.html`) — a premium dark Life OS dashboard with
pillar progress bars, overall progress ring, XP/level/streak, Next Best
Action, AI Coach chat, daily plan, daily quote, and English/Bangla/Urdu,
using the Telegram WebApp SDK (theme, haptics, user greeting).

- In the bot, tap **🚀 Open Mini App** (shown automatically once deployed,
  using Render's public URL).
- Optional: in @BotFather, set the bot's **Menu Button** URL to
  `https://<your-service>.onrender.com/miniapp` so users can open it anytime.
- Mini App progress is saved on the device (`localStorage`) for now.

## Firebase / Gemini setup (for sign-in, sync, and AI)

The app **compiles** without Firebase configuration (useful for CI), and its
data layer is offline-first once you are signed in — but Google Sign-In, cloud
sync, and AI features need your own Firebase project, so add the config below
before expecting a usable first run:

1. Create a project in the [Firebase console](https://console.firebase.google.com/)
   and add an Android app with package name
   `com.aistudio.upgradingself.kmvqzx`.
2. Download **`google-services.json`** and place it at `app/google-services.json`.
   It is not committed to this repo. Without it, the build still succeeds
   (the google-services plugin is set to warn) and Google Sign-In reports that
   it is not configured yet, instead of failing compilation.
3. In Firebase Authentication, enable the **Google** sign-in provider, and add
   your debug (and later release) **SHA-1** fingerprints so Credential Manager
   sign-in works.
4. Create a **Cloud Firestore** database and deploy `firestore.rules`
   (`firebase deploy --only firestore:rules`, see `firebase.json`).
5. Enable **Firebase AI Logic** (Gemini) and **App Check** for the app.
   No Gemini API key is stored in the app or repo — see `.env.example`.
   The Firestore database id and reCAPTCHA site key used by App Check live in
   `app/src/main/res/values/firebase_applet_config.xml`; replace them with your
   own project's values when you fork.

**Never commit secrets**: `.env`, keystores (`*.jks`, `*.keystore`),
`key.properties`, and service-account JSON are git-ignored. Release signing reads
`KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` from the environment.

## Privacy & permissions

Permissions are requested just-in-time, only when you use the feature:

| Permission | Used for | Required? |
| --- | --- | --- |
| Camera | Pose/rep/posture tracking, progress photos | Optional |
| Microphone | Voice input to the coach, voice tasbih | Optional |
| Notifications | Voice-coach reminders | Optional |
| Coarse location | Prayer-time calculation, SOS message | Optional |
| Usage Access (special) | Screen-time / app-usage stats | Optional |
| Do Not Disturb access (special) | Focus-mode notification control | Optional |
| Internet | Firebase sync and AI features | For online features |

The app does **not** use an Accessibility Service. Health, fitness, finance, and
career content is educational self-tracking, not medical, financial, or
professional advice.

## Project structure

```
app/src/main/java/com/example/
  MainActivity.kt          Entry point, App Check init
  core/                    Localization (EN/BN/UR), prayer times, screen usage,
                           voice coach, Google auth, App Check
  data/                    Repository, Room entities/DAO/database, DataStore,
                           Gemini AI service, Firestore sync
  ui/                      Navigation shell, view models, theme, components,
                           and one screen per module
firestore.rules            Firestore security rules
.github/workflows/         Android CI (tests + debug APK artifact)
```

## Roadmap

- True app/website blocking during focus (requires a user-enabled Accessibility
  Service or VPN-based filter, with explicit consent and Play policy review)
- More accurate on-device rep counting and posture scoring per exercise
- Richer cloud sync (conflict resolution, attachments for progress photos)
- Wear OS / home-screen widgets for streaks, water, and next best action
- Full string-resource localization of every screen (core UI is already EN/BN/UR)

---

**Never Give Up. Keep Upgrading Yourself.**

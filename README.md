<div align="center">

<h1>📡 DAY-1 RADAR</h1>
<p><strong>Automated Play Store Release Telemetry &amp; Native Android Client</strong></p>

<p>
  <img src="https://img.shields.io/badge/Python-3.11-0D1117?style=flat-square&logo=python&logoColor=3776AB" alt="Python" />
  <img src="https://img.shields.io/badge/Automation-GitHub_Actions-0D1117?style=flat-square&logo=github-actions&logoColor=2088FF" alt="GitHub Actions" />
  <img src="https://img.shields.io/badge/Webhook-Discord-0D1117?style=flat-square&logo=discord&logoColor=5865F2" alt="Discord" />
  <img src="https://img.shields.io/badge/Android-Kotlin_%2B_Compose-0D1117?style=flat-square&logo=kotlin&logoColor=7F52FF" alt="Kotlin" />
  <img src="https://img.shields.io/badge/Min_SDK-API_26-0D1117?style=flat-square&logo=android&logoColor=3DDC84" alt="Android API 26+" />
</p>

</div>

---

### 🌐 Overview

**Day-1 Radar** is a zero-infrastructure monitoring pipeline engineered to detect newly released Android games and applications on the Google Play Store (Indonesia region). It combines a scheduled cloud scraper, structured Discord notifications, and a lightweight native Android client powered directly by static JSON telemetry.

---

### ⚡ Core Architecture

```text
  [ Google Play Store (ID) ]
              │
              ▼
  [ GitHub Actions · Cron: 30m ]
      ├── scraper.py
      ├── Tiered Filter (7d → 30d → 90d)
      └── Deduplication Registry (seen_items.json)
              │
      ┌───────┴───────┐
      ▼               ▼
  [ Discord ]    [ latest_items.json ]
  4-Image Grid        │
  + Video Link        ▼
                 [ Day-1 Radar Android App ]
                 Jetpack Compose · Retrofit · Coil
                 Background Sync (WorkManager · 30m)
```

---

### 🎯 Key Capabilities

| Module | Specification |
| :--- | :--- |
| **🔍 Discovery Engine** | Monitors 6 distinct feeds across **Games** and **Applications** (*New Releases*, *Pre-Registration*, and *Early Access*) in the `id` locale. |
| **⏱️ Tiered Windowing** | Applies a progressive release-age fallback (**7 → 30 → 90 days**) for *New Releases* to ensure relevant results without diluting recency. |
| **🧩 Metadata Extraction** | Parses Play Store descriptions for **Open Beta / Closed Beta** notes alongside official **Discord**, **Facebook**, and **Website** links. |
| **🛡️ Rate-Limit Resilience** | Enforces randomized request jitter (2.5–5.0s) and persistent ID tracking via `data/seen_items.json` to prevent duplicate dispatches. |
| **💬 Rich Dispatch** | Sends structured **Discord Webhook** embeds with a 4-image screenshot grid, color-coded category headers, and direct video trailer links. |
| **📱 Native Client** | Dark-mode **Jetpack Compose** interface featuring a navigation drawer, categorized tabs, expandable media cards, and battery-aware background notifications. |

---

### 📂 Repository Structure

```text
RadarApk/
├── .github/workflows/
│   └── radar.yml                      # Scheduled cloud execution (every 30 min)
├── android-app/
│   └── app/src/main/
│       ├── AndroidManifest.xml        # Network & notification permissions
│       └── java/id/fibonacci/day1radar/
│           ├── MainActivity.kt        # Compose UI, drawer, tabs, expandable cards
│           ├── RadarModels.kt         # Gson data contracts
│           ├── GitHubRadarService.kt  # Retrofit client for raw GitHub JSON
│           └── RadarNotificationWorker.kt # Periodic WorkManager background task
├── data/
│   ├── latest_items.json              # Active catalog consumed by the Android app
│   └── seen_items.json                # Persistent deduplication state
├── .env                               # Local environment secrets (gitignored)
├── .gitignore
├── requirements.txt
├── scraper.py                         # Core scraping & webhook dispatch engine
└── README.md
```

---

### 🚀 Deployment Guide

#### 💻 1. Local Execution (Optional)
Install dependencies and configure a local `.env` file in the repository root:

```powershell
pip install -r requirements.txt
```

```env
DISCORD_WEBHOOK_URL=[https://discord.com/api/webhooks/YOUR_WEBHOOK_URL](https://discord.com/api/webhooks/YOUR_WEBHOOK_URL)
```

Run a manual scan:

```powershell
python scraper.py
```

#### ☁️ 2. Cloud Automation (GitHub Actions)
1. Navigate to **Settings → Secrets and variables → Actions** in this repository.
2. Add a new repository secret:
   - **Name:** `DISCORD_WEBHOOK_URL`
   - **Value:** Your target Discord Webhook URL.
3. Ensure repository visibility is set to **Public** so the Android client can fetch `data/latest_items.json` directly.
4. Trigger an initial run via **Actions → Day-1 Radar Auto Scan → Run workflow**.

#### 📲 3. Android Client Build
1. Open `android-app/` in **Android Studio** and complete **Gradle Sync**.
2. Build the installer via **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
3. Install the generated artifact from `android-app/app/build/outputs/apk/debug/app-debug.apk`.
4. Grant notification permissions on first launch and set **App Info → Battery → Unrestricted** for consistent 30-minute background polling.

---

### 🛠️ Technical Stack

| Layer | Technologies |
| :--- | :--- |
| **⚙️ Data Pipeline** | Python 3.11, `google-play-scraper`, `requests`, Regex |
| **☁️ Infrastructure** | GitHub Actions, GitHub Raw Storage |
| **🔔 Alerting** | Discord Webhook API (Multi-Image Embeds) |
| **📱 Mobile Client** | Kotlin, Jetpack Compose, Material 3 |
| **🔗 Networking & Media** | Retrofit 2, OkHttp, Gson, Coil Compose |
| **⏳ Scheduling** | Android WorkManager (`CoroutineWorker`) |

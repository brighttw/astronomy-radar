# Astronomy Radar（天文雷達）

一款專為夜間觀星與太空探索愛好者打造的 Android 儀表板應用程式（v2.3.0），採用 Jetpack Compose 與 Material 3 建構，整合即時觀星條件評估、太空天氣、火箭發射、每日一天文圖（APOD）、暗空點 PK 與 CameraX AR 即時尋星 HUD。

## 功能特色

- **今日儀表板**：以高密度 Bento Grid 呈現最迫近天文事件的 Hero 倒數卡、2 欄即時觀測指標（觀星指數、雲量、月相照明度、地磁 Kp 指數、ISS 過境）、行星可見度、每日一天文圖（APOD）、太空探索新聞與即將發射的火箭任務。
- **暗空雷達 PK**：內建台灣熱門觀星地點預設值，即時拉取並比較多個地點的雲量與觀測條件，協助挑選今晚最佳觀星點。
- **即時星空尋星與 CameraX AR HUD**：結合裝置方向感測器與 CameraX 相機預覽，提供實景 AR 星空導引、目標定位與雙重校準功能。
- **觀星護照**：透過 Room 在本機記錄觀測日誌、地點與觀測照片，建立個人觀星足跡。
- **桌面小工具（Jetpack Glance）**：
  - *天文雷達 · 今晚觀星*：在桌面快速查看即時觀星摘要與重要事件。
  - *每日一天文圖 (APOD)*：在桌面展示當日天文圖與圖說，並支援紅光夜視濾鏡與圖片快取。
- **智慧通知與行事曆整合**：以 WorkManager 驅動每日觀星簡報、地磁／天氣警報監控與事件提醒，支援重新開機自動排程及匯出至系統行事曆。
- **主題與設計系統**：支援 **Dark-First 深空觀測模式**（預設）、**高對比淺色模式**與**天文紅光夜視模式**，設計規範詳見 [`DESIGN.md`](DESIGN.md)。

## 技術架構

| 類別 | 技術 / 套件 |
| :--- | :--- |
| 語言與建置 | Kotlin `2.0.21`、AGP `8.7.3`、KSP `2.0.21-1.0.28`、JDK 17 |
| UI 與導覽 | Jetpack Compose（BOM `2024.10.01`）、Material 3、Navigation Compose `2.8.4` |
| 本地儲存 | Room `2.6.1`、DataStore Preferences `1.1.1` |
| 背景任務與小工具 | WorkManager `2.10.0`、Jetpack Glance `1.1.1` |
| 相機與 AR | CameraX `1.4.1`（core / camera2 / lifecycle / view） |
| 網路與解析 | OkHttp `4.12.0`、Kotlinx Serialization JSON `1.7.3`、Jsoup `1.18.1`、Coil `2.7.0` |
| 天文計算 | Commons SunCalc `3.11` |
| 測試 | JUnit `4.13.2`、Kotlinx Coroutines Test `1.9.0` |

## 公開資料來源

本專案所有外部 API 皆為公開服務，無需私有金鑰即可建置與執行：

| 資料項目 | 來源 |
| :--- | :--- |
| 雲量、濕度、能見度預報 | [Open-Meteo](https://open-meteo.com/) |
| 地磁風暴與 Kp 指數 | [NOAA Space Weather Prediction Center](https://www.swpc.noaa.gov/) |
| ISS 衛星軌道 TLE | [CelesTrak](https://celestrak.org/) |
| 即將發射之火箭任務 | [The Space Devs — Launch Library 2](https://thespacedevs.com/llapi) |
| 太空探索新聞 | [Spaceflight News API v4](https://spaceflightnewsapi.net/) |
| 重要天象資訊 | [臺北市立天文科學教育館](https://www.tam.gov.taipei/Content_List.aspx?n=33519E0ED58A6DD9) |
| 每日一天文圖（APOD） | 成功大學物理系 APOD 繁中鏡像（備援：[NASA APOD API](https://api.nasa.gov/planetary/apod) 使用公開 `DEMO_KEY`） |

## 建置與測試

### 環境需求

- Android Studio（支援 AGP `8.7.3`）
- JDK 17
- Android SDK `35`（`minSdk = 26`，`targetSdk = 35`）

### 指令

```bash
# 建置 Debug APK
./gradlew assembleDebug

# 執行單元測試
./gradlew testDebugUnitTest
```

## 專案結構

```text
app/src/main/java/com/astronomyradar/app/
├── data/
│   ├── local/          # Room 資料庫、DataStore 偏好設定、觀測照片儲存
│   ├── model/          # 資料模型定義
│   ├── remote/         # 外部 API 資料來源與天文／觀星指數計算
│   └── RadarSyncRepository.kt
├── notification/       # 通知渠道與提醒管理
├── ui/
│   ├── darksky/        # 暗空雷達 PK 頁面
│   ├── finder/         # 即時星空尋星與 CameraX AR HUD
│   ├── passport/       # 觀星護照與紀錄表單
│   ├── settings/       # 設定頁面
│   ├── theme/          # 色彩、字體、圓角與主題（對齊 DESIGN.md）
│   ├── today/          # 今日儀表板與詳情面板
│   └── update/         # App 內 OTA 更新對話框
├── update/             # OTA 清單解析、下載驗證、安裝器與 ViewModel
├── widget/             # Jetpack Glance 桌面小工具（今晚觀星 / APOD）
└── worker/             # WorkManager 背景排程、提醒與開機廣播接收器
```

## GitHub Actions 自動打包與 OTA 更新發佈

本專案透過 `.github/workflows/release.yml` 自動執行單元測試、簽署 Release APK、驗證簽章、計算 `SHA-256`，並發佈 `.apk`、`.sha256` 與 `version.json` 到 **GitHub Releases**。App 會直接讀取 `https://github.com/brighttw/astronomy-radar/releases/latest/download/version.json`（免 API Token、不受 API 速率限制）進行版本檢查與覆蓋升級。

### 一次性前置設定

1. **公開倉庫**：於 GitHub `Settings → General → Danger Zone → Change repository visibility` 將倉庫設為 **Public**。
2. **產生並妥善備份 Release Keystore**（於本機執行，**切勿提交至 Git**）：
   ```bash
   keytool -genkeypair -v \
     -keystore astronomy-radar-release.jks \
     -alias astronomy_radar \
     -keyalg RSA -keysize 2048 -validity 10000
   ```
3. **新增 4 個 GitHub Repository Secrets**（`Settings → Secrets and variables → Actions`）：
   - `KEYSTORE_BASE64`：`base64 -w 0 astronomy-radar-release.jks`（macOS：`base64 -i astronomy-radar-release.jks | tr -d '\n'`）
   - `KEYSTORE_PASSWORD`：Keystore 密碼
   - `KEY_ALIAS`：`astronomy_radar`
   - `KEY_PASSWORD`：Key 密碼

> 若手機原本安裝的是 Android Studio 編譯的 Debug 版，首次切換至 GitHub Actions 發佈的 Release 版時，需先移除舊的 Debug 版一次；之後只要持續使用同一把 Release Keystore，每次 OTA 皆可直接覆蓋升級並保留觀星護照與設定資料。

### 發佈新版本流程

1. 更新 `app/build.gradle.kts` 中的 `versionCode`（嚴格遞增）與 `versionName`（例如 `"2.3.1"`），並提交至 `main`。
2. 推送對應的 Git Tag（必須等於 `v${versionName}`）：
   ```bash
   git tag v2.3.1
   git push origin v2.3.1
   ```
   或者直接到 GitHub **Actions → Build and Release APK → Run workflow** 手動觸發（支援填寫更新說明與勾選 `prerelease`）。
3. Workflow 完成後，GitHub Releases 頁面會自動出現簽署 APK、`.sha256` 與 `version.json`。


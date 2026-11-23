# Astronomy Radar — 設計系統規範（DESIGN.md）

> **產品定位**：天文現象與太空探索新聞工具儀表板（Android / Jetpack Compose + Material 3）
> **設計原則**：Dark-First 深空觀測美學、高密度可掃描 Bento Grid、等寬數據精準排版（Tabular Numerals）
> **技術基準**：Jetpack Compose BOM `2024.10.01` · Material 3 · `com.astronomyradar.app.ui.theme`

---

## 1. 設計哲學與視覺方向

本應用程式服務於夜間觀星、即時天文事件追蹤（流星雨、日／月食、火箭發射、地磁風暴 Kp 指數）與太空探索快訊閱讀。介面以 **Dark-First（深空優先）** 為主體，兼顧**日間高對比淺色模式（High-Contrast Light Mode）**，並支援可選的**天文紅光夜視模式（Night Vision）**。

- **低眩光深空層次**：暗色模式以深藍黑 `#090D16` 為畫布底色，避免純白大面積發光造成暗適應疲勞；卡片透過 `#131B2E` 底色與 `1.dp` 低對比邊框區分層級，而非依賴厚重陰影。
- **訊號色語意分離**：主強調色 **星雲青（`#38BDF8`）** 專用於導覽焦點、互動操作與天文觀測主數據；**琥珀金（`#F59E0B`）** 專用於即時狀態（LIVE）、倒數迫近、地磁／天氣警報與高優先級提示。
- **數據優先排版**：所有倒數計時、星等、方位角、百分比與時間戳強制啟用 OpenType `tnum`（Tabular Figures），確保每秒跳動與雙欄數據對齊時零位移（Zero Layout Shift）。
- **無 Emoji 圖示原則**：嚴禁使用系統 Emoji（如 🚀、🌙、⚠️）作為 UI 圖示，一律使用 `Icons.Rounded.*` / `Icons.Outlined.*`（`material-icons-extended`）或自訂 `24.dp` Vector Drawable。

---

## 2. 色彩系統（Color System）

所有顏色必須透過 `MaterialTheme.colorScheme` 與自訂 `LocalRadarColors`（`CompositionLocal`）存取，**禁止在 Composable 內硬編碼 `Color(0xFF...)`**。

### 2.1 Dark-First 深空觀測模式（預設主題）

| 語意角色 | Token 名稱 | Hex | Material 3 對應 | 用途與對比度說明 |
| :--- | :--- | :--- | :--- | :--- |
| **畫布背景** | `DeepSpaceBg` | `#090D16` | `background` | 頁面最底層深藍黑背景 |
| **一級卡片** | `NebulaSurface` | `#131B2E` | `surface` / `surfaceContainer` | Bento 小卡、新聞卡片底色 |
| **二級強調面** | `NebulaSurfaceElevated` | `#1B2640` | `surfaceContainerHigh` | Hero 倒數卡、BottomSheet、選取狀態 |
| **卡片邊框** | `StarlightBorder` | `#24324D` | `outlineVariant` | `1.dp` 低對比結構邊框（約 12% 視覺權重） |
| **強調邊框** | `StarlightBorderStrong` | `#33476B` | `outline` | Focus / 選取態 / 分隔線強調 |
| **主強調色（星雲青）** | `NebulaCyan` | `#38BDF8` | `primary` | 主按鈕、Active Tab、關鍵天文數據、連結 |
| **主強調色文字** | `OnNebulaCyan` | `#041E2B` | `onPrimary` | 星雲青底上的文字（對比度 > 9:1） |
| **星雲青容器** | `NebulaCyanContainer` | `#0C2D42` | `primaryContainer` | 資訊型 Badge、選取中 Chip 底色 |
| **警報／即時色（琥珀金）** | `AmberAlert` | `#F59E0B` | `secondary` | LIVE 標籤、迫近倒數、Kp 地磁警報、注意等級 |
| **琥珀金文字** | `OnAmberAlert` | `#1F1300` | `onSecondary` | 琥珀金底上的文字（對比度 > 8.5:1） |
| **琥珀金容器** | `AmberAlertContainer` | `#332206` | `secondaryContainer` | 警報／LIVE Badge 底色 |
| **良好狀態** | `EmeraldOptimal` | `#34D399` | `tertiary` | 觀星條件極佳、晴空無雲、系統正常 |
| **危險／錯誤** | `AlertCoral` | `#F87171` | `error` | 嚴重地磁風暴、連線失敗、觀測受阻 |
| **主文字** | `TextPrimaryDark` | `#F1F5F9` | `onBackground` / `onSurface` | 標題、主要數值（對比 `#090D16` 為 16.4:1，WCAG AAA） |
| **次要文字** | `TextSecondaryDark` | `#94A3B8` | `onSurfaceVariant` | 副標、來源、單位、時間戳（對比 `#131B2E` 為 6.1:1，WCAG AA+） |
| **弱化文字** | `TextMutedDark` | `#64748B` | 自訂 `textMuted` | 僅限輔助標籤或停用態，不得用於長段落內文 |

### 2.2 高對比淺色模式（High-Contrast Light Mode）

針對日間戶外閱讀與強烈環境光設計，所有正文文字對比度皆 ≥ 7:1（WCAG AAA），強調色調整為深階色以確保白底對比度 ≥ 4.5:1（WCAG AA）。

| 語意角色 | Token 名稱 | Hex | Material 3 對應 | 用途與對比度說明 |
| :--- | :--- | :--- | :--- | :--- |
| **畫布背景** | `DaylightBg` | `#F1F5F9` | `background` | 柔和冷灰底色，與純白卡片形成清晰層次 |
| **一級卡片** | `DaylightSurface` | `#FFFFFF` | `surface` / `surfaceContainer` | Bento 小卡、新聞卡片純白底色 |
| **二級強調面** | `DaylightSurfaceElevated` | `#E2E8F0` | `surfaceContainerHigh` | Hero 卡片微強調底或內嵌指標區 |
| **卡片邊框** | `DaylightBorder` | `#CBD5E1` | `outlineVariant` | `1.dp` 清晰結構邊框（避免在白底隱形） |
| **強調邊框** | `DaylightBorderStrong` | `#94A3B8` | `outline` | Focus / 選取態外框 |
| **主強調色（深星雲青）** | `NebulaCyanLight` | `#0369A1` | `primary` | 白底對比度 6.0:1（WCAG AA+），互動按鈕與主指標 |
| **主強調色文字** | `OnNebulaCyanLight` | `#FFFFFF` | `onPrimary` | 深星雲青底上的文字 |
| **星雲青容器** | `NebulaCyanContainerLight` | `#E0F2FE` | `primaryContainer` | 資訊型 Badge 底色（搭配 `#075985` 文字） |
| **警報／即時色（深琥珀）** | `AmberAlertLight` | `#B45309` | `secondary` | 白底對比度 5.0:1（WCAG AA），LIVE／警報文字與圖示 |
| **琥珀金文字** | `OnAmberAlertLight` | `#FFFFFF` | `onSecondary` | 深琥珀底上的文字 |
| **琥珀金容器** | `AmberAlertContainerLight` | `#FEF3C7` | `secondaryContainer` | 警報／LIVE Badge 底色（搭配 `#92400E` 文字） |
| **良好狀態** | `EmeraldOptimalLight` | `#047857` | `tertiary` | 白底對比度 5.5:1，觀星極佳狀態 |
| **危險／錯誤** | `AlertCoralLight` | `#DC2626` | `error` | 白底對比度 4.8:1，錯誤與嚴重警報 |
| **主文字** | `TextPrimaryLight` | `#0F172A` | `onBackground` / `onSurface` | 標題與數值（對比 `#FFFFFF` 為 17.8:1，WCAG AAA） |
| **次要文字** | `TextSecondaryLight` | `#334155` | `onSurfaceVariant` | 副標與來源（對比 `#FFFFFF` 為 10.6:1，WCAG AAA） |
| **弱化文字** | `TextMutedLight` | `#475569` | 自訂 `textMuted` | 輔助標籤（對比 `#FFFFFF` 為 7.5:1，禁止使用淺灰 `#94A3B8` 當內文） |

> **擴充模式說明（紅光夜視模式 Night Vision）**：可沿用專案既有之 `NightVisionRadarPalette`（純黑 `#000000` 底搭配低亮度深紅 `#E5484D` / `#3D0A0A` 邊框與影像紅通道濾鏡），透過同一套 `LocalRadarColors` 切換，不影響元件層實作。

---

## 3. 間距、圓角與高程系統（Spacing, Shape & Elevation）

### 3.1 間距尺度（以 `16.dp` 為基準的 4dp 網格）

| Token | 數值 | 使用場景 |
| :--- | :--- | :--- |
| `SpaceXXS` | `4.dp` | Badge 內圖示與文字間距、數值與單位緊密間距 |
| `SpaceXS` | `8.dp` | 卡片內元素垂直間距、標籤列間距 |
| `SpaceSM` | `12.dp` | Bento Grid 雙欄水平／垂直間距、新聞卡片縮圖與文字間距 |
| `SpaceMD`（基準） | `16.dp` | 螢幕左右安全邊距、標準卡片內距（Padding）、區塊內主要間距 |
| `SpaceLG` | `20.dp` | Hero 倒數重點卡內距 |
| `SpaceXL` | `24.dp` | 儀表板各大區塊（Hero → Bento Grid → News Feed）垂直間隔 |

### 3.2 圓角規範（`MaterialTheme.shapes`）

| Token | 圓角值 | 對應元件 |
| :--- | :--- | :--- |
| `Shapes.extraSmall` | `6.dp` | 緊湊資料標籤、行內數值底框 |
| `Shapes.small` | `8.dp` | 狀態標籤（Status Badge / Pill，或搭配 `CircleShape` 用於 LIVE 膠囊） |
| `Shapes.medium` | `16.dp` | 2 欄 Bento 數據小卡、新聞資訊流卡片 |
| `Shapes.large` | `20.dp` | Hero 倒數重點卡、新聞內嵌大型縮圖容器 |
| `Shapes.extraLarge` | `28.dp` | ModalBottomSheet（如觀星詳情面板）頂部圓角 |

### 3.3 邊框與陰影／高程（Elevation & Shadow）

深空暗色介面不依賴大範圍投影來營造層次，而是透過「**明度階梯 + `1.dp` 邊框**」；淺色模式則搭配極輕微陰影與 `1.dp` 邊框。

| 層級 | 暗色模式（Dark-First） | 淺色模式（Light Mode） |
| :--- | :--- | :--- |
| **Level 0（畫布）** | `#090D16`，無邊框，`0.dp` 陰影 | `#F1F5F9`，無邊框，`0.dp` 陰影 |
| **Level 1（標準卡片）** | `#131B2E`，`1.dp` `#24324D` 邊框，`0.dp` 陰影 | `#FFFFFF`，`1.dp` `#CBD5E1` 邊框，`1.dp` 微陰影（`alpha = 0.06f`） |
| **Level 2（Hero 重點卡）** | `#1B2640`（可疊加頂部 8% 星雲青徑向微光），`1.dp` `#38BDF8`（30% 透明度）邊框，`2.dp` 陰影 | `#FFFFFF`，`1.dp` `#0369A1`（28% 透明度）邊框，`3.dp` 柔和陰影（`alpha = 0.08f`） |
| **Level 3（Sheet / 浮動列）** | `#1B2640`，頂部 `1.dp` `#33476B` 邊框，`6.dp` 陰影 | `#FFFFFF`，`1.dp` `#CBD5E1` 邊框，`6.dp` 陰影 |

---

## 4. 儀表板資訊層級與核心元件規範

儀表板採用單一 `LazyColumn` 垂直資訊流（禁止巢狀垂直捲動），資訊權重由上至下遞減：**Hero 倒數重點卡 → 2 欄 Bento 數據小卡 → 新聞資訊流卡片**。

### 4.1 Hero 倒數重點卡（Hero Countdown Card）
用於展示最迫近的天文事件（例：雙子座流星雨極大期、SpaceX 發射窗口、月全食食甚）。

- **版面結構**：全寬卡片（左右外距 `16.dp`），單一 `Column` 扁平佈局。
- **圓角**：`20.dp`（`RoundedCornerShape(20.dp)`）。
- **內距**：`20.dp`（以 `16.dp` 基準向上強化 1 階，突出主視覺呼吸感）。
- **邊框與陰影**：
  - 暗色：底色 `#1B2640`，`1.dp` 邊框 `NebulaCyan.copy(alpha = 0.30f)`（若倒數 < 1 小時或即時進行中，切換為 `AmberAlert.copy(alpha = 0.45f)`），陰影 `2.dp`。
  - 淺色：底色 `#FFFFFF`，`1.dp` 邊框 `NebulaCyanLight.copy(alpha = 0.28f)`，陰影 `3.dp`。
- **內部資訊層級**：
  1. 頂部列（`Row`, `Arrangement.SpaceBetween`）：左側為狀態 Badge（如 `LIVE` 或 `T-MINUS`），右側為事件時間（UTC／本地時間，`tnum`）。
  2. 事件標題：`titleLarge`（`20.sp` SemiBold），最多 2 行。
  3. 核心倒數區：`displayMedium`（`36.sp` Bold, `tnum`）顯示 `02:14:38` 或 `04D 12H 30M`，下方附 `labelSmall` 單位標示。
  4. 底部操作／補充資訊列：觀測方位／可見度摘要 + 單一主操作按鈕（高度 ≥ `48.dp` 觸控目標）。

### 4.2 2 欄數據小卡（2-Column Bento Grid）
用於展示即時觀測指標（觀星指數、雲量百分比、月相照明度、地磁 Kp 指數、ISS 過境時間）。

- **版面結構**：在 `LazyColumn` 內使用 `Row(horizontalArrangement = Arrangement.spacedBy(12.dp))` 搭配兩個 `Modifier.weight(1f)` 卡片（避免在 `LazyColumn` 中巢狀放入 `LazyVerticalGrid` 違反單一捲動容器原則）。
- **圓角**：`16.dp`（`RoundedCornerShape(16.dp)`）。
- **內距**：`16.dp`（基準內距）。
- **最小高度**：`116.dp`（維持雙欄對稱，避免使用昂貴的 `IntrinsicSize.Min`）。
- **邊框與陰影**：
  - 暗色：底色 `#131B2E`，`1.dp` `#24324D` 邊框，`0.dp` 陰影。
  - 淺色：底色 `#FFFFFF`，`1.dp` `#CBD5E1` 邊框，`1.dp` 陰影。
- **內部資訊層級**：
  1. 頂部列：小型 Vector Icon（`18.dp`，著色 `primary` 或狀態色）+ 指標名稱（`labelMedium`, `12.sp`, `onSurfaceVariant`）。
  2. 主數值：`headlineMedium`（`26.sp` Bold, `tnum`）+ 行內單位（`labelMedium`）。
  3. 底部狀態描述：單行趨勢或判讀標籤（如「視寧度佳」、「G2 地磁警戒」），不超過 1 行以免破壞對齊。

### 4.3 狀態標籤（Status Badge / Pill）
用於標記即時狀態、警報等級與新聞分類（不可只靠顏色傳達，必須搭配文字或圖示）。

- **圓角**：`CircleShape`（全圓膠囊，用於 `LIVE` / 狀態燈號）或 `8.dp`（`RoundedCornerShape(8.dp)`，用於新聞來源與分類標籤）。
- **內距**：水平 `10.dp`、垂直 `4.dp`（最小高度 `24.dp`）。
- **邊框**：`1.dp` 同色系半透明邊框（暗色 `alpha = 0.35f`；淺色 `alpha = 0.25f`），`0.dp` 陰影。
- **字體**：`labelSmall`（`11.sp` SemiBold，全大寫英文加上 `0.5.sp` 字距，若含數字必用 `tnum`）。
- **語意變體**：
  - **即時／警報（LIVE / ALERT）**：暗色底 `#332206` + 字 `#F59E0B`（可配 `6.dp` 圓點）；淺色底 `#FEF3C7` + 字 `#92400E`。
  - **天文資訊（INFO / EVENT）**：暗色底 `#0C2D42` + 字 `#38BDF8`；淺色底 `#E0F2FE` + 字 `#075985`。
  - **良好條件（OPTIMAL）**：暗色底 `#062E22` + 字 `#34D399`；淺色底 `#D1FAE5` + 字 `#065F46`。

### 4.4 新聞資訊流卡片（News Feed Card）
用於展示 NASA、ESA、Spaceflight Now、APOD 等太空探索新聞與觀測報告。

- **版面結構**：全寬水平卡片（左右外距 `16.dp`，卡片間距 `12.dp`），左側為資訊欄位（`weight(1f)`），右側為 `88.dp × 88.dp` 方形縮圖（圓角 `12.dp`，使用 `Coil` 非同步載入並附預設深空佔位圖）。
- **圓角**：`16.dp`（`RoundedCornerShape(16.dp)`）。
- **內距**：`16.dp`（基準內距）。
- **邊框與陰影**：
  - 暗色：底色 `#131B2E`，`1.dp` `#24324D` 邊框，`0.dp` 陰影。
  - 淺色：底色 `#FFFFFF`，`1.dp` `#CBD5E1` 邊框，`1.dp` 陰影。
- **內部資訊層級**：
  1. 頂部中繼列：來源 Badge（如 `NASA`、`JWST`）+ 相對時間戳（`14m ago` / `2026-11-23`，`labelSmall`, `tnum`）。
  2. 新聞標題：`titleMedium`（`16.sp` SemiBold，`lineHeight = 22.sp`），最多 2 行，超出以 `TextOverflow.Ellipsis` 截斷。
  3. 摘要（選填）：`bodySmall`（`13.sp` Regular，`onSurfaceVariant`），最多 2 行。
- **互動回饋**：整張卡片點擊面積 ≥ `48.dp`，使用 Material 3 預設 Ripple 並搭配 `Modifier.semantics` 合併語意，點擊透過 Chrome Custom Tabs 開啟原文。

---

## 5. 數據字體規範（Typography & Tabular Numerals）

### 5.1 字型搭配建議
依據 `ui-ux-pro-max` 科學儀表板字型規範，採用「**無襯線 UI 字體 + 等寬數據字體**」雙軌設計：
- **介面與中文內文（Sans）**：系統預設 `FontFamily.SansSerif`（Android 預設 Roboto + Noto Sans CJK TC，確保繁體中文零缺字與零載入延遲），或可選 `IBM Plex Sans` / `Fira Sans`。
- **天文數據與倒數（Mono / Tabular）**：推薦 `JetBrains Mono` 或 `Roboto Mono`（若不額外打包字體檔，則在 `FontFamily.SansSerif` / `FontFamily.Monospace` 上全面強制套用 **`fontFeatureSettings = "tnum"`**）。

### 5.2 字級對比與 `tnum` 規範表

禁止在 Composable 內硬編碼 `sp`，必須透過 `MaterialTheme.typography` 或 `RadarTypography` 取用：

| 層級角色 | Token 名稱 | 字體大小 / 行高 | 字重 | 字距 | `fontFeatureSettings` | 使用場景 |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **Hero 倒數數字** | `heroCountdown` (`displayMedium`) | `36.sp` / `42.sp` | `Bold (700)` | `-0.5.sp` | **`"tnum"`（強制）** | Hero 倒數計時器（`02:14:38`） |
| **Bento 核心指標** | `metricValue` (`headlineMedium`) | `26.sp` / `32.sp` | `Bold (700)` | `-0.25.sp` | **`"tnum"`（強制）** | 觀星指數 `88`、Kp `4.7`、雲量 `12%` |
| **區塊大標** | `sectionTitle` (`titleLarge`) | `20.sp` / `28.sp` | `SemiBold (600)` | `0.sp` | 預設 | Hero 事件名稱、頁面分區標題 |
| **新聞／卡片標題** | `cardTitle` (`titleMedium`) | `16.sp` / `22.sp` | `SemiBold (600)` | `0.sp` | 預設 | 新聞資訊流標題、彈窗標題 |
| **數據次要數值** | `metricSubValue` (`bodyMedium`) | `14.sp` / `20.sp` | `Medium (500)` | `0.sp` | **`"tnum"`（強制）** | 座標（RA/Dec）、仰角 `42.5°`、星等 `-2.4m` |
| **一般內文** | `bodyText` (`bodyMedium`) | `14.sp` / `21.sp` | `Normal (400)` | `0.15.sp` | 預設 | 新聞摘要、觀測建議說明 |
| **卡片欄位標籤** | `metricLabel` (`labelMedium`) | `12.sp` / `16.sp` | `Medium (500)` | `0.4.sp` | **`"tnum"`（含數字時）** | Bento 指標名稱、單位標記 |
| **狀態標籤／時間戳** | `badgeLabel` (`labelSmall`) | `11.sp` / `14.sp` | `SemiBold (600)` | `0.5.sp` | **`"tnum"`（強制）** | `LIVE`、`T-04H`、新聞發布時間、來源標籤 |

> **字級對比原則**：Hero 倒數（`36.sp`）與 Bento 指標（`26.sp`）相較於其標籤（`12.sp`）維持 **2.1× 至 3.0×** 的明確視覺倍率，讓使用者在 0.5 秒內完成關鍵數據掃描。

---

## 6. Jetpack Compose 實作規範與架構守則

依據 `ui-ux-pro-max` 的 `jetpack-compose` 堆疊規範，所有 UI 程式碼必須遵守以下準則：

### 6.1 主題與 Token 集中化（Theming）
- 所有色彩、字體、圓角與間距定義於 `com.astronomyradar.app.ui.theme`（`Color.kt`、`Type.kt`、`Shape.kt`、`Theme.kt`）。
- 範例 Token 定義：

```kotlin
@Immutable
data class RadarExtendedColors(
    val border: Color,
    val borderStrong: Color,
    val liveAccent: Color,
    val liveContainer: Color,
    val onLiveContainer: Color,
    val optimalStatus: Color,
    val textMuted: Color,
    val isDark: Boolean
)

val LocalRadarExtendedColors = staticCompositionLocalOf { DarkRadarExtendedColors }

val RadarTypography = Typography(
    displayMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        lineHeight = 42.sp,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.25).sp,
        fontFeatureSettings = "tnum"
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 28.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp,
        fontFeatureSettings = "tnum"
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp,
        fontFeatureSettings = "tnum"
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.5.sp,
        fontFeatureSettings = "tnum"
    )
)
```

### 6.2 狀態管理與單向資料流（State & UDF）
- **Stateless by default**：卡片元件（`HeroCountdownCard`、`BentoMetricCard`、`NewsFeedCard`、`StatusBadge`）一律無狀態，僅接收 `@Immutable` 狀態物件與 `onClick` Callback（State Hoisting）。
- **Single Source of Truth**：頁面狀態以 `sealed interface DashboardUiState`（`Loading` / `Success` / `Error`）透過 ViewModel 的 `StateFlow` 暴露，UI 層必須使用 **`collectAsStateWithLifecycle()`** 訂閱。
- **避免可變集合**：UI State 中的清單一律使用不可變集合（`List` 搭配 `@Immutable` wrapper 或 `ImmutableList`），防止多餘重組。
- **效能優化**：倒數計時顯示字串在 ViewModel 或最小範圍 Composable 內更新，避免整頁 `LazyColumn` 每秒重組；列表項目必須提供穩定 `key = { item.id }` 與 `contentType`。

### 6.3 佈局與效能（Layout & Performance）
- **扁平佈局**：避免 `Box -> Column -> Box -> Row` 深層巢狀；優先使用 `Modifier.padding()`、`Modifier.border()`、`Modifier.background()`。`Box` 僅用於元素重疊（如圖片覆蓋標籤）。
- **單一捲動容器**：整頁儀表板使用單一 `LazyColumn`，禁止在可捲動容器內再嵌套 `verticalScroll()` 或 `LazyVerticalGrid`。
- **宣告式間距**：使用 `Arrangement.spacedBy(12.dp)` 與 `Alignment`，避免散落大量無語意的 `Spacer`。
- **避免 `IntrinsicSize`**：雙欄 Bento 卡片以固定 `minHeight` 與明確字數行數限制對齊，避免 `IntrinsicSize.Min` 造成雙重測量開銷。

### 6.4 動畫與微互動（Animation）
- 動畫邏輯嚴禁寫入 ViewModel，一律在 UI 層使用 `animateColorAsState`、`animateDpAsState`、`AnimatedVisibility`（轉場時長 `150ms–300ms`）。
- **載入狀態**：資料抓取中提供骨架屏（Shimmer / Skeleton Placeholder），不得顯示空白畫面。
- **節制無限動畫**：禁止對裝飾性圖示使用彈跳或旋轉動畫；僅允許載入指示器與 `LIVE` 狀態微弱呼吸燈（且需尊重系統動畫縮放設定）。

### 6.5 無障礙與測試預覽（Accessibility, Testing & Previews）
- **無障礙語意**：所有圖示必須填寫 `contentDescription`（純裝飾性圖示顯式傳 `null`）；卡片使用 `Modifier.semantics(mergeDescendants = true)` 合併朗讀順序，讓 TalkBack 一次完整唸出「指標名稱 + 數值 + 狀態」。
- **觸控目標**：所有可點擊元素（按鈕、卡片、篩選標籤）最小觸控區域為 `48.dp × 48.dp`。
- **測試選擇器**：關鍵互動元件加上 `Modifier.testTag("hero_countdown_card")` 等穩定識別碼，避免 UI 測試依賴多語系文字。
- **多狀態 `@Preview`**：每個核心元件至少提供三組預覽：
  1. `Dark`（預設深空觀測主題）
  2. `Light`（高對比淺色主題）
  3. `FontScale = 1.3f`（驗證大字體下 `tnum` 數據與雙欄 Bento 不破版）

---

## 7. 交付前設計檢核表（Pre-Delivery Checklist）

- [ ] **色彩與對比**：暗色底為 `#090D16`、卡片 `#131B2E` 配 `1.dp` 邊框、主色 `#38BDF8`、警報色 `#F59E0B`；淺色模式所有內文對比度 ≥ 4.5:1 且邊框清晰可見。
- [ ] **無硬編碼**：Composable 中無硬編碼 `Color(...)`、`sp` 或未定義的魔術間距，全部引用 `MaterialTheme` 與設計 Token。
- [ ] **等寬數字**：倒數計時、Kp 值、雲量、星等、時間戳皆已套用 `fontFeatureSettings = "tnum"`，數值變動時無水平抖動。
- [ ] **圖示規範**：零 Emoji 圖示，全部採用 Vector Drawable 或 Material Icons。
- [ ] **Compose 效能**：`LazyColumn` 具備穩定 `key`，UI 狀態使用 `collectAsStateWithLifecycle()` 且無巢狀捲動。
- [ ] **無障礙與預覽**：已驗證 Dark / Light / 大字體（`1.3f`）預覽，並具備完整 `contentDescription` 與 `48.dp` 觸控目標。

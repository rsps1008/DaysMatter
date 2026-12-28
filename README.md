# DaysMatter（倒數日）

DaysMatter 是一款 Android 倒數日事件管理 App，可記錄生日、紀念日、工作與生活事件，查看距離事件的天數，設定提醒，並將重要事件放到桌面小工具。

App 介面目前支援**繁體中文**與**英文**，會依照 Android 系統語言切換。

## 功能

### 事件管理

- 新增、編輯及刪除倒數日事件。
- 事件分類：生日、紀念日、工作、生活、其他。
- 支援不循環、每年、每月、每週及每隔指定天數循環。
- 可設定事件提醒與提醒時間。
- 可搜尋事件、依分類篩選，並管理已過期事件。
- 首頁分類頁面支援水平滑動切換，事件清單可垂直捲動。
- 顯示生日週歲及紀念日週年資訊。
- 刪除事件後可使用復原操作。

### 桌面小工具

- 顯示倒數事件、日期、分類及剩餘天數。
- 可將事件固定在小工具，或循環切換事件；過期事件不會列入小工具候選項目。
- 日曆區可開啟 App，中間區域可切換事件，倒數區可回到最近事件。
- 支援調整大小，並於跨日或事件資料變更後更新。
- 可調整背景色、透明度、文字大小與顯示事件。
- 可選取單張照片作為背景，調整照片位置、縮放及亮度。
- 可在照片上加入倒數標籤相框，調整標籤寬高、底色、不透明度與文字大小。
- 設定畫面提供小工具外觀預覽。

### 匯入、匯出與備份

- 可匯出事件為 CSV，並匯入 CSV。
- 匯入時可選擇保留現有資料或清空後匯入；若覆蓋匯入遇到不合法資料，會保留原有事件。
- CSV 使用 UTF-8 BOM，匯入可處理 BOM，日期支援 `yyyy-MM-dd` 與 `yyyy/M/d`。
- 可刪除全部本機事件資料。
- 支援 Google Drive 手動備份、還原及每日自動備份。
- Google Drive 備份檔存放在應用程式專用的 `appDataFolder`，不會顯示在一般雲端硬碟檔案清單。

### 提醒與語言

- 透過 Android 通知提醒事件；提醒排程會在裝置重新啟動或時間與時區變更後重新整理。
- Android 13 以上需授予通知權限，才能接收提醒通知。
- 支援繁體中文與英文，使用系統語言資源切換介面及通知文字。

## 系統需求

- Android 9（API 28）或更新版本。
- 開發建置使用 Android Gradle Plugin 與 Kotlin Compose 插件，Java 編譯目標為 Java 17。
- 建議使用 Android Studio 內建的相容 JDK。此工作環境以 Java 21 執行 Gradle 建置。
- Google Drive 備份需登入 Google 帳號並授權 App 存取應用程式專用資料。

## 取得專案

```powershell
git clone https://github.com/rsps1008/DaysMatter.git
cd DaysMatter
```

以 Android Studio 開啟專案根目錄，等待 Gradle Sync 完成後即可建置或執行。也可以在 Windows PowerShell 使用 Gradle Wrapper：

```powershell
.\gradlew.bat :app:assembleDebug
```

Debug APK 輸出位置：

```text
app/build/outputs/apk/debug/app-debug.apk
```

執行單元測試：

```powershell
.\gradlew.bat :app:testDebugUnitTest
```

執行 Debug lint：

```powershell
.\gradlew.bat :app:lintDebug
```

Release 建置會啟用 R8 程式碼縮減與資源壓縮，並需要有效的簽章設定。請在本機或 CI 安全管理簽章檔與憑證，不要將簽章密碼或私密金鑰提交到版本庫。

## 專案結構

```text
app/src/main/java/com/rsps1008/daymatter/
├── alarm/       提醒通知、排程與裝置事件接收器
├── data/        事件模型、倒數邏輯、資料儲存與 CSV 編解碼
├── drive/       Google Drive 備份、還原與自動備份
├── ui/          Jetpack Compose 畫面、設定與照片編輯
└── widget/      桌面小工具、外觀設定、照片與共用繪圖

app/src/main/res/values/       繁體中文預設字串與 Android 資源
app/src/main/res/values-en/    英文介面字串
app/src/test/                  JVM 單元測試
app/src/androidTest/           Android 儀器測試
docs/                          專案功能與驗收文件
```

## 資料與隱私

事件及小工具外觀設定儲存在 App 私有資料空間。CSV 匯入與匯出由使用者透過系統檔案選擇流程操作。Google Drive 功能只用於使用者選擇的 Google 帳號和 App 專用備份資料夾。移除 App 或清除 App 資料可能會刪除本機資料；重要事件請先匯出或備份。

若需了解對外提供的隱私政策，請參閱[隱私權政策](docs/privacy-policy/index.html)。

## 授權

本專案採用 MIT License。詳情請見 [MIT License](https://github.com/rsps1008/FxxkLocation#MIT-1-ov-file)。

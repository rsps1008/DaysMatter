# DaysMatter 單張照片與倒數標籤驗收

## 給 Luna 的任務

在 feature/widget-photo-frame 分支讀取 AGENTS.md 和本文件，保留本機未提交的修改。功能已實作，請直接建置、執行測試並修正實際發現的問題。先更新 AGENTS.md 進度，完成後記錄實測裝置、測試結果與尚未驗證的項目。不要修改簽章、版本、備份格式或加入輪播。

在專案根目錄使用 Android Studio 內建 JDK 與專案指定的 SDK，Windows PowerShell 執行以下單一指令。

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --stacktrace
```

若建置失敗，定位第一個編譯或測試錯誤，修正後重跑。請分開報告既有 lint 警告與本次新增問題。使用測試裝置或模擬器，保留既有資料。不要解除安裝使用者的正式版。

## 程式位置與資料相容性

主程式目錄為 app/src/main/java/com/rsps1008/daymatter，Kotlin 和 Java 套件名均為 com.rsps1008.daysmatter。參考 Taiwan-Floating-Carrier 的 WidgetPhotoPreview 與 WidgetPhotoLayout。倒數日保留 RemoteViews 原本的事件、日曆與點擊區。

- ui/SettingsScreen.kt 沿用系統選圖，選取成功立即替換私有 PNG。更換時重設構圖與亮度，保留標籤設定。移除照片回到原有純色模式。
- ui/PhotoEditor.kt 管理編輯草稿。取消只放棄本次編輯，不撤銷先前已完成的選圖。ui/WidgetAppearancePreview.kt 取第一個小工具尺寸，沒有時以 320 × 56 dp 預覽。手勢區使用實際顯示像素。
- widget/PhotoCrop.java 與 PhotoStyle.kt 使用填滿縮放、超出範圍的相對位移和雙指中心點，原圖不重複裁切。WidgetAppearanceStore.kt 沿用原有偏好設定，舊資料預設置中、倍率 1、亮度 0、相框關閉。
- widget/WidgetRendering.kt 讓預覽與桌面共用繪圖。標籤寬高受可讀性下限限制，亮度只套用於照片。DayMatterWidgetProvider.kt 按小工具 ID 讀取尺寸，接到大小變更時重新排版。res/layout/widget_daymatter.xml 的 widgetContent 負責內容內距。
- app/src/test/java/com/rsps1008/daymatter/widget/PhotoCropTest.java 含四個 JUnit 測試。開發環境已以 Java 21 獨立執行相同測試方法，仍須跑完整 Gradle 測試。

## 桌面驗收清單

1. 從舊版純色和舊版已選照片兩種狀態升級。確認舊照片置中、分類和固定事件不變。沒有照片時仍能調透明度、色輪和字級。
2. 設定 → 桌面小工具 → 照片背景，選直式、橫式及含 EXIF 旋轉的照片。進入「編輯照片與倒數標籤」，拖到四邊，雙指縮放至 3 倍再縮回 1 倍，確認沒有空白邊或變形。測試亮度正負端點與重設。
3. 儲存構圖後重新進入，變更再取消，確認桌面和設定保持上次儲存值。旋轉手機、重啟 App，確認保存和取消行為。檢查英文介面與小螢幕可捲動性。
4. 開相框，分別調整寬、高、不透明度。儲存後調整標籤色與文字大小。測試深淺色、長標題、今天、無事件。關相框須保留照片構圖。移除照片須回到純色。
5. 同時放置 3×1、4×1 與 4×3，拉伸並比較預覽與實際桌面。檢查日曆開啟 App、中間切換事件、右側回到最近事件，並驗證跨日更新。若 Launcher 回報尺寸失準，先記錄 options 與實際像素差異。
6. 未取得模擬器或實機時明列未驗證項目。完成後回報修正檔案、建置結果與剩餘風險。

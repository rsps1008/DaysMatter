package com.rsps1008.daysmatter.ui

import java.util.Locale
import kotlin.math.abs
import com.rsps1008.daysmatter.data.EventCategory

object UiText {
    private fun isEnglish(): Boolean {
        return Locale.getDefault().language.startsWith("en")
    }

    private fun text(zh: String, en: String): String {
        return if (isEnglish()) en else zh
    }

    fun searchEvents(): String = text("搜尋事件", "Search events")
    fun noMatchingEvents(): String = text("找不到符合條件的事件", "No matching events")
    fun deleteExpired(): String = text("刪除所有過期事件", "Delete all past events")
    fun undo(): String = text("復原", "Undo")
    fun allCategories(): String = text("所有分類", "All categories")
    fun widgetCategoryFilter(): String = text("顯示分類", "Event category")
    fun widgetFixed(): String = text("固定事件（優先顯示）", "Pinned event (shown first)")
    fun widgetNoFixed(): String = text("自動切換", "Rotate events")
    fun autoBackup(): String = text("每日自動備份", "Daily automatic backup")
    fun autoBackupHint(): String = text("開啟後會在有網路時更新同一份 Drive 備份。首次請先手動備份完成授權。", "Updates the same Drive backup when online. Back up manually first to grant access.")
    fun noBackupYet(): String = text("尚未備份", "No backup yet")
    fun autoBackupRetry(): String = text("自動備份未完成，請嘗試手動備份。", "Automatic backup did not complete. Try a manual backup.")
    fun autoBackupScheduleFailed(): String = text("無法啟用自動備份", "Could not schedule automatic backup")
    fun storageError(): String = text("無法讀取或儲存事件資料", "Could not read or save event data")
    fun loadingEvents(): String = text("正在載入事件…", "Loading events…")
    fun pastEvents(count: Int): String = text("過期事件（$count）", "Past events ($count)")
    fun deleteExpiredBody(count: Int): String = text("要刪除全部 $count 筆過期事件嗎？", "Delete all $count past events?")
    fun eventDeleted(title: String): String = text("已刪除 $title", "Deleted $title")
    fun widgetTextSize(percent: Int): String = text("文字大小 $percent%", "Text size $percent%")
    fun age(years: Int): String = text("滿 $years 歲", "Turns $years")
    fun anniversary(years: Int): String = text("第 $years 週年", "Anniversary $years")
    fun lastBackup(date: String): String = text("上次備份 $date", "Last backup $date")
    fun restoreResult(count: Int, skipped: Int, replace: Boolean, fromDrive: Boolean): String {
        if (count == 0 || (replace && skipped > 0)) {
            return text(
                "未匯入資料（有效 $count 筆，略過 $skipped 筆），現有資料已保留",
                "No events imported ($count valid, $skipped skipped). Existing events were kept.",
            )
        }
        return if (fromDrive) text(
            "已從 Google Drive 還原 $count 筆，略過 $skipped 筆",
            "Restored $count from Google Drive, skipped $skipped",
        ) else importResult(count, skipped, replace)
    }

    fun appTitle(): String = text("倒數日", "Days Matter")
    fun eventsCount(count: Int): String = text("$count 個事件", "$count events")
    fun settings(): String = text("設定", "Settings")
    fun back(): String = text("返回", "Back")
    fun addEvent(): String = text("新增事件", "Add event")
    fun notificationPermission(): String = text("通知權限", "Notification permission")
    fun notificationPermissionLine1(): String = text("通知權限已關閉，系統可能不再跳出授權視窗。", "Notifications are off, so the system may not show the permission prompt again.")
    fun notificationPermissionLine2(): String = text("請到通知設定頁手動開啟，才能收到提醒。", "Please open notification settings manually to receive reminders.")
    fun openSettings(): String = text("開啟設定", "Open settings")
    fun cancel(): String = text("取消", "Cancel")

    fun exportDone(): String = text("已完成匯出", "Export completed")
    fun googleDriveCancelled(): String = text("Google Drive 已取消", "Google Drive cancelled")
    fun googleDriveAuthFailed(): String = text("Google Drive 授權失敗", "Google Drive authorization failed")
    fun googleDriveBackupDone(): String = text("已備份到 Google Drive", "Backed up to Google Drive")
    fun googleDriveRestoreDone(): String = text("已從 Google Drive 還原", "Restored from Google Drive")
    fun googleDriveOperationFailed(message: String): String = text("Google Drive 操作失敗：$message", "Google Drive operation failed: $message")
    fun googleDriveBackupFailed(message: String): String = text("Google Drive 備份失敗：$message", "Google Drive backup failed: $message")
    fun googleDriveRestoreFailed(message: String): String = text("Google Drive 還原失敗：$message", "Google Drive restore failed: $message")
    fun googleDriveUnavailable(): String = text("目前無法使用 Google Drive", "Google Drive is currently unavailable")

    fun importCsvTitle(): String = text("匯入 CSV", "Import CSV")
    fun importCsvQuestion(): String = text("要怎麼處理目前已有的資料？", "How should we handle the existing data?")
    fun importKeepExisting(): String = text("保留現有資料匯入", "Import and keep existing data")
    fun importReplaceExisting(): String = text("先刪除現有資料再匯入", "Delete existing data first")
    fun importResult(imported: Int, skipped: Int, replacedExisting: Boolean): String {
        return if (replacedExisting) {
            text("已清空現有資料後匯入 $imported 筆，略過 $skipped 筆", "Imported $imported items after clearing existing data, skipped $skipped")
        } else {
            text("匯入 $imported 筆，略過 $skipped 筆", "Imported $imported items, skipped $skipped")
        }
    }

    fun deleteAllTitle(): String = text("刪除全部資料", "Delete all data")
    fun deleteAllBody(): String = text("這會刪除目前所有事件，無法復原。要繼續嗎？", "This will delete all current events and cannot be undone. Continue?")
    fun deleteAllDone(): String = text("已刪除全部資料", "All data deleted")
    fun delete(): String = text("刪除", "Delete")
    fun restoreTitle(): String = text("Google Drive 還原", "Google Drive restore")
    fun restoreBody(): String = text("你可以選擇保留現有資料直接合併，或先清空目前資料再還原 Google Drive 私有備份。", "You can keep existing data and merge, or clear current data first and restore the private Google Drive backup.")
    fun restoreKeepExisting(): String = text("保留現有資料還原", "Restore and keep existing data")
    fun restoreReplaceExisting(): String = text("先清空再還原", "Clear then restore")

    fun noEventsTitle(): String = text("還沒有事件", "No events yet")
    fun noEventsBody(): String = text("按右下角新增第一筆倒數日。", "Tap the bottom-right button to add your first countdown.")

    fun save(): String = text("儲存", "Save")
    fun editEventTitle(isNew: Boolean): String = if (isNew) text("新增事件", "Add event") else text("編輯事件", "Edit event")
    fun eventName(): String = text("事件名稱", "Event name")
    fun category(): String = text("分類", "Category")
    fun date(): String = text("日期", "Date")
    fun repeatRule(): String = text("循環規則", "Repeat rule")
    fun repeatEveryXDays(): String = text("每幾天循環", "Repeat every X days")
    fun enableReminder(): String = text("啟用提醒", "Enable reminder")
    fun showInWidget(): String = text("顯示於桌面 Widget", "Show on home screen widget")
    fun csvSettings(): String = text("CSV 匯入與匯出", "CSV import and export")
    fun csvSettingsSummary(): String = text("從檔案匯入事件，或將事件匯出到檔案", "Import events from a file or export them to a file")
    fun driveSettingsSummary(): String = text("雲端備份、還原與每日自動備份", "Cloud backup, restore, and daily automatic backup")
    fun widgetSettingsSummary(): String = text("選擇顯示的事件，調整文字與背景", "Choose events and adjust text and background")
    fun manageData(): String = text("資料管理", "Manage data")
    fun manageDataSummary(): String = text("刪除過期事件或清除全部事件", "Delete past events or clear all events")
    fun importCsv(): String = text("匯入 CSV", "Import CSV")
    fun exportCsv(): String = text("匯出 CSV", "Export CSV")
    fun googleDrive(): String = "Google Drive"
    fun googleDriveDescription(): String = text("備份儲存在 Google Drive 的私有應用程式空間。", "Backups are stored in this app’s private Google Drive space.")
    fun googleDriveBackup(): String = text("Google Drive 備份", "Google Drive backup")
    fun googleDriveRestore(): String = text("Google Drive 還原", "Google Drive restore")
    fun widgetSettings(): String = text("桌面小工具設定", "Widget settings")
    fun widgetTransparency(): String = text("透明度", "Transparency")
    fun widgetColor(): String = text("背景顏色", "Background color")
    fun widgetColorRed(): String = text("紅", "Red")
    fun widgetColorDefault(): String = text("原色", "Default")
    fun widgetColorBlue(): String = text("藍", "Blue")
    fun widgetColorGreen(): String = text("綠", "Green")
    fun widgetColorOrange(): String = text("橘", "Orange")
    fun widgetColorPurple(): String = text("紫", "Purple")
    fun widgetCustomColor(): String = text("自選", "Custom")
    fun widgetCustomColorTitle(): String = text("自選背景顏色", "Custom background color")
    fun widgetColorWheel(): String = text("色輪", "Color wheel")
    fun widgetColorBrightness(percent: Int): String = text("亮度 $percent%", "Brightness $percent%")
    fun widgetHexColor(): String = text("色碼（#RRGGBB）", "Hex color (#RRGGBB)")
    fun widgetPreview(): String = text("預覽", "Preview")
    fun editPhoto() = text("編輯照片與倒數標籤", "Edit photo and countdown")
    fun photoHint() = text("拖曳照片調整構圖，雙指縮放。", "Drag to crop or pinch to zoom.")
    fun photoZoom() = text("縮放", "Zoom")
    fun photoLight() = text("照片亮度", "Photo brightness")
    fun photoFrame() = text("照片相框與置中倒數標籤", "Photo frame with centered countdown")
    fun cardWidth() = text("標籤寬度", "Label width")
    fun cardHeight() = text("標籤高度", "Label height")
    fun cardOpacity() = text("標籤不透明度", "Label opacity")
    fun cardColor() = text("倒數標籤底色", "Countdown label color")
    fun cardHint() = text("標籤會保留文字所需空間。儲存後可在小工具設定調整底色與字級。", "The label reserves room for text. Adjust color and text size in widget settings after saving.")
    fun resetPhoto() = text("重設構圖與亮度", "Reset crop and brightness")
    fun widgetPhoto(): String = text("照片背景", "Photo background")
    fun widgetChoosePhoto(): String = text("選擇照片", "Choose photo")
    fun widgetRemovePhoto(): String = text("移除照片", "Remove photo")
    fun widgetPhotoError(): String = text("無法讀取照片，請重新選擇", "Could not load photo. Please try again.")
    fun close(): String = text("關閉", "Close")

    fun reminderChannelName(): String = text("倒數日提醒", "DayMatter reminders")
    fun reminderChannelDescription(): String = text("事件提醒通知", "Event reminder notifications")
    fun reminderToday(): String = text("今天到了", "Today is here")
    fun reminderInDays(days: Long): String = text("還有 $days 天", "In $days days")
    fun reminderToday(eventTitle: String, category: EventCategory): String {
        return when (category) {
            EventCategory.BIRTHDAY -> text("今天是 $eventTitle - 生日", "Today is $eventTitle - Birthday")
            EventCategory.ANNIVERSARY -> text("今天是 $eventTitle - 紀念日", "Today is $eventTitle - Anniversary")
            else -> text("今天是 $eventTitle", "Today is $eventTitle")
        }
    }

    fun widgetEmptyTitle(): String = text("尚未設定 Widget 事件", "No widget event set")
    fun widgetEmptyCategory(): String = text("請設定", "Set up")
    fun widgetEmptySubtitle(): String = text("請在事件中勾選「顯示於桌面」", "Enable \"Show on home screen\" for an event")
    fun widgetUnit(count: Long): String = if (isEnglish()) if (count == 1L) "day" else "days" else "天"

    fun countdownToday(): String = text("今天", "Today")
    fun countdownDays(days: Long): String = text("${abs(days)} 天", "${abs(days)} days")
    fun countdownPast(days: Long): String = text("已過 ${abs(days)} 天", "${abs(days)} days ago")
    fun countdownEveryYear(date: String): String = text("每年 $date", "Every year $date")
    fun countdownEveryMonth(date: String): String = text("每月 $date", "Every month $date")
    fun countdownEveryWeek(day: String): String = text("每週 $day", "Every week $day")
    fun countdownEveryXDays(interval: Int): String = text("每 $interval 天", "Every $interval days")
    fun countdownNotification(days: Long): String = if (days <= 0) reminderToday() else reminderInDays(days)
}

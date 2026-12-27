package com.rsps1008.daysmatter.data

import android.content.Context
import android.util.AtomicFile
import com.rsps1008.daysmatter.alarm.NotificationScheduler
import com.rsps1008.daysmatter.widget.DayMatterWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.LocalTime

object DayMatterRepository {
    private const val STORAGE_FILE = "daymatter_events.json"

    private lateinit var appContext: Context
    private val _events = MutableStateFlow<List<EventItem>>(emptyList())

    val events: StateFlow<List<EventItem>> = _events.asStateFlow()

    private lateinit var load: Deferred<Unit>
    private val writes = Mutex()

    fun initialize(context: Context) {
        appContext = context.applicationContext
        load = CoroutineScope(Dispatchers.IO).async { _events.value = readEvents() }
    }

    suspend fun awaitLoaded() = load.await()

    suspend fun refreshReminders() = withContext(Dispatchers.IO) {
        awaitLoaded()
        writes.withLock {
            _events.value.forEach { NotificationScheduler.schedule(appContext, it) }
        }
    }

    suspend fun handleReminder(id: Long, occurrenceDay: Long?) = withContext(Dispatchers.IO) {
        awaitLoaded()
        writes.withLock {
            val event = _events.value.firstOrNull { it.id == id } ?: return@withLock
            if (!event.enableReminder || event.reminderTime == null) return@withLock
            val occurrence = occurrenceDay?.let(LocalDate::ofEpochDay) ?: CountdownLogic.resolveTargetDate(event)
            if (event.repeatType != RepeatType.NONE) {
                NotificationScheduler.schedule(appContext, event, occurrence.plusDays(1))
            }
            NotificationScheduler.postReminder(appContext, event, occurrence)
        }
    }

    fun currentEvents(): List<EventItem> = _events.value

    private suspend fun <T> update(block: () -> T): T = withContext(Dispatchers.IO) {
        awaitLoaded()
        writes.withLock { block() }
    }

    suspend fun upsert(event: EventItem) = update {
        val before = _events.value
        val saved = if (event.id != 0L) event else event.copy(
            id = nextId(before),
            createTime = event.createTime.takeIf { it != 0L } ?: System.currentTimeMillis(),
        )
        commit(before.filterNot { it.id == saved.id } + saved)
        if (saved.showInWidget && DayMatterWidgetProvider.isNearestWidgetEvent(appContext, saved.id)) {
            DayMatterWidgetProvider.pinEventToWidget(appContext, saved.id)
        } else {
            DayMatterWidgetProvider.requestUpdate(appContext)
        }
    }

    suspend fun delete(id: Long): EventItem? = update {
        val before = _events.value
        val removed = before.firstOrNull { it.id == id }
        if (removed != null) {
            commit(before.filterNot { it.id == id })
            DayMatterWidgetProvider.requestUpdate(appContext)
        }
        removed
    }

    suspend fun deleteExpired(today: LocalDate) = update {
        commit(_events.value.filterNot { CountdownLogic.resolveTargetDate(it, today).isBefore(today) })
        DayMatterWidgetProvider.requestUpdate(appContext)
    }

    suspend fun clearAll() = update {
        commit(emptyList())
        DayMatterWidgetProvider.requestUpdate(appContext)
    }

    suspend fun importCsv(csv: String, replaceExisting: Boolean = false): CsvImportResult = update {
        val result = CsvCodec.decode(csv)
        if (result.imported.isNotEmpty() && (!replaceExisting || result.skippedLines.isEmpty())) {
            val before = _events.value
            var id = nextId(before)
            val imported = result.imported.map { it.copy(id = id++) }
            commit(if (replaceExisting) imported else before + imported)
            DayMatterWidgetProvider.requestUpdate(appContext)
        }
        result
    }

    suspend fun exportCsv(): String = update {
        CsvCodec.encode(CountdownLogic.sortedTargets(_events.value, LocalDate.now()).map { it.first })
    }

    private fun commit(events: List<EventItem>) {
        val before = _events.value
        if (before == events) return
        persist(events)
        _events.value = events
        val previous = before.associateBy { it.id }
        val next = events.associateBy { it.id }
        (previous.keys - next.keys).forEach { NotificationScheduler.cancel(appContext, it) }
        events.filter { event ->
            val old = previous[event.id]
            if (old == null) event.enableReminder else
                old.enableReminder != event.enableReminder || old.date != event.date ||
                    old.reminderTime != event.reminderTime || old.repeatType != event.repeatType ||
                    old.repeatInterval != event.repeatInterval
        }.forEach { NotificationScheduler.schedule(appContext, it) }
    }

    private fun readEvents(): List<EventItem> {
        val file = storageFile()
        val text = try {
            file.readFully().toString(Charsets.UTF_8)
        } catch (error: java.io.FileNotFoundException) {
            if (file.baseFile.exists()) throw error
            return emptyList()
        }
        val array = JSONArray(text)
        return List(array.length()) { array.getJSONObject(it).toEventItem() }
    }

    private fun persist(events: List<EventItem>) {
        val bytes = eventsToJson(events).toString().toByteArray(Charsets.UTF_8)
        val file = storageFile()
        val output = file.startWrite()
        try {
            output.write(bytes)
            file.finishWrite(output)
        } catch (error: Exception) {
            file.failWrite(output)
            throw error
        }
        // AtomicFile logs some commit failures internally, so verify the committed snapshot.
        check(file.readFully().contentEquals(bytes)) { "Could not save events" }
    }

    private fun storageFile() = AtomicFile(File(appContext.filesDir, STORAGE_FILE))

    private fun eventsToJson(events: List<EventItem>): JSONArray {
        return JSONArray().apply {
            events.forEach { put(it.toJson()) }
        }
    }

    private fun EventItem.toJson(): JSONObject {
        return JSONObject().apply {
            put("id", id)
            put("title", title)
            put("category", category.name)
            put("date", date.toString())
            put("repeatType", repeatType.name)
            put("repeatInterval", repeatInterval)
            put("enableReminder", enableReminder)
            put("reminderTime", reminderTime?.toString())
            put("showInWidget", showInWidget)
            put("createTime", createTime)
        }
    }

    private fun JSONObject.toEventItem(): EventItem {
        return EventItem(
            id = optLong("id", 0L),
            title = optString("title", ""),
            category = runCatching { EventCategory.valueOf(optString("category", EventCategory.OTHER.name)) }.getOrDefault(EventCategory.OTHER),
            date = runCatching { LocalDate.parse(optString("date")) }.getOrElse { LocalDate.now() },
            repeatType = runCatching { RepeatType.valueOf(optString("repeatType", RepeatType.NONE.name)) }.getOrDefault(RepeatType.NONE),
            repeatInterval = optInt("repeatInterval", 0),
            enableReminder = optBoolean("enableReminder", false),
            reminderTime = if (has("reminderTime") && !isNull("reminderTime")) {
                optString("reminderTime").takeIf { it.isNotBlank() }?.let { runCatching { LocalTime.parse(it) }.getOrNull() }
            } else {
                null
            },
            showInWidget = optBoolean("showInWidget", false),
            createTime = optLong("createTime", System.currentTimeMillis()),
        )
    }

    private fun nextId(events: List<EventItem>): Long =
        maxOf(System.currentTimeMillis(), (events.maxOfOrNull { it.id } ?: 0L) + 1L)
}

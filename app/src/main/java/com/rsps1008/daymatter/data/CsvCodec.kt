package com.rsps1008.daysmatter.data

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale

data class CsvImportResult(
    val imported: List<EventItem>,
    val skippedLines: List<String>,
)

object CsvCodec {
    private const val UTF8_BOM = "\uFEFF"
    private val legacyDateFormatter = DateTimeFormatter.ofPattern("uuuu/M/d").withResolverStyle(ResolverStyle.STRICT)
    private val header = listOf(
        "title",
        "category",
        "date",
        "repeatType",
        "repeatInterval",
        "enableReminder",
        "reminderTime",
        "showInWidget",
    )

    fun encode(events: List<EventItem>): String {
        val lines = buildList {
            add(header.joinToString(","))
            events.forEach { event ->
                add(
                    listOf(
                        event.title,
                        event.category.name,
                        event.date.toString(),
                        event.repeatType.name,
                        if (event.repeatInterval > 0) event.repeatInterval.toString() else "",
                        event.enableReminder.toString(),
                        event.reminderTime?.toString().orEmpty(),
                        event.showInWidget.toString(),
                    ).joinToString(",") { escape(it) }
                )
            }
        }
        return UTF8_BOM + lines.joinToString("\n")
    }

    fun decode(csv: String): CsvImportResult {
        val rows = parseRows(csv.removePrefix(UTF8_BOM).replace("\r\n", "\n").replace('\r', '\n'))
        if (rows.isEmpty()) {
            return CsvImportResult(emptyList(), listOf("CSV is empty"))
        }

        if (rows.first().columns?.map { it.trim() } != header) {
            return CsvImportResult(emptyList(), listOf("Invalid CSV header"))
        }
        val imported = mutableListOf<EventItem>()
        val skipped = mutableListOf<String>()

        rows.drop(1).forEach { row ->
            val columns = row.columns
            if (columns == null || columns.size != header.size) {
                skipped += "line ${row.line}: invalid CSV record"
                return@forEach
            }

            val title = columns[0].trim()
            val category = runCatching { EventCategory.valueOf(columns[1].trim().uppercase(Locale.US)) }.getOrNull()
            val date = parseDate(columns[2].trim())
            val repeatType = runCatching { RepeatType.valueOf(columns[3].trim().uppercase(Locale.US)) }.getOrNull()
            val repeatInterval = columns[4].trim().toIntOrNull() ?: 0
            val enableReminder = columns[5].trim().equals("true", ignoreCase = true)
            val reminderTime = columns[6].trim().takeIf { it.isNotEmpty() }?.let { runCatching { LocalTime.parse(it) }.getOrNull() }
            val showInWidget = columns[7].trim().equals("true", ignoreCase = true)

            if (title.isBlank() || category == null || date == null || repeatType == null) {
                skipped += "line ${row.line}: missing required fields"
                return@forEach
            }

            if (enableReminder && reminderTime == null) {
                skipped += "line ${row.line}: invalid reminder time"
                return@forEach
            }

            if (repeatType == RepeatType.CUSTOM && repeatInterval <= 0) {
                skipped += "line ${row.line}: custom repeat interval must be positive"
                return@forEach
            }

            imported += EventItem(
                title = title,
                category = category,
                date = date,
                repeatType = repeatType,
                repeatInterval = repeatInterval,
                enableReminder = enableReminder,
                reminderTime = reminderTime,
                showInWidget = showInWidget,
            )
        }

        return CsvImportResult(imported, skipped)
    }

    private fun escape(text: String): String {
        if (text.contains(',') || text.contains('"') || text.contains('\n') || text.contains('\r')) {
            return "\"" + text.replace("\"", "\"\"") + "\""
        }
        return text
    }

    private data class CsvRow(val line: Int, val columns: List<String>?)

    private fun parseRows(csv: String): List<CsvRow> {
        val rows = mutableListOf<CsvRow>()
        val fields = mutableListOf<String>()
        val current = StringBuilder()
        var quoted = false
        var closedQuote = false
        var malformed = false
        var line = 1
        var recordLine = 1

        fun finishField() {
            fields += current.toString()
            current.clear()
            closedQuote = false
        }

        fun finishRecord() {
            finishField()
            if (malformed || fields.size != 1 || fields[0].isNotBlank()) {
                rows += CsvRow(recordLine, fields.toList().takeUnless { malformed })
            }
            fields.clear()
            malformed = false
        }

        var index = 0
        while (index < csv.length) {
            val character = csv[index]
            when {
                quoted && character == '"' -> {
                    if (csv.getOrNull(index + 1) == '"') {
                        current.append('"')
                        index++
                    } else {
                        quoted = false
                        closedQuote = true
                    }
                }
                quoted -> current.append(character)
                character == ',' -> finishField()
                character == '\n' -> {
                    finishRecord()
                    recordLine = line + 1
                }
                character == '"' && current.isEmpty() && !closedQuote -> quoted = true
                character == '"' || closedQuote -> malformed = true
                else -> current.append(character)
            }
            if (character == '\n') line++
            index++
        }
        if (quoted) malformed = true
        finishRecord()
        return rows
    }

    private fun parseDate(value: String): LocalDate? {
        return runCatching { LocalDate.parse(value) }.getOrNull()
            ?: runCatching { LocalDate.parse(value, legacyDateFormatter) }.getOrNull()
    }
}

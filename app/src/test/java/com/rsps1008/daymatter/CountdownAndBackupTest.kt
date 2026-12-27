package com.rsps1008.daysmatter

import com.rsps1008.daysmatter.data.CountdownLogic
import com.rsps1008.daysmatter.data.CsvCodec
import com.rsps1008.daysmatter.data.EventItem
import com.rsps1008.daysmatter.data.RepeatType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class CountdownAndBackupTest {
    @Test
    fun monthlyAndYearlyEventsStartOnTheirConfiguredDate() {
        val start = LocalDate.of(2028, 2, 29)
        val today = LocalDate.of(2027, 1, 1)
        for (repeat in listOf(RepeatType.MONTHLY, RepeatType.YEARLY)) {
            assertEquals(start, CountdownLogic.resolveTargetDate(event(start, repeat), today))
        }
        assertEquals(LocalDate.of(2029, 2, 28),
            CountdownLogic.resolveTargetDate(event(start, RepeatType.YEARLY), LocalDate.of(2029, 2, 1)))
    }

    @Test
    fun monthlyReminderReschedulesAfterTheOccurrence() {
        val event = event(LocalDate.of(2026, 1, 31), RepeatType.MONTHLY)
        val now = ZonedDateTime.of(2026, 2, 28, 9, 5, 0, 0, ZoneId.of("Asia/Taipei"))
        assertEquals(LocalDate.of(2026, 3, 31), CountdownLogic.nextReminder(event, now)?.toLocalDate())
        assertNull(CountdownLogic.nextReminder(event.copy(repeatType = RepeatType.NONE), now))
        assertNull(CountdownLogic.nextReminder(event.copy(enableReminder = false), now))
    }

    @Test
    fun nextReminderSkipsTheDeliveredDateEvenIfTheClockIsEarlierThanReminderTime() {
        val now = ZonedDateTime.of(2026, 12, 27, 8, 0, 0, 0, ZoneId.of("Asia/Taipei"))
        val event = event(now.toLocalDate(), RepeatType.WEEKLY)
        assertEquals(now.toLocalDate().plusWeeks(1),
            CountdownLogic.nextReminder(event, now, now.toLocalDate().plusDays(1))?.toLocalDate())
    }

    @Test
    fun sortingUsesOneReferenceDateAndListsExpiredEventsLast() {
        val today = LocalDate.of(2026, 12, 27)
        val offsets = listOf(-30L, 2L, -1L, 0L)
        val events = offsets.map { event(today.plusDays(it), RepeatType.NONE) }
        assertEquals(listOf(0L, 2L, -1L, -30L).map { today.plusDays(it) },
            CountdownLogic.sortedTargets(events, today).map { it.second })
    }

    @Test
    fun csvRoundTripsQuotedMultilineTitlesAndReportsInvalidDates() {
        val event = event(LocalDate.of(2028, 2, 29), RepeatType.YEARLY)
            .copy(title = "聚會, \"家人\"\n晚上")
        val csv = CsvCodec.encode(listOf(event))
        assertEquals(event.title, CsvCodec.decode(csv).imported.single().title)
        val badCsv = csv.replace("2028-02-29", "2027/2/29")
        val invalid = CsvCodec.decode(badCsv)
        assertTrue(invalid.imported.isEmpty())
        assertTrue(invalid.skippedLines.single().startsWith("line 2"))
        assertEquals(event.date, CsvCodec.decode(csv.replace("2028-02-29", "2028/2/29")).imported.single().date)
        assertTrue(CsvCodec.decode("wrong,header").skippedLines.isNotEmpty())
    }

    private fun event(date: LocalDate, repeat: RepeatType) = EventItem(
        title = "Event",
        category = com.rsps1008.daysmatter.data.EventCategory.OTHER,
        date = date,
        repeatType = repeat,
        enableReminder = true,
        reminderTime = LocalTime.of(9, 0),
    )
}

package com.rsps1008.daysmatter

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rsps1008.daysmatter.data.DayMatterRepository
import com.rsps1008.daysmatter.data.EventItem
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class MainViewModel : ViewModel() {
    val events: StateFlow<List<EventItem>> = DayMatterRepository.events

    suspend fun save(event: EventItem) = DayMatterRepository.upsert(event)
    suspend fun delete(eventId: Long) = DayMatterRepository.delete(eventId)
    suspend fun clearAll() = DayMatterRepository.clearAll()
    suspend fun deleteExpired(today: java.time.LocalDate) = DayMatterRepository.deleteExpired(today)

    suspend fun importCsv(csv: String, replaceExisting: Boolean = false) =
        DayMatterRepository.importCsv(csv, replaceExisting)

    suspend fun exportCsv(): String = DayMatterRepository.exportCsv()
}

package ru.skypro.avatar.student.ui.myday

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import ru.skypro.avatar.student.data.schedule.ScheduleRepository
import ru.skypro.avatar.student.domain.schedule.Slot
import ru.skypro.avatar.student.ui.state.UiState
import ru.skypro.avatar.student.ui.state.httpCode
import ru.skypro.avatar.student.core.logging.AppLog
import java.time.LocalDate
import ru.skypro.avatar.student.core.time.StudyClock
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first

data class MyDayContent(
    val slots: List<Slot> = emptyList(),
    val date: LocalDate = LocalDate.now(),
    val timeZone: String = "",
)

class MyDayViewModel(
    private val schedule: ScheduleRepository,
    private val clock: StudyClock = StudyClock(),
) : ViewModel() {
    private val _state = MutableStateFlow<UiState<MyDayContent>>(UiState.Loading)
    val state: StateFlow<UiState<MyDayContent>> = _state
    private var loading: Job? = null
    /** Учебный день последней загрузки (не сбрасывается при уходе приложения в фон). */
    private var requestedDay: LocalDate? = null

    fun load() {
        AppLog.d(AppLog.DAY, "vm load")
        loading?.cancel()
        val requested = clock.today()
        requestedDay = requested
        // Данные только того же учебного дня можно оставить на экране; вчерашние — никогда.
        val previous = (_state.value as? UiState.Content)?.takeIf { it.data.date == requested }
        if (previous == null) _state.value = UiState.Loading
        loading = viewModelScope.launch {
            var today = requested
            try {
                var day = schedule.day(requested.toString()).first()
                clock.accept(day.timeZone)
                today = clock.today()
                requestedDay = today
                if (today != requested) day = schedule.day(today.toString()).first()
                currentCoroutineContext().ensureActive()
                _state.value = UiState.Content(MyDayContent(day.slots, today, day.timeZone))
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                val message = "Не удалось загрузить день${httpCode(e)}"
                _state.value = if (previous != null && previous.data.date == today) {
                    previous.copy(refreshError = message)
                } else UiState.Error(message)
            }
        }
    }

    /**
     * Перезагружает «Мой день», если учебная дата сменилась с последней загрузки
     * (например, приложение было в фоне в полночь). Возвращает true, если загрузка запущена.
     */
    fun refreshIfDayChanged(): Boolean {
        val last = requestedDay ?: return false
        if (clock.today() == last) return false
        load()
        return true
    }
}

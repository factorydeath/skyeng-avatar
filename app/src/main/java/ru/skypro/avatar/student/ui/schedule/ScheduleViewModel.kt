package ru.skypro.avatar.student.ui.schedule

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import ru.skypro.avatar.student.data.schedule.ScheduleRepository
import ru.skypro.avatar.student.domain.schedule.WeekSchedule
import ru.skypro.avatar.student.ui.state.UiState
import ru.skypro.avatar.student.ui.state.httpCode
import ru.skypro.avatar.student.core.logging.AppLog
import ru.skypro.avatar.student.core.time.StudyClock
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import java.time.DayOfWeek
import java.time.temporal.TemporalAdjusters

class ScheduleViewModel(private val repo: ScheduleRepository, private val clock: StudyClock = StudyClock()) : ViewModel() {
    private val _week = MutableStateFlow<UiState<WeekSchedule>>(UiState.Loading)
    val week: StateFlow<UiState<WeekSchedule>> = _week
    private var loading: Job? = null
    /** Начало недели, к которой относятся данные в [week] (Content). */
    private var shownStart: String? = null

    fun loadCurrentWeek() {
        val monday = clock.today().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        loadWeek(monday.toString(), monday.plusDays(6).toString(), currentWeek = true)
    }

    fun loadWeek(startIso: String, endIso: String, currentWeek: Boolean = false) {
        AppLog.d(AppLog.SCHEDULE, "vm loadWeek")
        loading?.cancel()
        // Данные той же недели остаются на экране во время обновления и при его ошибке.
        val previous = (_week.value as? UiState.Content)?.takeIf { shownStart == startIso }
        if (previous == null) _week.value = UiState.Loading
        loading = viewModelScope.launch {
            try {
                var start = startIso
                var data = repo.week(startIso, endIso).first()
                clock.accept(data.timeZone)
                val monday = clock.today().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                if (currentWeek && monday.toString() != startIso) {
                    start = monday.toString()
                    data = repo.week(start, monday.plusDays(6).toString()).first()
                }
                currentCoroutineContext().ensureActive()
                shownStart = start
                _week.value = UiState.Content(data)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                val message = "Не удалось загрузить расписание${httpCode(e)}"
                _week.value = if (previous != null) previous.copy(refreshError = message) else UiState.Error(message)
            }
        }
    }
}

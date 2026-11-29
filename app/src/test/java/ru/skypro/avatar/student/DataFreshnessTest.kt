package ru.skypro.avatar.student

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import ru.skypro.avatar.student.core.network.ApiException
import ru.skypro.avatar.student.core.network.ApiJson
import ru.skypro.avatar.student.core.network.dto.*
import ru.skypro.avatar.student.core.time.StudyClock
import ru.skypro.avatar.student.data.schedule.KtorScheduleRepository
import ru.skypro.avatar.student.data.schedule.ScheduleRepository
import ru.skypro.avatar.student.data.schedule.chronological
import ru.skypro.avatar.student.data.schedule.toDomain
import ru.skypro.avatar.student.domain.schedule.*
import ru.skypro.avatar.student.ui.myday.MyDayViewModel
import ru.skypro.avatar.student.ui.schedule.ScheduleViewModel
import ru.skypro.avatar.student.ui.state.UiState

/** Часы, которые тест может сдвигать (23:59 → 00:01). */
private class MutableClock(var now: Instant, private val zone: ZoneId = ZoneOffset.UTC) : Clock() {
    override fun getZone(): ZoneId = zone
    override fun withZone(zone: ZoneId): Clock = MutableClockView(this, zone)
    override fun instant(): Instant = now
}

private class MutableClockView(private val base: MutableClock, private val zone: ZoneId) : Clock() {
    override fun getZone(): ZoneId = zone
    override fun withZone(zone: ZoneId): Clock = MutableClockView(base, zone)
    override fun instant(): Instant = base.now
}

@OptIn(ExperimentalCoroutinesApi::class)
class ScheduleFreshnessTest {
    private val dispatcher = StandardTestDispatcher()
    private var http: HttpClient? = null
    @Before fun before() { Dispatchers.setMain(dispatcher) }
    @After fun after() { http?.close(); Dispatchers.resetMain() }

    private fun repo(body: (path: String) -> Pair<HttpStatusCode, String>): KtorScheduleRepository {
        val client = HttpClient(MockEngine) {
            engine {
                dispatcher = this@ScheduleFreshnessTest.dispatcher
                addHandler { request ->
                    val (status, text) = body(request.url.encodedPath)
                    respond(text, status)
                }
            }
        }
        http = client
        return KtorScheduleRepository(client)
    }

    private suspend fun <T> failure(block: suspend () -> T): Throwable? = try { block(); null } catch (e: Exception) { e }

    @Test fun dayWithoutSlotsFieldIsUnavailableNotFreeDay() = runTest(dispatcher) {
        for (body in listOf("{}", """{"date":"2026-10-12"}""", """{"date":"2026-10-12","slots":null}""")) {
            val e = failure { repo { HttpStatusCode.OK to body }.day("2026-10-12").first() }
            assertTrue(body, e is ApiException.Parse)
        }
        val empty = repo { HttpStatusCode.OK to """{"date":"2026-10-12","slots":[]}""" }.day("2026-10-12").first()
        assertTrue(empty.slots.isEmpty())
    }

    @Test fun dayResponseForAnotherDateIsRejected() = runTest(dispatcher) {
        val e = failure { repo { HttpStatusCode.OK to """{"date":"2026-10-11","slots":[]}""" }.day("2026-10-12").first() }
        assertTrue(e is ApiException.Parse)
        val same = repo { HttpStatusCode.OK to """{"date":"2026-10-12T00:00:00+03:00","slots":[]}""" }.day("2026-10-12").first()
        assertEquals(0, same.slots.size)
    }

    @Test fun weekWithoutDaysFieldIsUnavailableAndPartialDayIsMarkedUnknown() = runTest(dispatcher) {
        assertTrue(failure { repo { HttpStatusCode.OK to "{}" }.week("2026-10-12", "2026-10-18").first() } is ApiException.Parse)
        val week = repo {
            HttpStatusCode.OK to """{"timezone":"Europe/Moscow","days":[
                {"date":"2026-10-13","slots":[]},
                {"date":"2026-10-12"},
                {"date":"2026-10-16","slots":[]}]}"""
        }.week("2026-10-12", "2026-10-18").first()
        assertEquals(listOf("2026-10-12", "2026-10-13", "2026-10-16", "2026-10-17"), week.days.map { it.date })
        assertFalse(week.days[0].slotsKnown)
        assertTrue(week.days[1].slotsKnown)
        assertEquals("", week.lunchLabel)
    }

    @Test fun slotsAreOrderedByInstantNotIsoString() {
        val day = DayScheduleDto(
            date = "2026-10-12",
            timezone = "Europe/Moscow",
            slots = listOf(
                SlotDto(slotId = 3, startsAt = ""),
                SlotDto(slotId = 2, startsAt = "2026-10-12T09:00:00+03:00"),
                SlotDto(slotId = 1, startsAt = "2026-10-12T05:30:00Z"),
            ),
        ).toDomain()
        assertEquals(listOf(1L, 2L, 3L), day.slots.map { it.id })
        assertEquals(1L, day.slots.reversed().chronological().first().id)
    }

    @Test fun emptyTitleFallsBackToOwnTitleAndEmptyActionUrlToFallback() {
        val slot = ApiJson.decodeFromString<SlotDto>(
            """{"title":"","ownTitle":"Своё","context":{"actions":[{"kind":"open","title":"Открыть","url":"https://avatar.skyeng.ru/a","openTarget":{"type":"x","url":""}}]}}""",
        ).toDomain()
        assertEquals("Своё", slot.title)
        assertEquals("https://avatar.skyeng.ru/a", slot.actions.single().url)
    }

    @Test fun myDayKeepsSameDayDataOnRefreshFailureButNeverYesterdays() = runTest(dispatcher) {
        val clock = MutableClock(Instant.parse("2026-10-12T20:00:00Z"))
        val studyClock = StudyClock(clock).apply { accept("Europe/Moscow") }
        var fail = false
        val repo = object : ScheduleRepository {
            override fun week(startIsoDate: String, endIsoDate: String): Flow<WeekSchedule> = error("unused")
            override fun day(dateIso: String) = flow {
                if (fail) throw ApiException.Http(503)
                emit(DaySchedule(dateIso, listOf(Slot(1, "lesson", "math", "Урок", "${dateIso}T10:00:00+03:00", "")), "Europe/Moscow"))
            }
        }
        val vm = MyDayViewModel(repo, studyClock)
        vm.load(); advanceUntilIdle()
        fail = true
        vm.load(); advanceUntilIdle()
        val stale = vm.state.value as UiState.Content
        assertEquals("2026-10-12", stale.data.date.toString())
        assertNotNull(stale.refreshError)
        assertEquals(1, stale.data.slots.size)

        clock.now = Instant.parse("2026-10-12T21:01:00Z") // 00:01 по Москве
        vm.load(); advanceUntilIdle()
        assertTrue(vm.state.value is UiState.Error)
    }

    @Test fun midnightPassedInBackgroundReloadsOnceAndSameDayDoesNotRequest() = runTest(dispatcher) {
        val clock = MutableClock(Instant.parse("2026-10-12T20:59:00Z")) // 23:59 по Москве
        val studyClock = StudyClock(clock).apply { accept("Europe/Moscow") }
        val requested = mutableListOf<String>()
        val repo = object : ScheduleRepository {
            override fun week(startIsoDate: String, endIsoDate: String): Flow<WeekSchedule> = error("unused")
            override fun day(dateIso: String) = flow {
                requested += dateIso
                emit(DaySchedule(dateIso, emptyList(), "Europe/Moscow"))
            }
        }
        val vm = MyDayViewModel(repo, studyClock)
        assertFalse(vm.refreshIfDayChanged()) // до первой загрузки — ничего
        vm.load(); advanceUntilIdle()
        assertFalse(vm.refreshIfDayChanged()) // возврат в тот же день — без запроса
        assertEquals(listOf("2026-10-12"), requested)

        clock.now = Instant.parse("2026-10-12T21:01:00Z") // 00:01 следующего дня, приложение было в фоне
        assertTrue(vm.refreshIfDayChanged()); advanceUntilIdle()
        assertEquals(listOf("2026-10-12", "2026-10-13"), requested)
        assertEquals("2026-10-13", (vm.state.value as UiState.Content).data.date.toString())
        assertFalse(vm.refreshIfDayChanged())
        assertEquals(2, requested.size)
    }

    @Test fun weekRefreshFailureKeepsSameWeekMarkedStale() = runTest(dispatcher) {
        var fail = false
        val repo = object : ScheduleRepository {
            override fun day(dateIso: String): Flow<DaySchedule> = error("unused")
            override fun week(startIsoDate: String, endIsoDate: String) = flow {
                if (fail) throw ApiException.Network(java.io.IOException("offline"))
                emit(WeekSchedule("UTC", startIsoDate, emptyList()))
            }
        }
        val vm = ScheduleViewModel(repo)
        vm.loadWeek("a", "a"); advanceUntilIdle()
        fail = true
        vm.loadWeek("a", "a"); advanceUntilIdle()
        val stale = vm.week.value as UiState.Content
        assertEquals("a", stale.data.lunchLabel)
        assertTrue(stale.refreshError!!.contains("нет связи"))
        vm.loadWeek("b", "b"); advanceUntilIdle()
        assertTrue(vm.week.value is UiState.Error)
    }
}

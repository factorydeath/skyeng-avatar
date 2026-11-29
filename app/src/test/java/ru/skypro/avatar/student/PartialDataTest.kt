package ru.skypro.avatar.student

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import ru.skypro.avatar.student.core.network.ApiException
import ru.skypro.avatar.student.core.network.ApiJson
import ru.skypro.avatar.student.core.network.dto.*
import ru.skypro.avatar.student.data.day.KtorDayExtrasRepository
import ru.skypro.avatar.student.data.day.toBrsSummary
import ru.skypro.avatar.student.data.docs.KtorDocumentsRepository
import ru.skypro.avatar.student.data.profile.KtorProfileRepository
import ru.skypro.avatar.student.data.subjects.KtorSubjectsRepository
import ru.skypro.avatar.student.data.subjects.isLessonDebt
import ru.skypro.avatar.student.data.subjects.toDomain
import ru.skypro.avatar.student.ui.profile.ProfileViewModel
import ru.skypro.avatar.student.ui.profile.profileState
import ru.skypro.avatar.student.ui.screens.countValue
import ru.skypro.avatar.student.ui.screens.lessonsValue
import ru.skypro.avatar.student.ui.screens.subjectProgress
import ru.skypro.avatar.student.ui.state.UiState

@OptIn(ExperimentalCoroutinesApi::class)
class PartialDataTest {
    private val dispatcher = StandardTestDispatcher()
    private var http: HttpClient? = null
    @Before fun before() { Dispatchers.setMain(dispatcher) }
    @After fun after() { http?.close(); Dispatchers.resetMain() }

    private fun client(handler: (path: String) -> Pair<HttpStatusCode, String>): HttpClient = HttpClient(MockEngine) {
        engine {
            dispatcher = this@PartialDataTest.dispatcher
            addHandler { request ->
                val (status, text) = handler(request.url.encodedPath)
                respond(text, status)
            }
        }
    }.also { http = it }

    private suspend fun <T> failure(block: suspend () -> T): Throwable? = try { block(); null } catch (e: Exception) { e }

    private val summaryJson = """{"averageGrade":4.2,"debts":2,"lessons":{"completed":10,"total":20},"subjects":3}"""
    private val questionnaireJson = """{"version":1,"data":{"selectedInterests":["it"],"favoriteInterests":["it"]}}"""
    private val linksJson = """{"personalRoute":{"title":"Маршрут","url":"https://avatar.skyeng.ru/route"}}"""

    private fun profileVm(failing: Set<String>): ProfileViewModel {
        val c = client { path ->
            val key = path.substringAfterLast('/')
            when {
                key in failing -> HttpStatusCode.ServiceUnavailable to ""
                key == "academic-summary" -> HttpStatusCode.OK to summaryJson
                key == "profile-questionnaire" -> HttpStatusCode.OK to questionnaireJson
                key == "helpful-links" -> HttpStatusCode.OK to linksJson
                else -> HttpStatusCode.Forbidden to ""
            }
        }
        return ProfileViewModel(KtorProfileRepository(c), KtorDayExtrasRepository(c))
    }

    @Test fun linksFailureDoesNotHideSummary() = runTest(dispatcher) {
        val vm = profileVm(setOf("helpful-links")); vm.load(); advanceUntilIdle()
        val data = (vm.summary.value as UiState.Content).data
        assertEquals(3, data.summary!!.subjects)
        assertEquals(2, data.summary!!.debts)
        assertEquals(listOf("it"), data.interests)
        assertNotNull(data.linksError)
        assertNull(data.summaryError)
    }

    @Test fun questionnaireFailureDoesNotHideSummary() = runTest(dispatcher) {
        val vm = profileVm(setOf("profile-questionnaire")); vm.load(); advanceUntilIdle()
        val data = (vm.summary.value as UiState.Content).data
        assertEquals(3, data.summary!!.subjects)
        assertEquals("https://avatar.skyeng.ru/route", data.personalRouteUrl)
        assertNotNull(data.questionnaireError)
    }

    @Test fun summaryFailureIsNotShownAsZeros() = runTest(dispatcher) {
        val vm = profileVm(setOf("academic-summary")); vm.load(); advanceUntilIdle()
        val data = (vm.summary.value as UiState.Content).data
        assertNull(data.summary)
        assertTrue(data.summaryError!!.contains("HTTP 503"))
        assertEquals(listOf("it"), data.interests)
    }

    @Test fun allProfilePartsFailedIsError() {
        val e = Result.failure<Nothing>(ApiException.Http(503))
        assertTrue(profileState(e, e, e) is UiState.Error)
    }

    @Test fun missingSummaryCountersAreUnknownNotZero() {
        val empty = ApiJson.decodeFromString<AcademicSummaryDto>("{}")
        assertEquals("—", countValue(empty.debts))
        assertEquals("—", countValue(empty.subjects))
        assertEquals("—", lessonsValue(empty.lessons?.completed, empty.lessons?.total))
        val zero = ApiJson.decodeFromString<AcademicSummaryDto>("""{"debts":0,"subjects":0,"lessons":{"completed":0,"total":0}}""")
        assertEquals("0", countValue(zero.debts))
        assertEquals("0/0", lessonsValue(zero.lessons?.completed, zero.lessons?.total))
    }

    @Test fun brsMissingPercentIsUnknownAndEmptyTotalIsNotZeroScore() {
        val noPercent = ApiJson.decodeFromString<BrsResponseDto>(
            """{"availability":"available","rating":{"currentTotal":{"earned":42,"available":100},"disciplinary_points":{"current":0,"initial":0}}}""",
        ).toBrsSummary()!!
        assertNull(noPercent.percent)
        assertEquals(42.0, noPercent.totalEarned, 0.0)
        val emptyTotal = ApiJson.decodeFromString<BrsResponseDto>(
            """{"availability":"available","rating":{"currentTotal":{},"disciplinary_points":{"current":0,"initial":0}}}""",
        )
        val emptySummary = emptyTotal.toBrsSummary()!!
        assertEquals(0.0, emptySummary.totalEarned, 0.0)
        assertNull(emptySummary.totalAvailable)
        val noAvailable = ApiJson.decodeFromString<BrsResponseDto>(
            """{"availability":"available","rating":{"currentTotal":{"earned":42},"disciplinary_points":{"current":0,"initial":0}}}""",
        ).toBrsSummary()!!
        assertNull(noAvailable.totalAvailable)
    }

    @Test fun subjectsWithoutListAreUnavailableButEmptyListIsValid() = runTest(dispatcher) {
        for (body in listOf("{}", """{"subjects":null}""")) {
            val e = failure { KtorSubjectsRepository(client { HttpStatusCode.OK to body }).subjects().first() }
            assertTrue(body, e is ApiException.Parse)
        }
        assertTrue(KtorSubjectsRepository(client { HttpStatusCode.OK to """{"subjects":[]}""" }).subjects().first().isEmpty())
    }

    @Test fun documentsWithoutListAreUnavailableButEmptyListIsValid() = runTest(dispatcher) {
        for (body in listOf("{}", """{"documents":null}""")) {
            val e = failure { KtorDocumentsRepository(client { HttpStatusCode.OK to body }).documents().first() }
            assertTrue(body, e is ApiException.Parse)
        }
        assertTrue(KtorDocumentsRepository(client { HttpStatusCode.OK to """{"documents":[]}""" }).documents().first().isEmpty())
    }

    @Test fun missingSubjectProgressAndDebtsStayUnknown() {
        val unknown = ApiJson.decodeFromString<SubjectDto>("""{"subjectCode":"math"}""").toDomain()
        assertNull(unknown.lessonsDone); assertNull(unknown.lessonsTotal); assertNull(unknown.debts)
        assertNull(subjectProgress(unknown.lessonsDone, unknown.lessonsTotal))
        val real = ApiJson.decodeFromString<SubjectDto>("""{"subjectCode":"math","lessonProgress":{"completed":0,"total":4},"debts":{"count":0}}""").toDomain()
        assertEquals(0f, subjectProgress(real.lessonsDone, real.lessonsTotal))
        assertEquals(0, real.debts)
        assertNull(subjectProgress(0, 0))
    }

    @Test fun professionLinkSkipsEmptyStringsAndMissingCompletenessIsNotZeroPercent() = runTest(dispatcher) {
        val body = """{"modules":[{"moduleTitle":"M","lessons":[
            {"streamLessonTitle":"L1","streamLessonLink":"","launchUrl":"https://avatar.skyeng.ru/l1"},
            {"streamLessonTitle":"L2","completeness":40}],
            "lives":[{"title":"Live","trackingJoinUrl":"","joinUrl":"https://avatar.skyeng.ru/live"}]}]}"""
        val items = KtorSubjectsRepository(client { HttpStatusCode.OK to body }).detailSections("soft_skills").first().single().items
        assertEquals("https://avatar.skyeng.ru/live", items[0].openUrl)
        assertEquals("https://avatar.skyeng.ru/l1", items[1].openUrl)
        assertEquals("", items[1].status)
        assertEquals("40%", items[2].status)
    }

    @Test fun lessonDebtRequiresValidDates() {
        val now = "2026-10-09"
        // Пустая completedAt — не завершение: просроченный тест остаётся долгом.
        assertTrue(isLessonDebt("test", "Тест", null, false, "", null, null, "2026-09-07", now))
        // Пустой или неверный дедлайн не назначает долг.
        assertFalse(isLessonDebt("test", "Тест", null, false, null, null, null, "", now))
        assertFalse(isLessonDebt("test", "Тест", null, false, null, null, null, "soon", now))
        // Действительная дата завершения снимает долг.
        assertFalse(isLessonDebt("test", "Тест", null, false, "2026-09-06T10:00:00+03:00", null, null, "2026-09-07", now))
        assertFalse(isLessonDebt("test", "Тест", null, false, null, null, null, "2026-09-07", ""))
    }
}

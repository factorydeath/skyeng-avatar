package ru.skypro.avatar.student

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.cookies.CookiesStorage
import io.ktor.client.plugins.cookies.HttpCookies
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.http.ContentType
import io.ktor.http.Cookie
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.ktor.http.headersOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import io.ktor.serialization.kotlinx.json.json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.skypro.avatar.student.core.network.ApiJson
import ru.skypro.avatar.student.core.network.SkyengTokenBearer
import ru.skypro.avatar.student.core.network.dto.HelpfulLinksDto
import ru.skypro.avatar.student.core.network.dto.SlotDto
import ru.skypro.avatar.student.data.schedule.toDomain
import ru.skypro.avatar.student.data.subjects.DetailKind
import ru.skypro.avatar.student.data.subjects.KtorSubjectsRepository
import ru.skypro.avatar.student.data.subjects.detailKind
import ru.skypro.avatar.student.data.trainer.parseCondition
import ru.skypro.avatar.student.domain.trainer.ConditionPart

@OptIn(ExperimentalCoroutinesApi::class)
class PlatformEndpointsTest {
    private val dispatcher = StandardTestDispatcher()

    @Test
    fun routingCoversPythonEnglishInProfessionAndRouteName() {
        assertEquals(DetailKind.PYTHON, detailKind("python"))
        assertEquals(DetailKind.ENGLISH_IN_PROFESSION, detailKind("english_in_profession"))
        assertEquals(DetailKind.SCHOOL, detailKind("history"))
        assertEquals(
            DetailKind.SCHOOL,
            detailKind("custom_school", "college_student_cabinet.get_student_school_subject_schedule"),
        )
        assertEquals(
            DetailKind.ENGLISH_IN_PROFESSION,
            detailKind("english_prof", "college_student_cabinet.get_student_english_in_profession_schedule"),
        )
    }

    @Test
    fun subjectsRepositoryUsesLiveEndpointsAndNestedUrls() = runTest(dispatcher) {
        val seenUrls = mutableListOf<String>()
        val client = HttpClient(MockEngine) {
            engine {
                dispatcher = this@PlatformEndpointsTest.dispatcher
                addHandler { req ->
                    seenUrls += req.url.toString()
                    val path = req.url.encodedPath
                    val body = when {
                        path.endsWith("/single-student-account/python") ->
                            """{"scheduleData":{"modules":[{"moduleTitle":"Py1","lessons":[{"streamLessonTitle":"Intro","homework":{"homeWorkUrl":"https://avatar.skyeng.ru/hw1","isDebt":true}}]}]},"trainerExternalId":"ext-1"}"""
                        path.endsWith("/single-student-account/english") ->
                            """{"schedule":{"open":[{"title":"En1","lessons":[{"title":"Test 1","type":"test","status":"failed","deadlineAt":"2026-09-01","attempts":{"history":[{"detailUrl":"https://ai-tutor.skyeng.ru/lesson/test/result/abc"}]}}]}]},"previousSemesterSchedule":{"open":[{"title":"Prev","lessons":[{"title":"Old","type":"lesson","status":"completed","taskUrl":"https://avatar.skyeng.ru/old"}]}]}}"""
                        path.endsWith("/single-student-account/school-subject") ->
                            """{"schedule":{"open":[{"title":"Sec","lessons":[{"title":"Task","type":"self_study","availableAt":"2026-01-01","homework":{"homeWorkUrl":"https://vimbox.skyeng.ru/room/1","isDebt":true}}]}]}}"""
                        path.endsWith("/single-student-account/math") ->
                            """{"webinars":[],"pinnedEventDays":[{"date":"2026-10-21","isPinned":true,"events":[{"id":"1f195943-73fd-6b18-949b-317c3ff1d989","title":"Retake","kind":"test","status":"in_progress"}]}],"eventDays":[]}"""
                        else -> "{}"
                    }
                    respond(body, HttpStatusCode.OK)
                }
            }
        }
        client.use { http ->
            val repo = KtorSubjectsRepository(http)

            val py = repo.detailSections("python").first()
            assertTrue(seenUrls.last().endsWith("/api/v1/college-student-cabinet/single-student-account/python"))
            assertEquals("https://avatar.skyeng.ru/hw1", py.single().items.single().openUrl)

            val enProf = repo.detailSections("english_in_profession").first()
            assertTrue(seenUrls.last().contains("/api/v3/college-student-cabinet/single-student-account/english?subject=english_in_profession"))
            assertEquals("https://ai-tutor.skyeng.ru/lesson/test/result/abc", enProf.first().items.single().openUrl)

            val school = repo.detailSections("homeschool").first()
            assertTrue(seenUrls.last().contains("/api/v2/college-student-cabinet/single-student-account/school-subject?subjectEnum=basics_of_security"))
            assertEquals("https://vimbox.skyeng.ru/room/1", school.single().items.single().openUrl)

            val math = repo.detailSections("math").first()
            assertTrue(seenUrls.last().endsWith("/api/v1/college-student-cabinet/single-student-account/math"))
            val retake = math.first { it.title == "2026-10-21" }.items.single()
            assertEquals("/code/test/1f195943-73fd-6b18-949b-317c3ff1d989", retake.openUrl)
        }
    }

    @Test
    fun slotMapperExtractsCodeTestOpenTargetResultsUrlAndBindings() {
        val raw = """{
            "slotId": 10,
            "activityType": "test",
            "subject": "math",
            "title": "Exam",
            "startsAt": "2026-10-21T15:00:00+03:00",
            "endsAt": "2026-10-21T16:00:00+03:00",
            "context": {
                "state": "has-actions",
                "debtsCount": 1,
                "actions": [{"kind": "debt", "title": "ПА тест", "openTarget": {"type": "code-test", "testId": "11111111-2222-3333-4444-555555555555"}}],
                "test": {"resultsUrl": "/code/test/11111111-2222-3333-4444-555555555555"}
            }
        }"""
        val slot = ApiJson.decodeFromString<SlotDto>(raw).toDomain("Europe/Moscow")
        assertEquals("https://avatar.skyeng.ru/code/test/11111111-2222-3333-4444-555555555555", slot.actions[0].url)
        assertEquals("/code/test/11111111-2222-3333-4444-555555555555", slot.actions[1].url)

        val bindingSlot = ApiJson.decodeFromString<SlotDto>(
            """{"slotId": 11, "bindings": [{"source": "url", "url": "https://avatar.skyeng.ru/event"}]}""",
        ).toDomain()
        assertEquals("https://avatar.skyeng.ru/event", bindingSlot.actions.single().url)
    }

    @Test
    fun helpfulLinksParsesExtraLinksAndVimImageParses() {
        val links = ApiJson.decodeFromString<HelpfulLinksDto>(
            """{"personalRoute":{"title":"Route","url":"https://avatar.skyeng.ru/r"},"links":[{"title":"FAQ","url":"https://avatar.skyeng.ru/faq"}]}""",
        )
        assertEquals("https://avatar.skyeng.ru/faq", links.links.single().url)

        val parts = parseCondition("""<p>График:<vim-image resource-id="res-42"></vim-image></p>""")
        assertEquals(
            listOf(ConditionPart.Text("График:"), ConditionPart.Image("vim-image://res-42")),
            parts,
        )
    }

    @Test
    fun bearerPluginAddsTokenGlobalForPlatformRequests() = runTest(dispatcher) {
        var authHeader: String? = null
        val storage = object : CookiesStorage {
            override suspend fun get(requestUrl: Url): List<Cookie> = listOf(Cookie("token_global", "header.payload.signature"))
            override suspend fun addCookie(requestUrl: Url, cookie: Cookie) = Unit
            override fun close() = Unit
        }
        val client = HttpClient(MockEngine) {
            engine {
                dispatcher = this@PlatformEndpointsTest.dispatcher
                addHandler { req ->
                    authHeader = req.headers[HttpHeaders.Authorization]
                    respond("{}", HttpStatusCode.OK)
                }
            }
            install(HttpCookies) { this.storage = storage }
            install(SkyengTokenBearer) { cookiesStorage = storage }
        }
        client.use {
            it.get("https://edu-avatar.skyeng.ru/api/v1/college-student-cabinet/student-config")
            assertEquals("Bearer header.payload.signature", authHeader)
            authHeader = null
            it.get("https://example.org/test")
            assertEquals(null, authHeader)
        }
    }

    @Test
    fun bearerPluginIgnoresServiceTokenStub() = runTest(dispatcher) {
        var authHeader: String? = null
        val storage = object : CookiesStorage {
            override suspend fun get(requestUrl: Url): List<Cookie> = listOf(Cookie("token_global", "fake"))
            override suspend fun addCookie(requestUrl: Url, cookie: Cookie) = Unit
            override fun close() = Unit
        }
        val client = HttpClient(MockEngine) {
            engine {
                dispatcher = this@PlatformEndpointsTest.dispatcher
                addHandler { req ->
                    authHeader = req.headers[HttpHeaders.Authorization]
                    respond("{}", HttpStatusCode.OK)
                }
            }
            install(HttpCookies) { this.storage = storage }
            install(SkyengTokenBearer) { cookiesStorage = storage }
        }
        client.use {
            it.get("https://edu-avatar.skyeng.ru/api/v1/college-student-cabinet/student-config")
            assertNull(authHeader)
        }
    }

    @Test
    fun subjectsRetryWithoutBearerOnBadRequest() = runTest(dispatcher) {
        val authHeaders = mutableListOf<String?>()
        val storage = object : CookiesStorage {
            override suspend fun get(requestUrl: Url): List<Cookie> =
                listOf(Cookie("token_global", "header.payload.signature"))
            override suspend fun addCookie(requestUrl: Url, cookie: Cookie) = Unit
            override fun close() = Unit
        }
        val jsonHeaders = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
        val client = HttpClient(MockEngine) {
            engine {
                dispatcher = this@PlatformEndpointsTest.dispatcher
                addHandler { req ->
                    authHeaders += req.headers[HttpHeaders.Authorization]
                    if (req.headers.contains(HttpHeaders.Authorization)) {
                        respond("""{"error":"bad bearer"}""", HttpStatusCode.BadRequest, jsonHeaders)
                    } else {
                        respond("""{"subjects":[]}""", HttpStatusCode.OK, jsonHeaders)
                    }
                }
            }
            install(ContentNegotiation) { json(ApiJson) }
            install(HttpCookies) { this.storage = storage }
            install(SkyengTokenBearer) { cookiesStorage = storage }
        }
        client.use {
            assertTrue(KtorSubjectsRepository(it).subjects().first().isEmpty())
            assertEquals(2, authHeaders.size)
            assertEquals("Bearer header.payload.signature", authHeaders[0])
            assertNull(authHeaders[1])
        }
    }
}

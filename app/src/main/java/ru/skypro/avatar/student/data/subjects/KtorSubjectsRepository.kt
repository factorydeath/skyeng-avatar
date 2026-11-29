package ru.skypro.avatar.student.data.subjects

import io.ktor.client.HttpClient
import io.ktor.client.request.parameter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import ru.skypro.avatar.student.core.logging.AppLog
import ru.skypro.avatar.student.core.network.ApiEndpoints
import ru.skypro.avatar.student.core.network.getDecoded
import ru.skypro.avatar.student.core.network.ApiException
import ru.skypro.avatar.student.data.schedule.firstNonBlank
import ru.skypro.avatar.student.core.time.studyClock
import ru.skypro.avatar.student.core.network.dto.EnglishDto
import ru.skypro.avatar.student.core.network.dto.MathDetailDto
import ru.skypro.avatar.student.core.network.dto.ProfessionDetailDto
import ru.skypro.avatar.student.core.network.dto.ProfessionModuleDto
import ru.skypro.avatar.student.core.network.dto.PythonDetailDto
import ru.skypro.avatar.student.core.network.dto.SchoolModuleDto
import ru.skypro.avatar.student.core.network.dto.SchoolSubjectDto
import ru.skypro.avatar.student.core.network.dto.SubjectsResponseDto
import ru.skypro.avatar.student.domain.subjects.DetailItem
import ru.skypro.avatar.student.domain.subjects.DetailSection
import ru.skypro.avatar.student.domain.subjects.Subject

class KtorSubjectsRepository(private val client: HttpClient) : SubjectsRepository {
    override fun subjects(): Flow<List<Subject>> = flow {
        AppLog.d(AppLog.SUBJECTS, "subjects start")
        try {
            val dto: SubjectsResponseDto = client.getDecoded(
                ApiEndpoints.SUBJECTS,
                AppLog.SUBJECTS,
                "subjects",
                retryWithoutBearerOn400 = true,
            )
            val list = dto.subjects ?: throw ApiException.Parse(IllegalArgumentException("subjects missing"))
            AppLog.i(AppLog.SUBJECTS, "subjects ok n=${list.size}")
            emit(list.map { it.toDomain() })
        } catch (e: Exception) {
            AppLog.e(AppLog.SUBJECTS, "subjects failed", e)
            throw e
        }
    }

    override fun detailSections(subjectEnum: String, routeName: String?): Flow<List<DetailSection>> = flow {
        val kind = detailKind(subjectEnum, routeName)
        AppLog.d(AppLog.SUBJECTS, "detailSections $subjectEnum kind=$kind route=$routeName")
        val sections = try {
            when (kind) {
                DetailKind.PROFESSION -> {
                    val dto: ProfessionDetailDto = client.getDecoded(ApiEndpoints.SUBJECT_DETAIL, AppLog.SUBJECTS, "detail-profession") {
                        parameter("subjectEnum", subjectEnum)
                    }
                    mapProfessionModules(dto.modules)
                }
                DetailKind.PYTHON -> {
                    val dto: PythonDetailDto = client.getDecoded(ApiEndpoints.PYTHON_DETAIL, AppLog.SUBJECTS, "detail-python")
                    mapProfessionModules(dto.scheduleData?.modules ?: emptyList())
                }
                DetailKind.SCHOOL -> {
                    val dto: SchoolSubjectDto = client.getDecoded(ApiEndpoints.SCHOOL_SUBJECT, AppLog.SUBJECTS, "detail-school") {
                        parameter("subjectEnum", normalizeSubjectCode(subjectEnum))
                    }
                    val now = client.studyClock().today().toString()
                    mapSchoolModules(dto.schedule?.open ?: emptyList(), now)
                }
                DetailKind.ENGLISH, DetailKind.ENGLISH_IN_PROFESSION -> {
                    val dto: EnglishDto = client.getDecoded(ApiEndpoints.ENGLISH_DETAIL, AppLog.SUBJECTS, "detail-english") {
                        if (kind == DetailKind.ENGLISH_IN_PROFESSION) parameter("subject", subjectEnum)
                    }
                    val now = client.studyClock().today().toString()
                    val current = mapSchoolModules(dto.schedule?.open ?: emptyList(), now)
                    val previous = mapSchoolModules(dto.previousSemesterSchedule?.open ?: emptyList(), now)
                        .map { it.copy(title = "Прошлый семестр · ${it.title}") }
                    current + previous
                }
                DetailKind.MATH -> {
                    val dto: MathDetailDto = client.getDecoded(ApiEndpoints.MATH_DETAIL, AppLog.SUBJECTS, "detail-math")
                    val webs = DetailSection(
                        "Вебинары",
                        dto.webinars.map {
                            DetailItem(it.title, "", firstNonBlank(it.taskUrl, it.recordUrl) ?: "")
                        },
                    )
                    val days = (dto.pinnedEventDays + dto.eventDays)
                        .filter { it.events.isNotEmpty() }
                        .map { d ->
                            DetailSection(
                                d.date,
                                d.events.map { ev ->
                                    val url = firstNonBlank(ev.taskUrl, ev.url)
                                        ?: ev.id?.takeIf { UUID_REGEX.matches(it) && ev.kind != "webinar" }
                                            ?.let { "/code/test/$it" }
                                        ?: ""
                                    DetailItem(ev.title, lessonStatus(ev.status, ev.score), url)
                                },
                            )
                        }
                    listOf(webs) + days
                }
            }
        } catch (e: Exception) {
            AppLog.e(AppLog.SUBJECTS, "detailSections failed", e)
            throw e
        }
        val debts = sections.flatMap { it.items }.filter { it.isDebt }
        val rest = sections.map { it.copy(items = it.items.filterNot { s -> s.isDebt }) }
            .filter { it.items.isNotEmpty() }
        val ordered = if (debts.isEmpty()) rest else listOf(DetailSection("Долги · ${debts.size}", debts)) + rest
        AppLog.i(AppLog.SUBJECTS, "detailSections ok n=${ordered.size} debts=${debts.size}")
        emit(ordered)
    }

    private fun mapProfessionModules(modules: List<ProfessionModuleDto>): List<DetailSection> =
        modules.map { m ->
            DetailSection(
                m.moduleTitle,
                m.lives.map {
                    DetailItem(it.title, "", firstNonBlank(it.recordingUrl, it.trackingJoinUrl, it.joinUrl) ?: "")
                } + m.lessons.map {
                    DetailItem(
                        firstNonBlank(it.streamLessonTitle, it.title) ?: "",
                        listOfNotNull(it.completeness?.let { c -> "$c%" }, "долг".takeIf { _ -> it.homework?.isDebt == true }).joinToString(" · "),
                        firstNonBlank(it.homework?.homeWorkUrl, it.homework?.url, it.streamLessonLink, it.launchUrl) ?: "",
                        it.homework?.isDebt == true,
                    )
                },
            )
        }

    private fun mapSchoolModules(modules: List<SchoolModuleDto>, now: String): List<DetailSection> =
        modules.map { m ->
            DetailSection(
                m.title,
                m.lessons.map {
                    val url = firstNonBlank(
                        it.taskUrl,
                        it.homework?.homeWorkUrl,
                        it.homework?.taskUrl,
                        it.homework?.url,
                        it.practice?.taskUrl,
                        it.practice?.url,
                        it.attempts?.history?.lastOrNull()?.detailUrl,
                        it.recordUrl,
                    ) ?: ""
                    DetailItem(
                        it.title,
                        lessonStatus(it.status, it.score),
                        url,
                        isSchoolLessonDebt(it, now),
                    )
                },
            )
        }

    private companion object {
        val UUID_REGEX = Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")
    }
}

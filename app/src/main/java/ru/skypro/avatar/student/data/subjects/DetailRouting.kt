package ru.skypro.avatar.student.data.subjects

import ru.skypro.avatar.student.core.network.dto.SchoolLessonDto
import ru.skypro.avatar.student.data.schedule.firstNonBlank

enum class DetailKind { PROFESSION, PYTHON, SCHOOL, ENGLISH, ENGLISH_IN_PROFESSION, MATH }

private val SCHOOL_CODES = setOf(
    "russian", "geography", "physics", "chemistry", "biology", "basics_of_security",
    "homeschool", "history", "literature", "social_studies", "informatics",
)

fun normalizeSubjectCode(code: String): String =
    if (code == "homeschool") "basics_of_security" else code

fun detailKind(code: String, routeName: String? = null): DetailKind {
    when (routeName?.trim()) {
        "college_student_cabinet.get_student_english_schedule_v3" -> return DetailKind.ENGLISH
        "college_student_cabinet.get_student_english_in_profession_schedule" -> return DetailKind.ENGLISH_IN_PROFESSION
        "college_student_cabinet.get_student_math_schedule" -> return DetailKind.MATH
        "college_student_cabinet.get_student_python_schedule" -> return DetailKind.PYTHON
        "college_student_cabinet.get_student_school_subject_schedule" -> return DetailKind.SCHOOL
        "college_student_cabinet.get_professions_schedule" -> return DetailKind.PROFESSION
    }
    return when (code) {
        "english" -> DetailKind.ENGLISH
        "english_in_profession" -> DetailKind.ENGLISH_IN_PROFESSION
        "math" -> DetailKind.MATH
        "python" -> DetailKind.PYTHON
        in SCHOOL_CODES -> DetailKind.SCHOOL
        else -> DetailKind.PROFESSION
    }
}

fun lessonStatus(status: String?, score: Double?): String {
    val base = when (status) {
        "completed" -> "Пройдено"
        "in_progress", "opened" -> "В процессе"
        "failed" -> "Не сдан"
        null -> ""
        else -> status
    }
    return listOf(base, score?.let { "Балл $it" }).filter { !it.isNullOrEmpty() }.joinToString(" · ")
}

fun isLessonDebt(
    type: String?,
    title: String?,
    status: String?,
    passed: Boolean?,
    completedAt: String?,
    attended: Boolean?,
    watchedRecordCredited: Boolean?,
    deadlineAt: String?,
    nowIso: String,
): Boolean {
    if (type == "webinar") return false
    if ((title ?: "").contains("диагностическ", ignoreCase = true)) return false
    if (status == "completed" || status == "passed" || passed == true) return false
    if (type == "webinar" && (attended == true || watchedRecordCredited == true)) return false
    // Пустая completedAt — завершения нет; непустая, но нераспознанная — статус неизвестен, долг не утверждаем.
    if (!completedAt.isNullOrBlank()) return false
    // Долг только при распознанных датах: пустой или неверный дедлайн не превращается в факт долга.
    val deadline = isoDate(deadlineAt) ?: return false
    val now = isoDate(nowIso) ?: return false
    return deadline < now
}

fun isSchoolLessonDebt(lesson: SchoolLessonDto, nowIso: String): Boolean {
    if (lesson.type == "webinar") return false
    if (lesson.title.contains("диагностическ", ignoreCase = true)) return false
    val hwStatus = lesson.homework?.status?.lowercase()
    val prStatus = lesson.practice?.status?.lowercase()
    if (lesson.status == "completed" || lesson.status == "passed" || lesson.passed == true) return false
    if (lesson.homework?.isHomeworkCompleted == true || hwStatus in setOf("completed", "passed")) return false
    if (prStatus in setOf("completed", "passed")) return false
    if (!lesson.completedAt.isNullOrBlank()) return false
    val available = isoDate(firstNonBlank(lesson.availableAt, lesson.availableFrom))
    val now = isoDate(nowIso)
    if (available != null && now != null && available > now) return false
    lesson.homework?.isDebt?.let { return it }
    val deadline = firstNonBlank(lesson.deadlineAt, lesson.homework?.homeworkDeadline, lesson.practice?.deadlineAt)
    return isLessonDebt(
        lesson.type, lesson.title, lesson.status, lesson.passed, lesson.completedAt,
        lesson.attended, lesson.watchedRecordCredited, deadline, nowIso,
    )
}

private fun isoDate(value: String?): java.time.LocalDate? =
    value?.trim()?.takeIf { it.length >= 10 }?.let { runCatching { java.time.LocalDate.parse(it.take(10)) }.getOrNull() }

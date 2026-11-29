package ru.skypro.avatar.student.core.network.dto

import kotlinx.serialization.Serializable

@Serializable
data class SchoolHomeworkDto(
    val has: Boolean? = null,
    val completeness: Int? = null,
    val taskId: Long? = null,
    val title: String? = null,
    val score: Double? = null,
    val taskUrl: String? = null,
    val homeWorkUrl: String? = null,
    val url: String? = null,
    val homeworkDeadline: String? = null,
    val isHomeworkCompleted: Boolean? = null,
    val status: String? = null,
    val isDebt: Boolean? = null,
)

@Serializable
data class SchoolPracticeDto(
    val status: String? = null,
    val actualPercent: Double? = null,
    val deadlineAt: String? = null,
    val taskUrl: String? = null,
    val url: String? = null,
)

@Serializable
data class SchoolAttemptHistoryDto(
    val date: String? = null,
    val score: Double? = null,
    val room_hash: String? = null,
    val detailUrl: String? = null,
)

@Serializable
data class SchoolAttemptsDto(
    val total: Int? = null,
    val completed: Int? = null,
    val remainingAttempts: Int? = null,
    val history: List<SchoolAttemptHistoryDto> = emptyList(),
)

@Serializable
data class SchoolLessonDto(
    val title: String = "",
    val type: String = "",
    val status: String? = null,
    val score: Double? = null,
    val completeness: Int? = null,
    val taskUrl: String? = null,
    val recordUrl: String? = null,
    val availableAt: String? = null,
    val availableFrom: String? = null,
    val deadlineAt: String? = null,
    val closedAt: String? = null,
    val completedAt: String? = null,
    val passed: Boolean? = null,
    val attended: Boolean? = null,
    val watchedRecordCredited: Boolean? = null,
    val joinedAt: String? = null,
    val streamTaskId: Long? = null,
    val taskId: Long? = null,
    val homework: SchoolHomeworkDto? = null,
    val practice: SchoolPracticeDto? = null,
    val attempts: SchoolAttemptsDto? = null,
)

@Serializable
data class SchoolModuleDto(
    val title: String = "",
    val lessons: List<SchoolLessonDto> = emptyList(),
)

@Serializable
data class SchoolScheduleDto(
    val open: List<SchoolModuleDto> = emptyList(),
    val hidden: List<SchoolModuleDto> = emptyList(),
)

@Serializable
data class SchoolSubjectDto(
    val schedule: SchoolScheduleDto? = null,
)

@Serializable
data class EnglishNextDto(
    val title: String = "",
    val taskUrl: String? = null,
)

@Serializable
data class EnglishDto(
    val schedule: SchoolScheduleDto? = null,
    val previousSemesterSchedule: SchoolScheduleDto? = null,
    val nextLesson: EnglishNextDto? = null,
)

@Serializable
data class MathWebinarDto(
    val title: String = "",
    val date: String? = null,
    val availableAt: String? = null,
    val deadlineAt: String? = null,
    val closedAt: String? = null,
    val teacherName: String? = null,
    val taskUrl: String? = null,
    val recordUrl: String? = null,
)

@Serializable
data class MathEventDto(
    val id: String? = null,
    val title: String = "",
    val kind: String? = null,
    val type: String? = null,
    val status: String? = null,
    val startedAt: String? = null,
    val taskUrl: String? = null,
    val url: String? = null,
    val score: Double? = null,
)

@Serializable
data class MathDayDto(
    val date: String = "",
    val isPinned: Boolean = false,
    val isImportantDay: Boolean = false,
    val isPast: Boolean = false,
    val events: List<MathEventDto> = emptyList(),
)

@Serializable
data class MathDetailDto(
    val webinars: List<MathWebinarDto> = emptyList(),
    val eventDays: List<MathDayDto> = emptyList(),
    val pinnedEventDays: List<MathDayDto> = emptyList(),
)

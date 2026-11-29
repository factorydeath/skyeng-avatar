package ru.skypro.avatar.student.core.network.dto

import kotlinx.serialization.Serializable

@Serializable
data class PeriodDto(val start: String = "", val end: String = "")

@Serializable
data class LunchDto(val start: String = "", val end: String = "")

@Serializable
data class SubjectPageDto(
    val routeName: String = "",
    val subjectCode: String = "",
)

@Serializable
data class SlotActionDto(
    val kind: String = "",
    val title: String = "",
    val url: String? = null,
    val locked: Boolean = false,
    val openTarget: DebtOpenTargetDto? = null,
)

@Serializable
data class SlotWebinarDto(
    val joinUrl: String? = null,
    val recordingUrl: String? = null,
)

@Serializable
data class SlotTestDto(
    val joinUrl: String? = null,
    val resultsUrl: String? = null,
    val phase: String? = null,
)

@Serializable
data class SlotBindingDto(
    val source: String = "",
    val url: String? = null,
)

@Serializable
data class SlotExpectedDto(val title: String? = null)

@Serializable
data class SlotContextDto(
    val state: String? = null,
    val debtsCount: Int = 0,
    val expectedLesson: SlotExpectedDto? = null,
    val actions: List<SlotActionDto> = emptyList(),
    val webinar: SlotWebinarDto? = null,
    val test: SlotTestDto? = null,
)

@Serializable
data class SlotDto(
    val slotId: Long = 0L,
    val activityType: String = "",
    val subject: String? = null,
    val title: String? = null,
    val ownTitle: String? = null,
    val startsAt: String = "",
    val endsAt: String = "",
    val subjectPage: SubjectPageDto? = null,
    val context: SlotContextDto? = null,
    val bindings: List<SlotBindingDto> = emptyList(),
)

@Serializable
data class DayDto(
    val date: String = "",
    /** null — поле отсутствует или null: данные дня неизвестны (это не «занятий нет»). */
    val slots: List<SlotDto>? = null,
)

@Serializable
data class WeekScheduleDto(
    val timezone: String = "",
    val period: PeriodDto? = null,
    val lunch: LunchDto? = null,
    /** null — поле отсутствует или null: неделя не получена (в отличие от валидного []). */
    val days: List<DayDto>? = null,
)

@Serializable
data class DayScheduleDto(
    val enrolled: Boolean = false,
    val date: String = "",
    val timezone: String = "",
    val period: PeriodDto? = null,
    val lunch: LunchDto? = null,
    /** null — поле отсутствует или null: день не получен (в отличие от валидного []). */
    val slots: List<SlotDto>? = null,
)

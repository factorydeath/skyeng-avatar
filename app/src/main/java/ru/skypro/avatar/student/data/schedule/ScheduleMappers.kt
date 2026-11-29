package ru.skypro.avatar.student.data.schedule

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import ru.skypro.avatar.student.core.network.ApiException
import ru.skypro.avatar.student.core.network.dto.DayScheduleDto
import ru.skypro.avatar.student.core.network.dto.SlotActionDto
import ru.skypro.avatar.student.core.network.dto.SlotDto
import ru.skypro.avatar.student.core.network.dto.WeekScheduleDto
import ru.skypro.avatar.student.domain.schedule.DaySchedule
import ru.skypro.avatar.student.domain.schedule.Slot
import ru.skypro.avatar.student.domain.schedule.SlotAction
import ru.skypro.avatar.student.domain.schedule.SlotStatus
import ru.skypro.avatar.student.domain.schedule.WeekSchedule

fun SlotDto.toDomain(timeZone: String = ""): Slot {
    val ctx = context
    val actions = mutableListOf<SlotAction>()
    ctx?.actions?.forEach { a ->
        if (!a.locked) {
            resolveActionUrl(a)?.let {
                val testId = if (a.kind == "test-prep" || it.contains("/student/test-preparation/")) TEST_ID.find(it)?.value else null
                actions += SlotAction(a.title, it, a.kind.startsWith("debt"), testId)
            }
        }
    }
    ctx?.webinar?.recordingUrl?.takeIf { it.isNotBlank() }?.let {
        actions += SlotAction("Запись", it)
    }
    ctx?.webinar?.joinUrl?.takeIf { it.isNotBlank() && actions.none { a -> a.title == "Запись" } }?.let {
        actions += SlotAction("Подключиться", it)
    }
    ctx?.test?.joinUrl?.takeIf { it.isNotBlank() }?.let {
        actions += SlotAction("Пройти тест", it)
    } ?: ctx?.test?.resultsUrl?.takeIf { it.isNotBlank() }?.let {
        actions += SlotAction("Результаты", it)
    }
    if (actions.isEmpty()) {
        bindings.firstOrNull { it.source == "url" && !it.url.isNullOrBlank() }?.url?.trim()?.let {
            actions += SlotAction("Открыть", it)
        }
    }
    val (status, text) = when (ctx?.state) {
        "all-done" -> SlotStatus.DONE to "Пройдено"
        "has-actions" -> SlotStatus.DEBTS to "Долги ${ctx.debtsCount}"
        "not-open-yet" -> SlotStatus.SOON to "Скоро"
        "custom" -> SlotStatus.CUSTOM to (ctx.actions.firstOrNull()?.title ?: "")
        "mobile-app" -> SlotStatus.MOBILE to "В приложении"
        else -> SlotStatus.NONE to ""
    }
    return Slot(
        id = slotId,
        activity = activityType,
        subjectCode = subject ?: "",
        title = firstNonBlank(title, ownTitle) ?: "",
        startsAtIso = startsAt,
        endsAtIso = endsAt,
        status = status,
        statusText = text,
        actions = actions,
        timeZone = timeZone,
    )
}

private val TEST_ID = Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")

private fun resolveActionUrl(a: SlotActionDto): String? {
    firstNonBlank(a.openTarget?.url, a.url)?.let { return it }
    val target = a.openTarget ?: return null
    return when (target.type) {
        "code-test" -> target.testId?.takeIf { it.isNotBlank() }?.let { "https://avatar.skyeng.ru/code/test/$it" }
        "code-task" -> target.taskId?.takeIf { it.isNotBlank() }?.let { "https://avatar.skyeng.ru/code/task/$it" }
        else -> null
    }
}

/** Первое непустое значение из уже поддерживаемых полей; схемы и адреса здесь не расширяются. */
internal fun firstNonBlank(vararg values: String?): String? = values.firstOrNull { !it.isNullOrBlank() }?.trim()

/** Момент начала слота для сортировки; null — время не распознано (такие слоты идут последними). */
internal fun slotStartInstant(iso: String, timeZone: String): Instant? {
    if (iso.isBlank()) return null
    runCatching { return OffsetDateTime.parse(iso).toInstant() }
    val zone = runCatching { ZoneId.of(timeZone) }.getOrNull() ?: return null
    return runCatching { LocalDateTime.parse(iso).atZone(zone).toInstant() }.getOrNull()
}

/** Хронологический порядок по фактическому моменту начала, а не по строке ISO с разными смещениями. */
fun List<Slot>.chronological(): List<Slot> = sortedWith(
    compareBy<Slot, Instant?>(nullsLast()) { slotStartInstant(it.startsAtIso, it.timeZone) },
)

internal fun isoDateOrNull(value: String): LocalDate? =
    if (value.length < 10) null else runCatching { LocalDate.parse(value.take(10)) }.getOrNull()

fun DayScheduleDto.toDomain(): DaySchedule {
    val list = slots ?: throw ApiException.Parse(IllegalArgumentException("day: slots missing"))
    return DaySchedule(date = date, slots = list.map { it.toDomain(timezone) }.chronological(), timeZone = timezone)
}

/**
 * Проверяет, что ответ относится к запрошенному дню. Если сервер явно прислал другую дату,
 * её занятия нельзя показывать как «сегодня». Пустая/нераспознанная дата не считается расхождением.
 */
fun DayScheduleDto.toDomainFor(requestedIso: String): DaySchedule {
    val requested = isoDateOrNull(requestedIso)
    val actual = isoDateOrNull(date)
    if (requested != null && actual != null && requested != actual) {
        throw ApiException.Parse(IllegalStateException("day: response date differs from request"))
    }
    return toDomain()
}

fun WeekScheduleDto.toDomain(): WeekSchedule {
    val list = days ?: throw ApiException.Parse(IllegalArgumentException("week: days missing"))
    val mapped = list
        .map {
            DaySchedule(
                date = it.date,
                slots = (it.slots ?: emptyList()).map { s -> s.toDomain(timezone) }.chronological(),
                timeZone = timezone,
                slotsKnown = it.slots != null,
            )
        }
        .sortedWith(compareBy(nullsLast()) { isoDateOrNull(it.date) })
    val withSaturday = run {
        val last = mapped.lastOrNull()?.date?.let(::isoDateOrNull)
        if (last != null && last.dayOfWeek == java.time.DayOfWeek.FRIDAY) {
            mapped + DaySchedule(last.plusDays(1).toString(), emptyList(), timezone)
        } else mapped
    }
    return WeekSchedule(
        timeZone = timezone,
        lunchLabel = listOfNotNull(lunch?.start, lunch?.end).filter { it.isNotBlank() }.joinToString("–"),
        days = withSaturday,
    )
}

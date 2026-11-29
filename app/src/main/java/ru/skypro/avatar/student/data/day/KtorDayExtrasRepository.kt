package ru.skypro.avatar.student.data.day

import io.ktor.client.HttpClient
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import ru.skypro.avatar.student.core.logging.AppLog
import ru.skypro.avatar.student.core.network.ApiEndpoints
import ru.skypro.avatar.student.core.network.ApiException
import ru.skypro.avatar.student.core.network.getDecoded
import ru.skypro.avatar.student.core.network.dto.BrsResponseDto
import ru.skypro.avatar.student.domain.day.BrsSubject
import ru.skypro.avatar.student.domain.day.BrsSummary
import ru.skypro.avatar.student.domain.day.BrsWeek

class KtorDayExtrasRepository(private val client: HttpClient) {
    fun rating(): Flow<BrsSummary?> = flow {
        AppLog.d(AppLog.DAY, "rating start")
        try {
            val dto: BrsResponseDto = client.getDecoded(
                ApiEndpoints.BRS_RATING,
                AppLog.DAY,
                "brs-rating",
                retryWithoutBearerOn400 = true,
            )
            emit(dto.toBrsSummary())
        } catch (e: ApiException.Parse) {
            // Если одно из полей пришло другого типа — не роняем блок баллов целиком
            AppLog.w(AppLog.DAY, "rating unexpected response, баллы недоступны", e)
            emit(null)
        } catch (e: Exception) {
            AppLog.e(AppLog.DAY, "rating failed", e)
            throw e
        }
    }
}

internal fun BrsResponseDto.toBrsSummary(): BrsSummary? {
    if (availability != null && availability != "available") return null
    val r = rating ?: return null
    // Часть полей может отсутствовать у разных типов студентов: это не «неожиданный ответ», а пустые значения.
    val total = r.currentTotal
    val disciplinary = r.disciplinary_points
    return BrsSummary(
        totalEarned = total?.earned ?: 0.0,
        totalPlanned = total?.planned ?: 0.0,
        totalAvailable = total?.available,
        percent = total?.percent,
        academicEarned = r.earned,
        academicPlanned = r.planned,
        disciplinaryCurrent = disciplinary?.current ?: 0,
        disciplinaryInitial = disciplinary?.initial ?: 0,
        contribution = r.contribution_points,
        weeks = r.weekly_points.sortedBy { it.week }.map { BrsWeek(it.week, it.earned, it.available) },
        subjects = r.tracks.map { BrsSubject(it.id, it.title, it.earned, it.available) },
    )
}

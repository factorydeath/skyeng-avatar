package ru.skypro.avatar.student.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import ru.skypro.avatar.student.core.logging.AppLog
import ru.skypro.avatar.student.core.network.dto.AcademicSummaryDto
import ru.skypro.avatar.student.core.network.dto.HelpfulLinksDto
import ru.skypro.avatar.student.core.network.dto.PersonalRouteDto
import ru.skypro.avatar.student.core.network.dto.QuestionnaireDto
import ru.skypro.avatar.student.data.day.KtorDayExtrasRepository
import ru.skypro.avatar.student.data.profile.KtorProfileRepository
import ru.skypro.avatar.student.domain.day.BrsSummary
import ru.skypro.avatar.student.ui.state.UiState
import ru.skypro.avatar.student.ui.state.httpCode

/**
 * Три независимых источника профиля. Ошибка одного не скрывает успешные остальные:
 * [summary] == null вместе с [summaryError] — сводка не получена (не нули);
 * [questionnaireError]/[linksError] — соответствующий блок недоступен.
 */
data class ProfileContent(
    val summary: AcademicSummaryDto? = null,
    val interests: List<String> = emptyList(),
    val favorites: List<String> = emptyList(),
    val goal: String? = null,
    val format: String? = null,
    val personalRouteUrl: String? = null,
    val personalRouteTitle: String? = null,
    val links: List<PersonalRouteDto> = emptyList(),
    val summaryError: String? = null,
    val questionnaireError: String? = null,
    val linksError: String? = null,
)

class ProfileViewModel(
    private val repo: KtorProfileRepository,
    private val dayExtras: KtorDayExtrasRepository,
) : ViewModel() {
    private val _summary = MutableStateFlow<UiState<ProfileContent>>(UiState.Loading)
    val summary: StateFlow<UiState<ProfileContent>> = _summary
    private val _brs = MutableStateFlow<UiState<BrsSummary?>>(UiState.Loading)
    val brs: StateFlow<UiState<BrsSummary?>> = _brs
    private var summaryJob: Job? = null
    private var brsJob: Job? = null

    fun load() {
        AppLog.d(AppLog.PROFILE, "vm load")
        _summary.value = UiState.Loading
        retryBrs()
        summaryJob?.cancel()
        summaryJob = viewModelScope.launch {
            val summary = async { attempt("summary") { repo.summary().first() } }
            val questionnaire = async { attempt("questionnaire") { repo.questionnaire().first() } }
            val links = async { attempt("links") { repo.helpfulLinks().first() } }
            val s = summary.await()
            val q = questionnaire.await()
            val l = links.await()
            currentCoroutineContext().ensureActive()
            _summary.value = profileState(s, q, l)
        }
    }

    private suspend fun <T> attempt(what: String, block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        AppLog.e(AppLog.PROFILE, "vm $what error", e)
        Result.failure(e)
    }

    fun retryBrs() {
        _brs.value = UiState.Loading
        brsJob?.cancel()
        brsJob = viewModelScope.launch { loadBrs() }
    }

    private suspend fun loadBrs() {
        try {
            dayExtras.rating().collect { currentCoroutineContext().ensureActive(); _brs.value = UiState.Content(it) }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            AppLog.e(AppLog.PROFILE, "vm brs error", e)
            _brs.value = UiState.Error("Не удалось загрузить баллы${httpCode(e)}")
        }
    }
}

internal fun profileState(
    summary: Result<AcademicSummaryDto>,
    questionnaire: Result<QuestionnaireDto>,
    links: Result<HelpfulLinksDto>,
): UiState<ProfileContent> {
    if (summary.isFailure && questionnaire.isFailure && links.isFailure) {
        return UiState.Error("Не удалось загрузить профиль${httpCode(summary.exceptionOrNull()!!)}")
    }
    val q = questionnaire.getOrNull()?.data
    val linksDto = links.getOrNull()
    val l = linksDto?.personalRoute
    val extraLinks = linksDto?.links.orEmpty().filter { it.url.isNotBlank() && it.url != l?.url }
    return UiState.Content(
        ProfileContent(
            summary = summary.getOrNull(),
            interests = q?.selectedInterests ?: emptyList(),
            favorites = q?.favoriteInterests ?: emptyList(),
            goal = q?.goal,
            format = q?.format,
            personalRouteUrl = l?.url,
            personalRouteTitle = l?.title?.takeIf { it.isNotBlank() },
            links = extraLinks,
            summaryError = summary.exceptionOrNull()?.let { "Сводка недоступна${httpCode(it)}" },
            questionnaireError = questionnaire.exceptionOrNull()?.let { "Интересы недоступны${httpCode(it)}" },
            linksError = links.exceptionOrNull()?.let { "Полезные ссылки недоступны${httpCode(it)}" },
        ),
    )
}

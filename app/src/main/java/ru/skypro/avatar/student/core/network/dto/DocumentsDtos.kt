package ru.skypro.avatar.student.core.network.dto

import kotlinx.serialization.Serializable

@Serializable
data class StudentDocumentDto(
    val id: Long = 0L,
    val type: String = "",
    val number: String = "",
    val status: String = "",
    val createdAt: String = "",
)

@Serializable
data class DocumentsResponseDto(
    val types: List<String> = emptyList(),
    /** null — поле отсутствует/null: список не получен (в отличие от валидного []). */
    val documents: List<StudentDocumentDto>? = null,
    val availableTypes: List<String> = emptyList(),
)

@Serializable
data class DocumentDownloadDto(val signedUrl: String = "")

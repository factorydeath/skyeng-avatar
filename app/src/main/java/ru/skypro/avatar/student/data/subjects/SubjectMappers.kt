package ru.skypro.avatar.student.data.subjects

import ru.skypro.avatar.student.core.network.dto.SubjectDto
import ru.skypro.avatar.student.domain.subjects.Subject

fun SubjectDto.toDomain(): Subject = Subject(
    code = subjectCode,
    lessonsDone = lessonProgress?.completed,
    lessonsTotal = lessonProgress?.total,
    debts = debts?.count,
    blocked = isBlocked,
    routeName = routeName,
)

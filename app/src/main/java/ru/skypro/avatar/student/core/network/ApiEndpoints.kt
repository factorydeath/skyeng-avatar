package ru.skypro.avatar.student.core.network

object ApiEndpoints {
    const val ID_BASE = "https://id.skyeng.ru"
    const val EDU_AVATAR_BASE = "https://edu-avatar.skyeng.ru"

    const val LOGIN_PAGE = "$ID_BASE/login?redirect=https%3A%2F%2Favatar.skyeng.ru%2F"
    const val LOGIN_SUBMIT = "$ID_BASE/frame/login-submit"
    const val AUTH_JWT = "$ID_BASE/user-api/v1/auth/jwt"
    const val AUTH_SESSION = "$ID_BASE/user-api/v3/session"

    const val CABINET = "$EDU_AVATAR_BASE/api/v1/college-student-cabinet"
    const val CABINET_V2 = "$EDU_AVATAR_BASE/api/v2/college-student-cabinet"
    const val CABINET_V3 = "$EDU_AVATAR_BASE/api/v3/college-student-cabinet"

    const val STUDENT_CONFIG = "$CABINET/student-config"
    const val TIMETABLE_WEEKLY = "$CABINET/timetable/weekly"
    const val TIMETABLE_DAY = "$CABINET/timetable/day"
    const val SUBJECTS = "$CABINET/student-account/subjects"
    const val SUBJECT_DETAIL = "$CABINET/single-student-account/profession"
    const val PYTHON_DETAIL = "$CABINET/single-student-account/python"
    const val SCHOOL_SUBJECT = "$CABINET_V2/single-student-account/school-subject"
    const val ENGLISH_DETAIL = "$CABINET_V3/single-student-account/english"
    const val MATH_DETAIL = "$CABINET/single-student-account/math"
    const val CODE = "$EDU_AVATAR_BASE/api/v1/code"
    const val TEST_PREPARATION = "$CABINET/test-preparation"
    const val TEST_LINK = "$CABINET/test-link"
    const val START_LESSON = "$CABINET/start-lesson"
    const val CREATE_SELF_STUDY_ROOM = "$CABINET/create-personal-self-study-room"
    const val BRS_RATING = "$CABINET/brs-rating"
    const val DOCUMENTS = "$CABINET/student-account/documents"
    const val QUESTIONNAIRE = "$CABINET/student-account/profile-questionnaire"
    const val ACADEMIC_SUMMARY = "$CABINET/student-account/academic-summary"
    const val HELPFUL_LINKS = "$CABINET/student-account/helpful-links"
    const val DEBTS = "$CABINET/student-account/debts"
    const val PERFORMANCE = "$CABINET/student-account/performance"
    const val PAYMENT_STATUS = "$CABINET/student-account/payment-status"
    const val EXTERNAL_SETTINGS = "https://student.skyeng.ru/profile"
    const val AI_HELPER_WS = "wss://edu-avatar-speech-recognition-proxy.skyeng.ru/ws/math-helper"
    const val CONTENT_IMAGE = "https://content.vimbox.skyeng.ru/cms/api/image"

    fun absolute(url: String): String = when {
        url.startsWith("http") -> url
        url.startsWith("//") -> "https:$url"
        else -> "$EDU_AVATAR_BASE/${url.trimStart('/')}"
    }
}

package com.classeviva.wear

import androidx.compose.runtime.Immutable
import com.google.gson.annotations.SerializedName

data class LoginRequest(
    val ident: String? = null,
    val pass: String,
    val uid: String
)

@Immutable
data class AccountChoice(
    val uid: String? = null,
    val name: String? = null,
    val ident: String? = null,
    val school: String? = null
)

data class LoginResponse(
    val ident: String? = null,
    val firstName: String? = null,
    val lastName: String? = null,
    val token: String? = null,
    val release: String? = null,
    val expire: String? = null,
    val error: String? = null,
    val message: String? = null,
    val choices: List<AccountChoice>? = null
)

data class GradesResponse(
    val grades: List<GradeItem> = emptyList()
)

@Immutable
data class GradeItem(
    val evtId: Long? = null,
    val subjectDesc: String? = null,
    val evtDate: String? = null,
    val decimalValue: Double? = null,
    val displayValue: String? = null,
    val notesForFamily: String? = null,
    val color: String? = null,
    val canceled: Boolean = false,
    val periodPos: Int? = null,
    val periodDesc: String? = null,
    val componentDesc: String? = null,
    val weightFactor: Double? = null
)

data class AgendaResponse(
    val agenda: List<AgendaItem> = emptyList()
)

@Immutable
data class AgendaItem(
    val evtId: Long? = null,
    val evtCode: String? = null,
    val evtDatetimeBegin: String? = null,
    val evtDatetimeEnd: String? = null,
    @SerializedName("isFullDay")
    val isFullDay: Boolean = false,
    val notes: String? = null,
    val authorName: String? = null,
    val subjectDesc: String? = null
)

data class LessonsResponse(
    val lessons: List<LessonItem> = emptyList()
)

@Immutable
data class LessonItem(
    val evtId: Long? = null,
    val evtDate: String? = null,
    val evtHPos: Int? = null,
    val evtDuration: Int? = null,
    val subjectDesc: String? = null,
    val lessonType: String? = null,
    val lessonArg: String? = null,
    val authorName: String? = null
)

@Immutable
data class SubjectAverage(
    val subject: String,
    val average: Double,
    val count: Int
)

data class CachedDashboard(
    val grades: List<GradeItem> = emptyList(),
    val agenda: List<AgendaItem> = emptyList(),
    val lessons: List<LessonItem> = emptyList(),
    val updatedAtEpochMs: Long = 0L
)

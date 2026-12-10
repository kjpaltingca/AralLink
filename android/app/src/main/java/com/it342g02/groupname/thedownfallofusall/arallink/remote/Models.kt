package com.it342g02.groupname.thedownfallofusall.arallink.remote

import kotlinx.serialization.Serializable

// These classes mirror the JSON sent by the website's student API (server/learning-api.mjs),
// so the app and the website read and write the same database.

@Serializable
data class StudentDto(val id: Int, val name: String, val grade: Int = 1)

@Serializable
data class ClassroomDto(val id: Int, val name: String)

@Serializable
data class SessionDto(val student: StudentDto, val classroom: ClassroomDto)

@Serializable
data class LoginRequest(val joinCode: String, val name: String, val pin: String)

@Serializable
data class LessonDto(
    val id: String,
    val title: String,
    val topic: String,
    val guide: String,
    val question: String,
    val choices: List<Int>,
    val progress: Int = 0,
)

@Serializable
data class LessonsResponse(val lessons: List<LessonDto>)

@Serializable
data class BadgeDto(val id: String, val awardedAt: Long = 0)

@Serializable
data class ProgressDto(
    val sessions: Int = 0,
    val correct: Int = 0,
    val questions: Int = 0,
    val accuracy: Int = 0,
    val lessonsCompleted: Int = 0,
    val badges: List<BadgeDto> = emptyList(),
    val stars: Int = 0,
)

@Serializable
data class PracticeRequest(val activityId: String, val answers: List<Int>)

@Serializable
data class ExplanationDto(
    val expression: String,
    val selectedAnswer: Int,
    val answer: Int? = null,
    val correct: Boolean,
    val explanation: String = "",
)

@Serializable
data class PracticeResponse(
    val correctCount: Int,
    val questionCount: Int,
    val explanations: List<ExplanationDto>,
)

@Serializable
data class ErrorBody(val error: String? = null)

@Serializable
data class OkBody(val ok: Boolean = true)

package com.hbh.domain

import kotlinx.serialization.Serializable

/** Contrats échangés entre l'application et le serveur. Le serveur compile ce même fichier. */
object Api {
    @Serializable data class Register(val email: String, val password: String, val name: String)
    @Serializable data class Login(val email: String, val password: String)
    @Serializable data class Refresh(val refreshToken: String)
    @Serializable data class Session(val accessToken: String, val refreshToken: String, val userId: String, val role: String, val plan: String)
    @Serializable data class Forgot(val email: String)
    @Serializable data class Reset(val token: String, val password: String)
    @Serializable data class DeleteAccount(val password: String)
    @Serializable data class Error(val code: String, val message: String)

    @Serializable data class Card(val wordId: String, val ease: Double, val intervalDays: Int, val repetitions: Int, val lapses: Int, val dueAt: Long, val updatedAt: Long)
    @Serializable data class SyncRequest(val cursor: Long, val events: List<LearningEvent>, val cards: List<Card>, val profile: LearnerProfile? = null)
    @Serializable data class SyncResponse(val cursor: Long, val events: List<LearningEvent>, val cards: List<Card>, val profile: LearnerProfile? = null, val more: Boolean = false)

    /** Leçons et mots modifiés par la rédaction depuis la révision demandée. */
    @Serializable data class ContentUpdate(val revision: Long, val lessons: List<Lesson>, val vocabulary: List<VocabularyItem>)

    @Serializable data class AiStatus(val available: Boolean, val pronunciation: Boolean, val remainingToday: Int, val plan: String)
    @Serializable data class ChatMessage(val fromLearner: Boolean, val text: String)
    @Serializable data class TutorRequest(val bilingual: Boolean, val level: Cefr, val messages: List<ChatMessage>, val weaknesses: List<String> = emptyList())
    @Serializable data class ReplyRequest(val scenarioId: String, val level: Cefr, val accent: String, val messages: List<ChatMessage>)
    @Serializable data class Reply(val text: String)
    @Serializable data class Correction(val original: String, val corrected: String, val explanation: String, val category: String, val certain: Boolean)
    @Serializable data class Evaluation(
        val summary: String, val fluency: Int, val coherence: Int, val vocabulary: Int, val grammar: Int, val estimatedLevel: String,
        val corrections: List<Correction>, val betterPhrasings: List<String>, val recommendedExpressions: List<String>, val exercises: List<String>,
    )
    @Serializable data class WritingRequest(val text: String, val documentType: String, val tone: String, val level: Cefr)
    @Serializable data class WritingFeedback(
        val correctedText: String, val summary: String, val grammar: Int, val vocabulary: Int, val structure: Int, val clarity: Int, val tone: Int,
        val estimatedLevel: String, val corrections: List<Correction>,
    )

    @Serializable data class CertificateRequest(val path: String, val holder: String)
    @Serializable data class Certificate(val number: String, val path: String, val title: String, val level: String, val holder: String, val issuedAt: Long, val verifyUrl: String)
}

@Serializable
data class LearnerProfile(
    val name: String = "", val ageRange: String = "", val occupation: String = "", val education: String = "",
    val objectives: List<String> = emptyList(), val difficulties: List<String> = emptyList(), val interests: List<String> = emptyList(),
    val minutesPerDay: Int = 30, val newWordsPerDay: Int = 10, val accent: String = "GB", val declaredLevel: Cefr? = null,
    val placement: PlacementReport? = null, val updatedAt: Long = 0,
) {
    val level: Cefr get() = placement?.level ?: declaredLevel ?: Cefr.A1
}

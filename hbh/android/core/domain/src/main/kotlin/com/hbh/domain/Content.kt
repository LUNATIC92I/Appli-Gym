package com.hbh.domain

import kotlinx.serialization.Serializable

enum class Cefr(val label: String) {
    A1("Débutant"), A2("Élémentaire"), B1("Intermédiaire"), B2("Intermédiaire supérieur"), C1("Avancé"), C2("Maîtrise");

    companion object { fun of(i: Int) = entries[i.coerceIn(0, entries.lastIndex)] }
}

enum class Skill { GRAMMAR, VOCABULARY, READING, LISTENING, CONSTRUCTION, WRITING, SPEAKING }

enum class ExerciseKind { MCQ, LISTEN, GAP, FIX, TRANSLATE, ORDER, SPEAK }

@Serializable
data class Exercise(
    val id: String,
    val kind: ExerciseKind,
    val skill: Skill,
    val prompt: String,
    val options: List<String> = emptyList(),
    val answers: List<String>,
    val explanation: String = "",
    val audio: String? = null,
    val passage: String? = null,
)

@Serializable data class Example(val en: String, val fr: String)

@Serializable data class WordRef(val word: String, val ipa: String, val fr: String)

@Serializable
data class Lesson(
    val id: String, val level: Cefr, val order: Int, val title: String, val titleFr: String, val goal: String,
    val explanationFr: String, val explanationEn: String, val pronunciation: String,
    val examples: List<Example>, val words: List<WordRef>, val exercises: List<Exercise>,
)

@Serializable
data class VocabularyItem(
    val id: String, val domain: String, val word: String, val ipa: String, val fr: String, val level: Cefr,
    val definition: String, val synonyms: List<String>, val antonyms: List<String>,
    val example: String, val exampleFr: String, val collocations: List<String>, val register: String,
)

@Serializable data class PlacementItem(val level: Cefr, val exercise: Exercise)

@Serializable data class Turn(val speaker: String, val text: String)

@Serializable
data class ListeningUnit(
    val id: String, val context: String, val level: Cefr, val accent: String, val title: String,
    val turns: List<Turn>, val exercises: List<Exercise>,
)

@Serializable
data class ReadingUnit(
    val id: String, val kind: String, val level: Cefr, val title: String, val text: String,
    val glossary: List<WordRef>, val exercises: List<Exercise>, val summaryPrompt: String, val summaryModel: String,
)

@Serializable
data class GrammarTopic(val title: String, val level: Cefr, val use: String, val form: String, val example: String, val pitfall: String)

@Serializable
data class Scenario(
    val id: String, val category: String, val title: String, val level: Cefr, val role: String,
    val personality: String, val goal: String, val opening: String, val expressions: List<String>,
)

@Serializable data class InterviewQuestion(val type: String, val question: String, val looksFor: String, val advice: String)

@Serializable data class DocumentTemplate(val title: String, val titleFr: String, val body: String)

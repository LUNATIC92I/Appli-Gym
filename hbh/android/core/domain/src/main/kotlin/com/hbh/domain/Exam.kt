package com.hbh.domain

enum class ExamStyle(val label: String, val focus: List<Skill>, val secondsPerItem: Int) {
    CEFR("Bilan CECR", listOf(Skill.GRAMMAR, Skill.VOCABULARY, Skill.READING, Skill.LISTENING), 60),
    ACADEMIC("Entraînement académique, inspiré de l'IELTS et du TOEFL", listOf(Skill.READING, Skill.LISTENING), 75),
    USE_OF_ENGLISH("Usage de la langue, inspiré des examens de Cambridge", listOf(Skill.GRAMMAR, Skill.VOCABULARY), 45),
}

object ExamBuilder {
    /** Tirage reproductible : chaque numéro de session donne un sujet différent, au niveau demandé. */
    fun build(style: ExamStyle, level: Cefr, lessons: List<Lesson>, listening: List<ListeningUnit>, reading: List<ReadingUnit>, session: Int): List<Exercise> {
        val rnd = kotlin.random.Random(session * 31L + level.ordinal * 7 + style.ordinal)
        val near = { l: Cefr -> kotlin.math.abs(l.ordinal - level.ordinal) <= 1 }
        val fromLessons = lessons.filter { it.level == level }.flatMap { it.exercises }
            .filter { it.kind in setOf(ExerciseKind.MCQ, ExerciseKind.GAP, ExerciseKind.FIX, ExerciseKind.LISTEN) && it.skill in style.focus }
        val fromReading = if (Skill.READING in style.focus) reading.filter { near(it.level) }.shuffled(rnd).take(2).flatMap { u -> u.exercises.map { it.copy(passage = u.text) } } else emptyList()
        val fromListening = if (Skill.LISTENING in style.focus) listening.filter { near(it.level) }.shuffled(rnd).take(2)
            .flatMap { u -> u.exercises.filter { it.kind == ExerciseKind.MCQ }.map { x -> x.copy(kind = ExerciseKind.LISTEN, audio = u.turns.joinToString(" ") { it.text }) } } else emptyList()
        return fromReading + fromListening + fromLessons.shuffled(rnd).take(if (style == ExamStyle.ACADEMIC) 4 else 14)
    }
}

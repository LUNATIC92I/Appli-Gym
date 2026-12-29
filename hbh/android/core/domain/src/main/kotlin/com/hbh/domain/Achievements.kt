package com.hbh.domain

enum class Badge { FIRST_WORDS, FIRST_CONVERSATION, SEVEN_DAYS, FIRST_PRESENTATION, B1_PATH, B2_PATH, ADVANCED_SPEAKER, COMMUNICATION_MASTER }

enum class CertificatePath(val title: String, val level: String) {
    BEGINNER("Beginner English", "A1"), ELEMENTARY("Elementary English", "A2"), INTERMEDIATE("Intermediate English", "B1"),
    UPPER_INTERMEDIATE("Upper Intermediate English", "B2"), ADVANCED("Advanced English", "C1"),
    PROFESSIONAL("Professional English", "B2"), BUSINESS("Business Communication", "B2"), CYBERSECURITY("Cybersecurity English", "B2"),
}

enum class RequirementKind { LESSONS, EXAM, SIMULATIONS, WORDS }

data class Requirement(val kind: RequirementKind, val arg: String, val current: Int, val target: Int) { val met get() = current >= target }

object Achievements {
    fun earned(events: List<LearningEvent>, retainedWords: Int, streak: Int, lessons: List<Lesson>): Set<Badge> = buildSet {
        val passed = Analytics.passedLessons(events)
        fun done(l: Cefr) = lessons.filter { it.level == l }.let { x -> x.isNotEmpty() && x.all { it.id in passed } }
        val talks = events.count { it.type == EventType.CONVERSATION }
        if (retainedWords >= 100) add(Badge.FIRST_WORDS)
        if (talks >= 1) add(Badge.FIRST_CONVERSATION)
        if (streak >= 7) add(Badge.SEVEN_DAYS)
        if (events.any { it.type == EventType.PRESENTATION }) add(Badge.FIRST_PRESENTATION)
        if (done(Cefr.B1)) add(Badge.B1_PATH)
        if (done(Cefr.B2)) add(Badge.B2_PATH)
        if (talks >= 20 && done(Cefr.C1)) add(Badge.ADVANCED_SPEAKER)
        if (done(Cefr.B2) && done(Cefr.C1) && events.count { it.type == EventType.WRITING } >= 10) add(Badge.COMMUNICATION_MASTER)
    }

    /** Conditions d'un certificat interne : des résultats mesurés, jamais le simple temps passé. */
    fun requirements(path: CertificatePath, events: List<LearningEvent>, lessons: List<Lesson>, retainedByDomain: Map<String, Int>): List<Requirement> {
        val passed = Analytics.passedLessons(events)
        fun level(l: Cefr) = lessons.filter { it.level == l }.let { x -> Requirement(RequirementKind.LESSONS, l.name, x.count { it.id in passed }, x.size) }
        fun exam(l: String) = Requirement(RequirementKind.EXAM, l, if (events.any { it.type == EventType.EXAM && it.ref == l && (it.score ?: 0.0) >= 0.7 }) 1 else 0, 1)
        fun talks(prefix: String, n: Int) = Requirement(RequirementKind.SIMULATIONS, prefix, events.count { it.type == EventType.CONVERSATION && it.topic == prefix }, n)
        fun words(d: String, n: Int) = Requirement(RequirementKind.WORDS, d, retainedByDomain[d] ?: 0, n)
        return when (path) {
            CertificatePath.BEGINNER -> listOf(level(Cefr.A1), exam("A1"))
            CertificatePath.ELEMENTARY -> listOf(level(Cefr.A2), exam("A2"))
            CertificatePath.INTERMEDIATE -> listOf(level(Cefr.B1), exam("B1"))
            CertificatePath.UPPER_INTERMEDIATE -> listOf(level(Cefr.B2), exam("B2"))
            CertificatePath.ADVANCED -> listOf(level(Cefr.C1), exam("C1"))
            CertificatePath.PROFESSIONAL -> listOf(level(Cefr.B1), level(Cefr.B2), talks("Professionnel", 5))
            CertificatePath.BUSINESS -> listOf(exam("B2"), words("Business", 8), talks("Professionnel", 5))
            CertificatePath.CYBERSECURITY -> listOf(exam("B2"), words("Cybersecurity", 8), talks("Cybersécurité", 3))
        }
    }
}

package app.klabs.permivia.engine

import kotlin.random.Random

/** What the person has done with one question. [owed] is how many right answers it still needs after a miss. */
data class Record(val owed: Int, val lastSeen: Int) {
    val isLearned get() = owed == 0
}

/** A question missed once must be answered right this many times before it leaves the missed list. */
const val RIGHT_AFTER_A_MISS = 2

/** Everything learned so far. [clock] counts answers and orders questions by when they were last seen. */
data class Progress(val records: Map<String, Record> = emptyMap(), val clock: Int = 0) {

    fun answered(id: String, right: Boolean): Progress {
        val before = records[id]
        val owed = when {
            !right -> RIGHT_AFTER_A_MISS
            before == null -> 0
            else -> (before.owed - 1).coerceAtLeast(0)
        }
        return Progress(records + (id to Record(owed, clock + 1)), clock + 1)
    }

    fun learned(questions: List<Question>) = questions.count { records[it.id]?.isLearned == true }

    fun missed(bank: QuestionBank): List<Question> =
        bank.questions.filter { q -> records[q.id]?.isLearned == false }.sortedBy { records.getValue(it.id).lastSeen }

    fun encode() = records.entries.joinToString(",") { (id, r) -> "$id:${r.owed}:${r.lastSeen}" }

    companion object {
        /** Skips entries it can't read, so one bad entry doesn't cost the rest. */
        fun decode(text: String): Progress {
            val records = text.split(",").mapNotNull { entry ->
                val parts = entry.split(":")
                val owed = parts.getOrNull(1)?.toIntOrNull()?.takeIf { it in 0..RIGHT_AFTER_A_MISS }
                val seen = parts.getOrNull(2)?.toIntOrNull()
                if (parts.size == 3 && owed != null && seen != null) parts[0] to Record(owed, seen) else null
            }.toMap()
            return Progress(records, records.values.maxOfOrNull { it.lastSeen } ?: 0)
        }
    }
}

/** Chooses the questions for each kind of set. */
class Picker(private val bank: QuestionBank, private val random: Random = Random.Default) {

    /** New questions first, then missed ones, then those seen longest ago. */
    fun practice(topic: Topic, progress: Progress, size: Int = SET_SIZE): Session {
        val pool = bank.of(topic).shuffled(random).sortedBy { q ->
            val r = progress.records[q.id]
            when {
                r == null -> 0
                !r.isLearned -> 1
                else -> 1 + r.lastSeen
            }
        }
        return Session.start(Mode.PRACTICE, topic, pool.take(size).shuffled(random), random)
    }

    /** Null when nothing is waiting to be fixed. */
    fun missed(progress: Progress, size: Int = SET_SIZE): Session? =
        progress.missed(bank).take(size).takeIf { it.isNotEmpty() }
            ?.let { Session.start(Mode.MISSED, null, it.shuffled(random), random) }

    /** Every topic takes part in proportion to its number of questions. */
    fun mock(size: Int): Session {
        val total = bank.questions.size
        val shares = Topic.entries.associateWith { bank.of(it).size * size / total }.toMutableMap()
        val byRemainder = Topic.entries.sortedByDescending { bank.of(it).size * size % total }
        repeat(size - shares.values.sum()) { i -> shares.merge(byRemainder[i], 1, Int::plus) }
        val chosen = shares.flatMap { (topic, n) -> bank.of(topic).shuffled(random).take(n) }
        return Session.start(Mode.MOCK, null, chosen.shuffled(random), random)
    }

    companion object {
        const val SET_SIZE = 10
        const val SHORT_MOCK = 36
        const val LONG_MOCK = 46
    }
}

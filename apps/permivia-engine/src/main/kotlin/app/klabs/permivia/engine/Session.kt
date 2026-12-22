package app.klabs.permivia.engine

import kotlin.random.Random

/** The state's pass mark: https://www.dmv.ca.gov/portal/driver-licenses-identification-cards/learners-permits/ */
const val PASS_PERCENT = 80

/** Right answers needed: 80 percent, rounded up. */
fun passMark(questions: Int): Int = (questions * PASS_PERCENT + 99) / 100

enum class Mode {
    /** Shows whether each answer is right, and why, at once. */
    PRACTICE,
    /** Practice with questions missed before. */
    MISSED,
    /** Shows nothing until the end. */
    MOCK,
}

/** One question as shown: [order] lists the answer numbers from top to bottom. */
data class Item(val questionId: String, val order: List<Int>, val chosen: Int? = null) {
    val isRight get() = chosen == 0
}

/**
 * A set of questions being answered. It never changes; each step returns a new one, and [encode]
 * keeps all of it, so closing the app at any point loses nothing.
 */
data class Session(val mode: Mode, val topic: Topic?, val items: List<Item>, val index: Int = 0) {
    init {
        require(items.isNotEmpty() && index in 0..items.size)
    }

    val isFinished get() = index == items.size
    val current: Item? get() = items.getOrNull(index)
    val right get() = items.count { it.isRight }
    val needed get() = passMark(items.size)
    val passed get() = right >= needed

    /** True once the current answer can no longer be changed and its explanation is showing. */
    val isRevealed get() = mode != Mode.MOCK && current?.chosen != null

    /** In practice the first choice counts. In a mock test the choice can change until [next]. */
    fun choose(answer: Int): Session {
        val item = current ?: return this
        if (isRevealed || answer !in item.order) return this
        return copy(items = items.toMutableList().also { it[index] = item.copy(chosen = answer) })
    }

    fun next(): Session = if (current?.chosen == null) this else copy(index = index + 1)

    fun encode(): String = listOf(
        mode.name, topic?.name ?: "-", index.toString(),
        items.joinToString(",") { "${it.questionId}:${it.order.joinToString("")}:${it.chosen ?: "-"}" },
    ).joinToString(";")

    companion object {
        fun start(mode: Mode, topic: Topic?, questions: List<Question>, random: Random): Session =
            Session(mode, topic, questions.map { Item(it.id, it.english.answers.indices.shuffled(random)) })

        /** Null when [text] is damaged. A question that this version no longer has is left out. */
        fun decode(text: String, bank: QuestionBank): Session? = runCatching {
            val (mode, topic, index, items) = text.split(";")
            val known = items.split(",").withIndex().filter { (_, item) -> bank[item.substringBefore(":")] != null }
            Session(
                Mode.valueOf(mode),
                topic.takeIf { it != "-" }?.let(Topic::valueOf),
                known.map { (_, item) ->
                    val (id, order, chosen) = item.split(":")
                    val answers = checkNotNull(bank[id]).english.answers.indices.toList()
                    val shown = order.map { it.digitToInt() }
                    check(shown.sorted() == answers)
                    Item(id, shown, chosen.takeIf { it != "-" }?.toInt()?.also { check(it in answers) })
                },
                // Questions left out before the current one move it up.
                known.count { it.index < index.toInt() },
            ).also { s -> check(s.items.take(s.index).all { it.chosen != null }) }
        }.getOrNull()
    }
}

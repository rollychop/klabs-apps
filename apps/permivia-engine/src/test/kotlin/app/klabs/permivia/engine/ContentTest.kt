package app.klabs.permivia.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Guards the question files. Whether an answer is true still needs a person and the source. */
class ContentTest {
    private val bank = QuestionBank.load()
    private val all = bank.questions.flatMap { q -> listOf("${q.id} en" to q.english, "${q.id} es" to q.spanish) }

    private fun none(message: String, bad: List<String>) = assertEquals(message, emptyList<String>(), bad)

    @Test fun `there are 250 questions, 60 of them on signs`() {
        assertEquals(250, bank.questions.size)
        assertEquals(60, bank.of(Topic.SIGNS).size)
    }

    @Test fun `ids and prompts are unique`() {
        none("ids", bank.questions.groupBy { it.id }.filter { it.value.size > 1 }.keys.toList())
        val prompts = bank.questions.groupBy { "${it.sign} ${it.english.prompt}" }.filter { it.value.size > 1 }
        none("prompts", prompts.keys.toList())
    }

    @Test fun `answers are filled in and differ`() =
        none("answers", all.filter { (_, w) -> w.answers.toSet().size != 3 || (w.answers + w.prompt + w.why).any(String::isBlank) }.map { it.first })

    @Test fun `text has no stray spaces`() = none(
        "spaces",
        all.filter { (_, w) -> (w.answers + w.prompt + w.why).any { it != it.trim() || "  " in it } }.map { it.first },
    )

    @Test fun `answers have no full stop and explanations do`() = none(
        "full stops",
        all.filter { (_, w) -> w.answers.any { it.endsWith(".") && !it.endsWith(".m.") } || !w.why.endsWith(".") }.map { it.first },
    )

    @Test fun `Spanish questions open and close their question marks`() = none(
        "question marks",
        bank.questions.filter { q -> q.spanish.prompt.count { it == '?' } != q.spanish.prompt.count { it == '¿' } }.map { it.id },
    )

    @Test fun `both languages use the same numbers`() {
        val digits = Regex("""\d+(?:[.,]\d+)*""")
        fun numbers(w: Wording, i: Int) = digits.findAll(w.answers[i]).map { it.value }.toList().sorted()
        none("numbers", bank.questions.filter { q -> (0..2).any { numbers(q.english, it) != numbers(q.spanish, it) } }.map { it.id })
    }

    /** Otherwise "pick the longest" would be a way to pass. Chance alone gives a third. */
    @Test fun `the right answer is rarely the longest`() = Language.entries.forEach { language ->
        val longest = bank.questions.count { q ->
            val lengths = q.wording(language).answers.map(String::length)
            lengths[0] > lengths.drop(1).max()
        }
        assertTrue("$language: $longest of ${bank.questions.size}", longest * 100 < bank.questions.size * 40)
    }
}

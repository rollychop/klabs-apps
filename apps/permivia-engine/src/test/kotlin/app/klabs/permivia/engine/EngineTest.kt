package app.klabs.permivia.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class EngineTest {
    private val bank = QuestionBank.load()
    private fun picker(seed: Int = 1) = Picker(bank, Random(seed))

    private fun Session.finish(right: Int): Session =
        items.indices.fold(this) { s, i -> s.choose(if (i < right) 0 else 1).next() }

    @Test fun `the pass mark is 80 percent rounded up`() {
        assertEquals(29, passMark(36))
        assertEquals(37, passMark(46))
        assertEquals(8, passMark(10))
        assertTrue(picker().mock(36).finish(29).passed)
        assertFalse(picker().mock(36).finish(28).passed)
        assertTrue(picker().mock(46).finish(37).passed)
        assertFalse(picker().mock(46).finish(36).passed)
    }

    @Test fun `a mock test has the asked size, every topic and no repeats`() = listOf(36, 46).forEach { size ->
        repeat(50) { seed ->
            val ids = picker(seed).mock(size).items.map { it.questionId }
            assertEquals(size, ids.toSet().size)
            assertEquals(Topic.entries.toSet(), ids.map { bank[it]!!.topic }.toSet())
        }
    }

    @Test fun `right answers are spread evenly over the positions`() {
        val counts = IntArray(3)
        repeat(100) { seed -> picker(seed).mock(46).items.forEach { counts[it.order.indexOf(0)]++ } }
        assertTrue(counts.toList().toString(), counts.all { it in 1400..1670 })
    }

    @Test fun `practice locks the first answer and a mock test does not`() {
        val practice = picker().practice(Topic.SPEED, Progress())
        assertEquals(1, practice.choose(1).choose(0).current?.chosen)
        assertTrue(practice.choose(1).isRevealed)
        val mock = picker().mock(36)
        assertEquals(0, mock.choose(1).choose(0).current?.chosen)
        assertFalse(mock.choose(1).isRevealed)
    }

    @Test fun `a question can't be skipped and a finished set stays finished`() {
        val s = picker().practice(Topic.SPEED, Progress())
        assertEquals(0, s.next().index)
        val done = s.finish(10)
        assertTrue(done.isFinished)
        assertEquals(done, done.choose(1).next())
    }

    @Test fun `a session survives saving at every step`() {
        var s = picker().mock(46)
        while (true) {
            assertEquals(s, Session.decode(s.encode(), bank))
            if (s.isFinished) break
            s = s.choose(s.index % 3)
            assertEquals(s, Session.decode(s.encode(), bank))
            s = s.next()
        }
    }

    @Test fun `damaged sessions are dropped`() {
        val good = picker().mock(36).encode()
        listOf("", "x", good.dropLast(3), good.replace("MOCK", "EXAM"), good.replaceFirst(";0;", ";99;"), good.replaceFirst(";0;", ";5;"), "MOCK;-;0;zz-1:012:-", "MOCK;-;0;sp-01:002:-")
            .forEach { assertNull(it, Session.decode(it, bank)) }
    }

    @Test fun `a question removed by an update leaves the rest of the test in place`() {
        val s = (0 until 5).fold(picker().mock(36)) { acc, _ -> acc.choose(0).next() }.choose(1)
        val gone = s.items[2].questionId
        val after = checkNotNull(Session.decode(s.encode().replace("$gone:", "gone-1:"), bank))
        assertEquals(s.items.filter { it.questionId != gone }, after.items)
        assertEquals(s.current, after.current)
    }

    @Test fun `a miss needs two right answers`() {
        var p = Progress().answered("sp-01", right = false)
        assertEquals(listOf("sp-01"), p.missed(bank).map { it.id })
        p = p.answered("sp-01", right = true)
        assertEquals(1, p.missed(bank).size)
        p = p.answered("sp-01", right = true)
        assertEquals(0, p.missed(bank).size)
        assertEquals(1, p.learned(bank.of(Topic.SPEED)))
        assertEquals(p, Progress.decode(p.encode()))
    }

    @Test fun `progress keeps what it can read`() {
        assertEquals(setOf("a", "c"), Progress.decode("a:0:1,b:x:2,c:2:9,d").records.keys)
        assertEquals(9, Progress.decode("a:0:1,c:2:9").clock)
        assertEquals(Progress(), Progress.decode(""))
    }

    @Test fun `practice covers a whole topic before repeating`() {
        var p = Progress()
        val seen = mutableListOf<String>()
        repeat(6) { round ->
            val s = picker(round).practice(Topic.SIGNS, p)
            s.items.forEach { seen += it.questionId; p = p.answered(it.questionId, true) }
        }
        assertEquals(60, seen.toSet().size)
    }

    @Test fun `missed practice is offered only when something was missed`() {
        assertNull(picker().missed(Progress()))
        val p = (1..12).fold(Progress()) { p, i -> p.answered("sg-%02d".format(i), false) }
        assertEquals(10, picker().missed(p)?.items?.size)
    }
}

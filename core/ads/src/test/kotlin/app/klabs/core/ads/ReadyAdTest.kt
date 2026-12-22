package app.klabs.core.ads

import kotlin.time.Duration.Companion.minutes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReadyAdTest {
    private var now = 0L
    private var loads = 0
    private var ok: (String) -> Unit = {}
    private var fail: () -> Unit = {}
    private val disposed = mutableListOf<String>()
    private val slot = ReadyAd(55.minutes, { now }, { disposed += it }) { onLoaded, onFailed ->
        loads++; ok = onLoaded; fail = onFailed
    }

    @Test fun oneLoadAtATimeAndOneUsePerAd() {
        slot.prepare(); slot.prepare()
        assertEquals(1, loads)
        ok("a")
        slot.prepare()
        assertEquals(1, loads)
        assertEquals("a", slot.take())
        assertNull(slot.take())
    }

    @Test fun staleAdIsDropped() {
        slot.prepare(); ok("a")
        now = 55.minutes.inWholeMilliseconds
        assertNull(slot.take())
        assertEquals(listOf("a"), disposed)
    }

    @Test fun failuresBackOff() {
        slot.prepare(); fail()
        now = 29_999; slot.prepare()
        assertEquals(1, loads)
        now = 30_000; slot.prepare(); fail()
        assertEquals(2, loads)
        now = 89_999; slot.prepare()
        assertEquals(2, loads)
        now = 90_000; slot.prepare()
        assertEquals(3, loads)
    }

    @Test fun adArrivingAfterClearIsDiscarded() {
        slot.prepare(); slot.clear(); ok("late")
        assertNull(slot.peek())
        assertEquals(listOf("late"), disposed)
    }
}

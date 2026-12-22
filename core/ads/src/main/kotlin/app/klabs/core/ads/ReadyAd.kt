package app.klabs.core.ads

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Holds one preloaded ad per key, drops it once stale, and spaces out retries after failures. */
internal class ReadyAd<T : Any>(
    private val lifetime: Duration,
    private val now: () -> Long,
    private val dispose: (T) -> Unit = {},
    private val load: (onLoaded: (T) -> Unit, onFailed: () -> Unit) -> Unit,
) {
    private var ad: T? = null
    private var loadedAt = 0L
    private var loading = false
    private var failures = 0
    private var retryAt = Long.MIN_VALUE
    private var generation = 0

    val isReady: Boolean get() = peek() != null

    fun peek(): T? {
        if (ad != null && now() - loadedAt >= lifetime.inWholeMilliseconds) clear()
        return ad
    }

    fun take(): T? = peek()?.also { ad = null }

    fun prepare(onSettled: () -> Unit = {}) {
        if (loading || peek() != null || now() < retryAt) return
        loading = true
        val mine = generation
        load(
            { loaded ->
                if (mine != generation) {
                    dispose(loaded)
                } else {
                    loading = false
                    failures = 0
                    ad = loaded
                    loadedAt = now()
                    onSettled()
                }
            },
            {
                if (mine == generation) {
                    loading = false
                    failures = (failures + 1).coerceAtMost(5)
                    retryAt = now() + (15.seconds * (1 shl failures)).inWholeMilliseconds
                    onSettled()
                }
            },
        )
    }

    /** Drop the held ad and ignore any load in flight. */
    fun clear() {
        ad?.let(dispose)
        ad = null
        loading = false
        generation++
    }
}

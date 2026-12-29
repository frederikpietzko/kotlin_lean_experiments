package metrics

import korrekt.Guarded
import metrics.core.Counts
import metrics.core.Histogram
import metrics.core.Limits
import metrics.core.Snapshot

/**
 * Counts how long requests take. All threads can use it at the same time.
 *
 * With one lock, all threads would wait for each other. So there are several histograms, and a thread always uses the same one.
 */
class ResponseTimes(limits: List<Int>, stripes: Int = Runtime.getRuntime().availableProcessors()) {
    private val limits: Limits = limits.sorted().distinct().foldRight(null as Limits?) { upTo, next -> Limits(upTo, next) } ?: throw IllegalArgumentException("no limits")
    private val histograms: List<Guarded<Histogram>> = List(stripes) { Guarded(Histogram(this.limits)) }

    fun record(millis: Int) {
        val mine = histograms[(Thread.currentThread().threadId() % histograms.size).toInt()]
        check(mine.change { it.record(millis) }) { "full" }
    }

    /** Everything so far. Nobody has to wait while the parts are added up: a [Snapshot] never changes, so it needs no lock. */
    fun snapshot(): Snapshot = sum { h -> h.look { it.snapshot() } }

    /** Everything since the last call. Reading and clearing happen in the same [Guarded.change], so that nothing gets lost in between. */
    fun takeAll(): Snapshot = sum { h -> h.change { it.takeAll() } }

    private fun sum(read: (Guarded<Histogram>) -> Snapshot): Snapshot = histograms.map(read).reduce { a, b -> checkNotNull(a.plus(b)) { "too many values" } }
}

/** Runs [action] and records how long it took, also if it fails. */
inline fun <T> ResponseTimes.measure(action: () -> T): T {
    val start = System.nanoTime()
    try { return action() } finally { record(((System.nanoTime() - start) / 1_000_000).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()) }
}

/** One line of the [Prometheus text format](https://prometheus.io/docs/instrumenting/exposition_formats/) for each limit. */
fun Snapshot.toPrometheus(name: String): String = buildString {
    var sum = 0L
    for (c in generateSequence(counts, Counts::next)) { sum += c.count; appendLine("${name}_bucket{le=\"${c.upTo}\"} $sum") }
    appendLine("${name}_bucket{le=\"+Inf\"} $total")
    appendLine("${name}_count $total")
}

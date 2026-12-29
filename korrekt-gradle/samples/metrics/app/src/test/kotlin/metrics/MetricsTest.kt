package metrics

import metrics.core.*
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread
import kotlin.random.Random

class MetricsTest {
    private fun limits(values: List<Int>) = values.sorted().distinct().foldRight(null as Limits?) { v, next -> Limits(v, next) }!!

    /** The contracts talk about single calls. This compares the result of many calls with the values themselves. */
    @Test fun `counts like someone who keeps all values`() {
        for (seed in 1..500) {
            val random = Random(seed); val all = List(random.nextInt(1, 8)) { random.nextInt(-20, 100) }.sorted().distinct()
            val h = Histogram(limits(all)); val values = List(random.nextInt(0, 60)) { random.nextInt(-30, 120) }
            for (v in values) assertTrue(h.record(v))
            val s = h.snapshot()
            assertEquals(values.size.toLong(), s.total); assertEquals(values.count { it > all.last() }.toLong(), s.over)
            var before: Int? = null
            for (c in generateSequence(s.counts, Counts::next)) { assertEquals(values.count { it <= c.upTo && (before == null || it > before) }.toLong(), c.count); before = c.upTo }
            for (limit in all) assertEquals(values.count { it <= limit }.toLong(), sumUpTo(s.counts, limit))
            for (p in listOf(-1, 0, 1, 250, 500, 990, 1000, 1001)) {
                val expected = if (values.isEmpty() || p !in 1..1000) null else all.firstOrNull { limit -> values.count { it <= limit } * 1000 >= values.size * p }
                assertEquals(expected, s.quantile(p)) { "$p of $values with $all" }
            }
        }
    }

    @Test fun `adds up only what belongs together`() {
        fun histogram(limits: Limits, vararg values: Int) = Histogram(limits).also { h -> values.forEach { h.record(it) } }.snapshot()
        val a = limits(listOf(10, 20)); val b = limits(listOf(10, 30))
        assertEquals(histogram(a, 1, 15, 99, 5), histogram(a, 1, 15).plus(histogram(a, 99, 5)))
        assertNull(histogram(a, 1).plus(histogram(b, 1)))
        assertNull(Snapshot(null, MAX_VALUES, MAX_VALUES).plus(Snapshot(null, 1, 1)))
    }

    /** Every value ends up in exactly one snapshot, although nobody stops while they are taken. */
    @Test fun `nothing is lost or counted twice`() {
        val times = ResponseTimes(listOf(1, 10, 100), stripes = 3); val running = AtomicBoolean(true); var total = 0L; var over = 0L
        val reading = thread { while (running.get()) { val s = times.takeAll(); total += s.total; over += s.over } }
        List(8) { thread { repeat(50_000) { times.record(it % 128) } } }.forEach { it.join() }
        running.set(false); reading.join()
        val rest = times.takeAll()
        assertEquals(400_000, total + rest.total)
        assertEquals(8L * (0 until 50_000).count { it % 128 > 100 }, over + rest.over)
        assertEquals(0, times.snapshot().total)
    }

    /** The proof doesn't know that the stack ends somewhere. */
    @Test fun `a thousand limits`() {
        val h = Histogram(limits((1..1_000).toList())); repeat(2_000) { h.record(it) }
        assertEquals(999, h.snapshot().over); assertEquals(499, h.snapshot().quantile(250))
    }
}

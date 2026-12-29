package metrics

import kotlin.concurrent.thread
import kotlin.random.Random
import kotlin.time.measureTime

fun main() {
    val limits = listOf(1, 2, 5, 10, 25, 50, 100)
    val times = ResponseTimes(limits)
    val threads = List(8) { n -> thread { val random = Random(n); repeat(50) { times.measure { Thread.sleep((random.nextDouble() * random.nextDouble() * 30).toLong()) } } } }
    threads.forEach { it.join() }
    val all = times.takeAll()
    print(all.toPrometheus("request_millis"))
    for (p in listOf(500, 900, 990)) println("${p / 10} % took at most ${all.quantile(p)} ms")

    println("\nRecording 20,000,000 values:")
    for (threadCount in listOf(1, 8)) for (stripes in listOf(1, 32)) {
        val t = ResponseTimes(limits, stripes); val each = 20_000_000 / threadCount
        fun run() = measureTime { List(threadCount) { n -> thread { var x = n; repeat(each) { x = (x * 31 + 7) and 127; t.record(x) } } }.forEach { it.join() } }
        run(); t.takeAll() // the first run is for the JIT compiler
        val time = run(); check(t.takeAll().total == 20_000_000L)
        println("  $threadCount threads, $stripes histograms: ${20_000 / time.inWholeMilliseconds} million per second")
    }
}

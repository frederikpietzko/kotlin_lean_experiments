package logs

import logs.core.Line
import logs.core.Log
import java.util.Arrays
import kotlin.io.path.*
import kotlin.random.Random
import kotlin.time.measureTime

fun main() {
    val dir = createTempDirectory("logs")
    try {
        val files = listOf("web", "shop", "payment").mapIndexed { n, name ->
            var time = 1_700_000_000_000 + n
            val random = Random(n)
            (dir / "$name.log").apply { writeLines(List(1_000) { time += random.nextLong(0, 40); "$time $name: request $it" }) }
        }
        val merger = LogMerger()
        merger.readAll(files)
        merger.takeAll().take(8).forEach { println("${it.time} ${it.text}") }
    } finally { dir.toFile().deleteRecursively() }

    println("\nSorting 1,000,000 lines:")
    val random = Random(1); val lines = List(1_000_000) { Line(random.nextLong(1_000_000), 0, it, "") }
    val order = Comparator<Line> { a, b -> if (a.isBefore(b)) -1 else if (b.isBefore(a)) 1 else 0 }
    repeat(5) { // the first rounds are for the JIT compiler
        val log = Log(); for (l in lines) log.add(l)
        val core = measureTime { log.next() }
        val library = measureTime { check(lines.sortedWith(order).size == log.size + 1) }
        val array = lines.toTypedArray(); val java = measureTime { Arrays.parallelSort(array, order) }
        println("  verified core: ${core.inWholeMilliseconds} ms, sortedWith: ${library.inWholeMilliseconds} ms, Java's parallelSort: ${java.inWholeMilliseconds} ms")
    }
}

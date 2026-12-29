package logs

import logs.core.Line
import logs.core.Log
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.NoSuchFileException
import kotlin.concurrent.thread
import kotlin.io.path.*
import kotlin.random.Random

class LogTest {
    private val inOrder = compareBy<Line>({ it.time }, { it.server }, { it.number })

    @Test fun `sorts like the library`() {
        for (seed in 1..300) {
            val random = Random(seed); val log = Log(); val expected = mutableListOf<Line>(); var number = 0
            repeat(random.nextInt(1, 6)) {
                repeat(random.nextInt(0, 40)) { val l = Line(random.nextLong(-5, 6), random.nextInt(3), number++, "text"); assertTrue(log.add(l)); expected += l }
                expected.sortWith(inOrder)
                repeat(random.nextInt(0, 30)) { assertEquals(expected.removeFirstOrNull(), log.next()) }
                assertEquals(expected.size, log.size)
            }
        }
    }

    /** Long lists use several threads, and are longer than the stack: only the contracts are allowed to be recursive. */
    @Test fun `a million lines`() {
        val random = Random(1); val log = Log(); val lines = List(1_000_000) { Line(random.nextLong(1_000), random.nextInt(5), it, "") }
        for (l in lines) log.add(l)
        for (l in lines.sortedWith(inOrder)) assertEquals(l, log.next())
        assertNull(log.next())
    }

    @Test fun `reads several files at once`() {
        val dir = createTempDirectory("logs")
        try {
            val files = List(6) { s -> (dir / "$s.log").apply { writeLines(List(5_000) { "${it * 7 + s} server $s" } + "no time") } }
            val merger = LogMerger(); merger.readAll(files)
            val all = merger.takeAll()
            assertEquals(30_000, all.size); assertEquals(all.sortedWith(inOrder), all)
            assertEquals((0 until 30_000).map { "server ${it % 6}" }.sorted(), all.map { it.text }.sorted())
            assertTrue(runCatching { merger.readAll(listOf(dir / "missing")) }.exceptionOrNull() is NoSuchFileException)
        } finally { dir.toFile().deleteRecursively() }
    }

    @Test fun `several threads add at the same time`() {
        val merger = LogMerger()
        List(8) { s -> thread { repeat(200) { n -> merger.add(List(10) { Line((n * 10 + it).toLong(), s, n * 10 + it, "") }) } } }.forEach { it.join() }
        assertEquals((0L until 2_000).flatMap { t -> List(8) { s -> Line(t, s, t.toInt(), "") } }, merger.takeAll())
    }
}

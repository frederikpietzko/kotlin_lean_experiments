package logs

import korrekt.Guarded
import logs.core.Line
import logs.core.Log
import java.nio.file.Path
import kotlin.concurrent.thread
import kotlin.io.path.useLines

/** Reads the logs of several servers at the same time and hands out all lines by time. */
class LogMerger {
    private val log = Guarded(Log())

    /** One thread for each file. A thread collects some lines first, because taking the lock for each one would cost more than the work. */
    fun readAll(files: List<Path>) {
        val problems = java.util.concurrent.ConcurrentLinkedQueue<Throwable>()
        files.mapIndexed { server, file ->
            thread(name = "server-$server") {
                try { file.useLines { lines -> lines.mapIndexedNotNull { n, text -> parse(server, n, text) }.chunked(1_000).forEach(::add) } } catch (e: Exception) { problems += e }
            }
        }.forEach { it.join() }
        problems.firstOrNull()?.let { throw it }
    }

    fun add(lines: List<Line>): Unit = log.change { l -> for (line in lines) check(l.add(line)) { "full" } }

    /** Everything that is left, in order. The first call of `next` sorts, with several threads if it is worth it. */
    fun takeAll(): List<Line> = log.change { l -> List(l.size) { l.next()!! } }

    companion object {
        /** `1700000000123 text`. Other lines are ignored. */
        fun parse(server: Int, number: Int, text: String): Line? = text.substringBefore(' ').toLongOrNull()?.let { Line(it, server, number, text.substringAfter(' ', "")) }
    }
}

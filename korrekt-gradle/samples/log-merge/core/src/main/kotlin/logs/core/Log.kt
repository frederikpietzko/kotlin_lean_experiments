package logs.core

import korrekt.*

public const val MAX_LINES: Int = 100_000_000

public data class Line(val time: Long, val server: Int, val number: Int, val text: String) {
    /** By time. Lines of the same time stay together for each server, in the order in which it wrote them. */
    public fun isBefore(other: Line): Boolean {
        if (time != other.time) return time < other.time
        if (server != other.server) return server < other.server
        return number < other.number
    }
}

/** Collects lines in any order, and hands them out in the right one. */
public class Log {
    private var first: Entry? = null
    private var sorted: Boolean = true
    public var size: Int = 0
        private set

    init {
        require(size in 0..MAX_LINES && size(first) == size.toLong())
        require(!sorted || ordered(first, true))
    }

    /** Returns false if the log is full. */
    @Exclusive public fun add(line: Line): Boolean {
        ensures { r: Boolean -> r == (old(size) < MAX_LINES) && size == old(size) + (if (r) 1 else 0) }
        ensures { r: Boolean -> !r || count(first, line) == old(count(first, line)) + 1 }
        if (size == MAX_LINES) return false
        val entry = Entry(line)
        entry.next = first
        first = entry
        size++
        sorted = size == 1
        return true
    }

    /** Hands out the first of all lines, or null if there are no more. */
    @Exclusive public fun next(): Line? {
        ensures { r: Line? -> (r == null) == (old(size) == 0) && size == old(size) - (if (r == null) 0 else 1) }
        // Nothing that is still here belongs before it. Written out, because with `isBefore` a mistake in there would be one in the claim as well.
        ensures { r: Line? -> r == null || first == null || r.time <= first!!.line.time }
        ensures { r: Line? -> r == null || first == null || r.time < first!!.line.time || r.server <= first!!.line.server }
        ensures { r: Line? -> r == null || first == null || r.time < first!!.line.time || r.server < first!!.line.server || r.number <= first!!.line.number }
        return removeFirst(Line(0, 0, 0, ""))
    }

    /** The contract holds for [any] line: only the one that is handed out is gone. */
    @Exclusive private fun removeFirst(any: Line): Line? {
        ensures { r: Line? -> (r == null) == (old(size) == 0) && size == old(size) - (if (r == null) 0 else 1) }
        ensures { r: Line? -> r == null || first == null || !first!!.line.isBefore(r) }
        ensures { r: Line? -> count(first, any) == old(count(first, any)) - (if (r == any) 1 else 0) }
        if (!sorted) {
            first = sort(first, size, true, any)
            sorted = true
        }
        val entry = first ?: return null
        first = entry.next
        size--
        return entry.line
    }
}

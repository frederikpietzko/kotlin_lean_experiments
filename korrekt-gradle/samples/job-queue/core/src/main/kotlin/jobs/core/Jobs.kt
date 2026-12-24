package jobs.core

import korrekt.*

internal const val MAX_FAILURES = 2

/** A job is in exactly one list at any time. Moving it means handing it over: nothing is copied. */
internal class Job(val id: Int) {
    /** Failed attempts so far. */
    var failures: Int = 0
    var next: Job? = null
    init { require(this.failures in 0..MAX_FAILURES) }
}

// ---- What the contracts say about lists

internal fun length(@Borrow list: Job?): Int {
    decreases { list }
    ensures { r: Int -> r >= 0 && (r == 0) == (list == null) }
    if (list == null) return 0
    val rest = length(@Borrow list.next)
    return if (rest == Int.MAX_VALUE) rest else rest + 1
}

/** How often the job [id] has failed, or null if it is not in the list. */
internal fun failures(@Borrow list: Job?, id: Int): Int? {
    decreases { list }
    ensures { r: Int? -> r == null || r in 0..MAX_FAILURES }
    if (list == null) return null
    return if (list.id == id) list.failures else failures(@Borrow list.next, id)
}

// ---- What the queue does with lists

/** Puts the jobs of [from], in reverse order, in front of [onto]. */
internal fun moveAll(@Unique from: Job?, @Unique onto: Job?): Job? {
    requires { length(from) + length(onto) <= MAX_JOBS }
    ensures { r: Job? -> length(r) == old(length(from) + length(onto)) }
    var todo = from
    var result = onto
    while (todo != null) {
        decreases { todo }
        invariant { length(todo) + length(result) == old(length(from) + length(onto)) }
        val next = todo.next
        todo.next = result
        result = todo
        todo = next
    }
    return result
}

/** A job that was taken out of a list, and what is left of the list. */
internal class Taken(var job: Job?, var rest: Job?)

internal fun take(@Unique list: Job?, id: Int): Taken {
    requires { length(list) <= MAX_JOBS }
    ensures { r: Taken -> (if (r.job == null) null else r.job!!.failures) == old(failures(list, id)) && (r.job == null || r.job!!.id == id) }
    ensures { r: Taken -> length(r.rest) == old(length(list)) - (if (r.job == null) 0 else 1) }
    var todo = list
    var seen: Job? = null
    while (todo != null) {
        decreases { todo }
        invariant { length(todo) + length(seen) == old(length(list)) }
        invariant { failures(todo, id) == old(failures(list, id)) }
        val next = todo.next
        if (todo.id == id) {
            val rest = moveAll(seen, next)
            todo.next = null
            return Taken(todo, rest)
        }
        todo.next = seen
        seen = todo
        todo = next
    }
    return Taken(null, seen)
}

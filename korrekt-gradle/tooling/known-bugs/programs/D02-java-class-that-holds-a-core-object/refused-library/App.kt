package app

import kb.d02.Counter

// Not in the core, and one thread only: the counter goes to functions of Kotlin's library, as `Any` and as `T`.
// NO DATA RACE on the JVM (plain() is 2), and refused today: the check of what threads share does not let an object of the
// core become `Any` or go to a function that works with any type.
fun plain(): Int {
    val c = Counter(0)
    println(c)
    val l = listOf(c)
    c.inc()
    return l.size + c.count
}

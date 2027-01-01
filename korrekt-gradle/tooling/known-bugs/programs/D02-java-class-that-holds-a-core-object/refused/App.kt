package app

import kb.d02.Counter
import store.Holder
import kotlin.concurrent.thread

// Not in the core. Two threads count one counter up, one million times each, without any lock: both reach the counter through
// a Java class of this program that is in a package of its own.
// A DATA RACE on the JVM, and refused today: the check of what threads share says that a property cannot hold a Counter.
fun racy(): Int {
    val h = Holder(Counter(0))
    val gate = java.util.concurrent.CountDownLatch(1)
    val a = thread { gate.await(); repeat(1000000) { h.c.inc() } }
    val b = thread { gate.await(); repeat(1000000) { h.c.inc() } }
    gate.countDown(); a.join(); b.join()
    return h.c.count
}

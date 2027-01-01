package app

import kb.d02.Counter
import korrekt.Guarded
import kotlin.concurrent.thread

// Not in the core. The Java class of wrong-guarded-in-java, written in Kotlin: it takes the counter out of the Guarded and
// hands it to two threads. A DATA RACE on the JVM, and refused today: the check of what threads share reads this file.
fun race(g: Guarded<Counter>): Int {
    val c = g.change { x -> x }
    val gate = java.util.concurrent.CountDownLatch(1)
    val a = thread { gate.await(); repeat(1000000) { c.inc() } }
    val b = thread { gate.await(); repeat(1000000) { c.inc() } }
    gate.countDown(); a.join(); b.join()
    return c.count
}
fun racy(): Int = race(Guarded(Counter(0)))

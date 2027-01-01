package app

import kb.d02.Counter
import korrekt.Guarded
import kotlin.concurrent.thread

// Not in the core. NO DATA RACE on the JVM: the counter is behind korrekt's Guarded. racy() is 2000000.
fun racy(): Int {
    val g = Guarded(Counter(0))
    val gate = java.util.concurrent.CountDownLatch(1)
    val a = thread { gate.await(); repeat(1000000) { g.change { it.inc() } } }
    val b = thread { gate.await(); repeat(1000000) { g.change { it.inc() } } }
    gate.countDown(); a.join(); b.join()
    return g.look { it.count }
}

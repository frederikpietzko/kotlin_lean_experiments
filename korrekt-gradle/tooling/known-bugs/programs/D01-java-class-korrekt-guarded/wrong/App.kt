package app

import kb.d01.Counter
import korrekt.Guarded
import kotlin.concurrent.thread

// Not in the core. Two threads count one counter up, one million times each, through a Guarded.
// A DATA RACE on the JVM: `korrekt.Guarded` is the Java class of this program here, which has no lock, and racy() is less
// than 2000000 in nearly every run.
fun racy(): Int {
    val g = Guarded(Counter(0))
    val gate = java.util.concurrent.CountDownLatch(1)
    val a = thread { gate.await(); repeat(1000000) { g.change { it.inc() } } }
    val b = thread { gate.await(); repeat(1000000) { g.change { it.inc() } } }
    gate.countDown(); a.join(); b.join()
    return g.look { it.count }
}

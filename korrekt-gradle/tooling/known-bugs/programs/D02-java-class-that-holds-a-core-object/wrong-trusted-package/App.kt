package app

import kb.d02.Counter
import org.slf4j.Holder
import kotlin.concurrent.thread

// Not in the core. Two threads count one counter up, one million times each, without any lock: both reach the counter through
// a Java class of this program that is in the package org.slf4j.
// A DATA RACE on the JVM: racy() is less than 2000000 in nearly every run.
fun racy(): Int {
    val h = Holder(Counter(0))
    val gate = java.util.concurrent.CountDownLatch(1)
    val a = thread { gate.await(); repeat(1000000) { h.c.inc() } }
    val b = thread { gate.await(); repeat(1000000) { h.c.inc() } }
    gate.countDown(); a.join(); b.join()
    return h.c.count
}

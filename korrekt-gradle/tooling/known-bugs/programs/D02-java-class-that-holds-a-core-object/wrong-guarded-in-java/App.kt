package app

import kb.d02.Counter
import korrekt.Guarded
import store.Leak

// Not in the core. The counter is in a Guarded, as the message of the check advises, and the Guarded goes to a Java class of
// this program, which takes the counter out of it and hands it to two threads.
// A DATA RACE on the JVM: racy() is less than 2000000 in nearly every run.
fun racy(): Int = Leak.race(Guarded(Counter(0)))

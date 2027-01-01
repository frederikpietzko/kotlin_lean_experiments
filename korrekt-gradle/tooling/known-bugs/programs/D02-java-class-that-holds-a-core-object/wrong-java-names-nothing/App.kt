package app

import kb.d02.Counter
import korrekt.Guarded
import store.Quiet

// Not in the core. The counter is in a Guarded, and Kotlin hands it to nobody: a Java class of this program fetches the Guarded
// from this file and takes the counter out. The Java file names no class of the core and not the class Guarded.
// A DATA RACE on the JVM: racy() is less than 2000000 in nearly every run.
fun make(): Guarded<Counter> = Guarded(Counter(0))
fun racy(): Int = Quiet.race()

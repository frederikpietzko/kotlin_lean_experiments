package app

import store.Racy

// Not in the core, and no Kotlin code outside of the core touches a Counter: a Java class of this program makes the counter
// and hands it to two threads itself.
// A DATA RACE on the JVM: racy() is less than 2000000 in nearly every run.
fun racy(): Int = Racy.run()

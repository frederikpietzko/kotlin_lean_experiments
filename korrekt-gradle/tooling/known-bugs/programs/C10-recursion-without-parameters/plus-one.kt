package kb.c10
import korrekt.*

// On the JVM more() never returns (StackOverflowError). It has to be rejected: its measure does not get smaller.
// Unlike `again` of program.kt, the body is more than the call of the function itself.
fun more(): Int { decreases { 0 }; val r = more(); return if (r < 100) r + 1 else r }

package kb.c10
import korrekt.*

// On the JVM again() never returns (StackOverflowError). It has to be rejected: its measure does not get smaller.
fun again(): Int { decreases { 0 }; return again() }

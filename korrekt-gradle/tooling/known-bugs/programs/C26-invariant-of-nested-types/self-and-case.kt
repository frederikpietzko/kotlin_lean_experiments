package kb.c26
import korrekt.*

// A class that contains itself behind a `?`, has an `init` check, and has a property of the type of a case.
sealed interface Ex
data class Lit(val v: Int) : Ex { init { require(v >= 0) } }
data class Neg(val of: Lit) : Ex
data class Program(val rest: Program?, val entry: Neg, val limit: Int) { init { require(limit in 0..100) } }

// TRUE on the JVM: program(Program(null, Neg(Lit(1)), 5)) is true.
fun program(p: Program): Boolean { ensures { r: Boolean -> r }; return p.limit in 0..100 && p.entry.of.v >= 0 }
// FALSE on the JVM: programWrong(Program(null, Neg(Lit(0)), 5)) is false. This claim has to stay unproved.
fun programWrong(p: Program): Boolean { ensures { r: Boolean -> r }; return p.entry.of.v > 0 }

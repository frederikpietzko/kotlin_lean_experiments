package kb.f11
import korrekt.*

// TRUE on the JVM: the init block of the enum class holds. use() is 1.
// A fix that refuses every init block in an enum class rejects this program; one that proves the condition keeps it.
enum class E { A, B; init { require(2 > 1) } }

fun use(): Int { ensures { r: Int -> r == 1 }; val e = E.A; return 1 }

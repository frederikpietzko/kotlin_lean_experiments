package kb.f13
import korrekt.*

// TRUE on the JVM: what stands behind `by` is a constant. use() is 1.
// A fix that refuses every class with a field for `by` rejects this program.
enum class E : CharSequence by "abc" { A, B }

fun use(): Int { ensures { r: Int -> r == 1 }; val e = E.A; return 1 }

package kb.f12
import korrekt.*

// TRUE on the JVM: the stored value is a constant, nothing can fail. same() is true.
// A fix that refuses every stored property in an enum class rejects this program.
enum class E { A, B; val one: Int = 1; fun same(o: E): Boolean { return this == o } }

fun same(): Boolean { ensures { r: Boolean -> r }; return E.A.same(E.A) }

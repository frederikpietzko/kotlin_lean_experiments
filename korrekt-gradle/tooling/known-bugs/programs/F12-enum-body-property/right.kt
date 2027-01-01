package kb.f12
import korrekt.*

// TRUE on the JVM: a computed property (a getter, no stored value) and a function in an enum class. same() is true, one() is 1.
enum class E { A, B; val one: Int get() = 1; fun same(o: E): Boolean { return this == o } }

fun same(): Boolean { ensures { r: Boolean -> r }; return E.A.same(E.A) }
fun one(): Int { ensures { r: Int -> r == 1 }; return E.A.one }

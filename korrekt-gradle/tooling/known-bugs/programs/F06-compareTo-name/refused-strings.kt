package kb.f06
import korrekt.*

// Outside the subset: `<` on two Strings is `compareTo` of Kotlin's library. On the JVM early("a", "b") is true.
// It has to stay refused, with the message that says what can be compared.
fun early(a: String, b: String): Boolean { return a < b }

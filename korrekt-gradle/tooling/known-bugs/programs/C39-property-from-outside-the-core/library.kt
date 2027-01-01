package kb.c39
import korrekt.*

// TRUE on the JVM: last("abc") is 2. The property is one of Kotlin's library; the answer has to be a refusal with a message.
fun last(s: String): Int { ensures { r: Int -> r >= -1 }; return s.lastIndex }

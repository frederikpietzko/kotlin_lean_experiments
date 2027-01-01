package kb.c22
import korrekt.*

enum class Color { RED, GREEN }

// TRUE on the JVM: count() is 2. Lists are outside the subset; the answer has to be a refusal with a message.
fun count(): Int { ensures { r: Int -> r == 2 }; return Color.entries.size }

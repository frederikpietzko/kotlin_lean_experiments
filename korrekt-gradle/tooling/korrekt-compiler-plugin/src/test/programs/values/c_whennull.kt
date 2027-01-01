package bank.core
import korrekt.*

enum class Color { RED, GREEN, BLUE }
fun code(c: Color?): Int { ensures { r: Int -> (r == 0) == (c == null) }; return when (c) { null -> 0; Color.RED -> 1; Color.GREEN -> 2; Color.BLUE -> 3 } }
fun codeBad(c: Color?): Int { ensures { r: Int -> r > 0 }; return when (c) { null -> 0; Color.RED -> 1; Color.GREEN -> 2; Color.BLUE -> 3 } }

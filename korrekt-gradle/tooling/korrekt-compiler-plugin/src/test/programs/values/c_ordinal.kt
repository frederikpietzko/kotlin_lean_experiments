package bank.core
import korrekt.*

enum class Color { RED, GREEN, BLUE }
fun ord(c: Color): Int { ensures { r: Int -> r in 0..2 }; return c.ordinal }

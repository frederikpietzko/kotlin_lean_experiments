package bank.core

import korrekt.*

// A name with a line separator in it (U+2028, U+2029 or U+0085, which Kotlin takes between backticks) is part of the words of
// a check, and the tree layer takes no words with a line break: with such a name, the compiler once ended with an exception.
// The names below have such a character where this text shows a gap.
fun `up one`(x: Int): Int { requires { x < 100 }; ensures { r: Int -> r == x + 1 }; return x + 1 }
fun `wrong one`(x: Int): Int { ensures { r: Int -> r == x }; return 0 }
fun `overflow`(x: Int): Int { return x + 1 }
fun caller(x: Int): Int { ensures { r: Int -> r == 3 }; return `up one`(2) }
fun callerFails(x: Int): Int { ensures { r: Int -> r == 3 }; return `up one`(x) }

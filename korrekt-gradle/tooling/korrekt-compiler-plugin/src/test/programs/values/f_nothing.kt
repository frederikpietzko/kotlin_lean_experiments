package f.nothing
import korrekt.*

// A local of the type Nothing: both backends refuse it, and should do so with the same words
// at the same place.
fun never(a: Int): Nothing { error("no") }
// W: nv7F(0)
fun nv7F(a: Int): Int { ensures { r: Int -> r == 1 }; val n: Nothing = if (a > 0) error("a") else error("b"); return 1 }
// W: nv8F(0)
fun nv8F(a: Int): Int { ensures { r: Int -> r == 1 }; if (a < 5) never(a); return 1 }
fun nv8T(a: Int): Int { requires { a > 7 }; ensures { r: Int -> r == 1 }; if (a < 5) never(a); return 1 }
// W: nv9F(0)
fun nv9F(a: Int): Int { ensures { r: Int -> r == 1 }; val n: Nothing = never(a); return 1 }

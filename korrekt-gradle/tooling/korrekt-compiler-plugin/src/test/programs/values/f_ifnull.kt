package f.ifnull
import korrekt.*

// `!!` on an `if`, a `when` or a safe call that can be the constant null: on the JVM the function throws where it gets to that
// null (the Lean translator writes Lean that does not check for each of these forms).
data class Box(val v: Int)
data class Link(val v: Int, val next: Link?)
enum class Co { R, G }

// W: e1F(0)
fun e1F(a: Int): Int { ensures { r: Int -> r == a }; return (if (a > 0) Box(a) else null)!!.v }
fun e1T(a: Int): Int { requires { a > 0 }; ensures { r: Int -> r == a }; return (if (a > 0) Box(a) else null)!!.v }
// W: e2F(0)
fun e2F(a: Int): Int { ensures { r: Int -> r == a }; val b: Box = (if (a > 0) Box(a) else null)!!; return b.v }
// W: e3F(0)
fun e3F(a: Int): Co { return (if (a > 0) Co.R else null)!! }
// W: e4F(0)
fun e4F(a: Int): Int { ensures { r: Int -> r == 1 }; return (when { a > 0 -> 1; else -> null })!! }
fun e4T(a: Int): Int { requires { a > 0 }; ensures { r: Int -> r == 1 }; return (when { a > 0 -> 1; else -> null })!! }
fun e5T(a: Int): Int { ensures { r: Int -> r == 1 || r == a }; return (if (a > 0) Box(a) else null)?.v ?: 1 }
// W: e9F(Link(1, null))
fun e9F(l: Link?): Int { ensures { r: Int -> r >= 0 || r < 0 }; return (l?.next)!!.v }
// W: e9nF(null)
fun e9nF(l: Link?): Int { requires { l == null || l.next != null }; ensures { r: Int -> r >= 0 || r < 0 }; return (l?.next)!!.v }
fun e9T(l: Link?): Int { requires { l != null && l.next != null }; ensures { r: Int -> r >= 0 || r < 0 }; return (l?.next)!!.v }

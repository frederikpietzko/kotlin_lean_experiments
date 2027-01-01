package f.ifnull2
import korrekt.*

// More forms of `!!` behind an `if`, a `when` or a safe call with `null` as one of its values, after f_ifnull.kt:
// as a statement, as the value of a `val`, a safe call of two steps, behind `?:`, with a type that has one value
// (an enum with one constant, Unit, a lone case object), and nested. The JVM throws a NullPointerException where the `null` is
// reached; the check is `null check` at that `null`. The Lean backend ends with an internal error for this file.
enum class Mono { M }
data class Box(val v: Int)
data class Link(val v: Int, val next: Link?)
sealed interface Sh
data object Lone : Sh

// W: x2F(0) == 1
fun x2F(a: Int): Int { ensures { r: Int -> r == 1 }; (if (a > 0) Box(a) else null)!!; return 1 }
// W: x3F(0) == 0
fun x3F(a: Int): Int { ensures { r: Int -> r == a }; val b = (if (a > 0) Box(a) else null)!!; return b.v }
// V: x3T(4)
fun x3T(a: Int): Int { requires { a > 0 }; ensures { r: Int -> r == a }; val b = (if (a > 0) Box(a) else null)!!; return b.v }
// W: x4F(Link(1, Link(2, null))) == 1
fun x4F(l: Link?): Int { ensures { r: Int -> r == 1 }; val n = (l?.next?.next)!!; return 1 }
// V: x4T(Link(1, Link(2, Link(3, null))))
fun x4T(l: Link?): Int { requires { l != null && l.next != null && l.next.next != null }; ensures { r: Int -> r == 1 }; val n = (l?.next?.next)!!; return 1 }
// V: x5T(0)
fun x5T(a: Int): Int { ensures { r: Int -> r == (if (a > 0) a else 0) }; return ((if (a > 0) Box(a) else null) ?: Box(0)).v }
// W: x5F(3) == 0
fun x5F(a: Int): Int { ensures { r: Int -> r == 0 }; return ((if (a > 0) Box(a) else null) ?: Box(0)).v }
// W: x6F(0) == 1
fun x6F(a: Int): Int { ensures { r: Int -> r == 1 }; val m = (if (a > 0) Mono.M else null)!!; return 1 }
// V: x6T(2)
fun x6T(a: Int): Int { requires { a > 0 }; ensures { r: Int -> r == 1 }; val m = (if (a > 0) Mono.M else null)!!; return 1 }
// W: x7F(0) == 1
fun x7F(a: Int): Int { ensures { r: Int -> r == 1 }; val u = (if (a > 0) Unit else null)!!; return 1 }
// W: x8F(0) == 1
fun x8F(a: Int): Int { ensures { r: Int -> r == 1 }; val o = (if (a > 0) Lone else null)!!; return 1 }
// W: x9F(0)
fun x9F(a: Int): Boolean { ensures { r: Boolean -> r }; return (if (a > 0) Lone else null)!! == Lone }
// W: x10F(0, 0) == 0
fun x10F(a: Int, b: Int): Int { ensures { r: Int -> r == 0 }; return (when { a > 0 -> if (b > 0) Box(b) else null; else -> null })!!.v }
// V: x10T(1, 5)
fun x10T(a: Int, b: Int): Int { requires { a > 0 && b > 0 }; ensures { r: Int -> r == b }; return (when { a > 0 -> if (b > 0) Box(b) else null; else -> null })!!.v }

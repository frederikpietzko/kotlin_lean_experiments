package kb.f47
import korrekt.*

data class Circle(val r: Int)
@JvmInline value class Meters(val m: Int) { init { require(m >= 0) } }

// The results of a `@Trusted` function for which a null cannot get in unseen. With the function `x -> null` of app/Main.java and
// the classes that korrekt makes, boxed, wide, flag and deep end with korrekt.BrokenPromise (the result is taken out of its box at
// the call, inside of the `try` that korrekt writes around it), unit is 1 (the result is never looked at), and maybe is 2 (its
// type has the null, and its claim allows 2). No claim here is false.
fun boxed(@Trusted f: (Int) -> Int): Int { ensures { r: Int -> r == 1 }; val y: Int? = f(0); return if (y == null) 2 else 1 }
fun wide(@Trusted f: (Int) -> Long): Int { ensures { r: Int -> r == 1 }; val y: Long? = f(0); return if (y == null) 2 else 1 }
fun flag(@Trusted f: (Int) -> Boolean): Int { ensures { r: Int -> r == 1 }; val y: Boolean? = f(0); return if (y == null) 2 else 1 }
fun deep(@Trusted f: (Int) -> Meters): Int { ensures { r: Int -> r == 1 }; val y: Meters? = f(0); return if (y == null) 2 else 1 }
fun unit(@Trusted f: (Int) -> Unit): Int { ensures { r: Int -> r == 1 }; val u = f(0); return if (u == Unit) 1 else 2 }
fun maybe(@Trusted f: (Int) -> Circle?): Int { ensures { r: Int -> r == 1 || r == 2 }; val y = f(0); return if (y == null) 2 else 1 }

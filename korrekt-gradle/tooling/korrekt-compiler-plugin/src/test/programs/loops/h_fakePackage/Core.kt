package bank.core
import korrekt.*
import other.iterator
import kotlin.ranges as R

// `kotlin.ranges` here is the Java class of kotlin/ranges.java (a class `ranges` in the package `kotlin`), not Kotlin's package, and its
// `until` returns a number. Other.kt says what a `for` loop over a number does: 0, 1, ..., n. On the JVM: viaUntil(n)
// is n + 1, so the claim is false. This backend proved it until `forLoop` asked where the function is declared: the check of the names
// of the library takes a Java class of a package `kotlin` for a part of Kotlin's library. The Lean backend proves it.

fun viaUntil(n: Int): Int {
    requires { n >= 0 && n <= 10 }
    ensures { r: Int -> r == n }
    var s = 0
    for (i in R.until(0, n)) { invariant { s == i }; s = s + 1 }
    return s
}

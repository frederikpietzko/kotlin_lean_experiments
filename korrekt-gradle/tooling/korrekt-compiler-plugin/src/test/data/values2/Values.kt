package bank.core

import korrekt.*

data class P(val on: Boolean, val n: Int)
fun id(b: Boolean, n: Int): Int { ensures { r: Int -> r == (if (b) n else 0) }; return if (b) n else 0 }
sealed interface S
data class A(val n: Int) : S
data object B : S
data class Two(val value: Int, val left: Two?, val right: Two?)
enum class Light { RED, YELLOW, GREEN }
fun wrongNot(b: Boolean): Int { ensures { r: Int -> r == id(!b, 1) }; return if (b) 1 else 0 }
fun wrongLess(x: Int): P { ensures { r: P -> r == P(x > 3, 0) }; return P(x >= 3, 0) }
fun wrongType(s: S): P { ensures { r: P -> r == P(s is A, 0) }; return P(s !is A, 0) }
fun wrongMirror(t: Two): Two { ensures { r: Two -> r == t }; return Two(t.value, t.right, t.left) }
fun wrongLight(l: Light): Boolean { ensures { r: Boolean -> r == (l == Light.GREEN) }; return l != Light.RED }
/** The measure grows once: from Int.MAX_VALUE to the number 10 below. */
fun wrongMeasure(n: Int): Int { requires { n >= 0 }; var x = n; while (x > 9) { decreases { x % Int.MAX_VALUE + x }; x -= 10 }; return x }

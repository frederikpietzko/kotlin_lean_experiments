@file:Suppress("ALL")
package bank.core
import korrekt.*

sealed interface S
data class A(val n: Int) : S
data object B : S

fun viaException(x: Int): Int { if (x < 0) throw IllegalArgumentException("neg"); return x }
fun caught(x: Int): Int = try { x + 1 } catch (e: Exception) { 0 }
fun unsafe(s: S): Int = (s as A).n
fun lambda(x: Int): Int { val f = { y: Int -> y + 1 }; return f(x) }
fun effect(x: Int): Int { println(x); return x }
fun clock(): Long = System.nanoTime()
fun text(x: Int): Int = "$x".length
fun <T> generic(x: T): T = x
fun hidden(x: Int): Int { var y = x; val z = if (x > 0) { y = 1; 2 } else 3; return y + z }
fun noMeasure(n: Int): Int = if (n <= 0) 0 else noMeasure(n - 1)
suspend fun susp(x: Int): Int = x
fun bitops(x: Int): Int = x and 1
fun late(x: Int): Int { val y = x; requires { x > 0 }; return y }

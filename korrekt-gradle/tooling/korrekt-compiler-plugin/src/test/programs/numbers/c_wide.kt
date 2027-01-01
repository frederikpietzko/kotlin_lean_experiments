package bank.core
import korrekt.*

/** Two numbers of Int as Long: the product is at most 2^62 and fits. */
fun wideOk(a: Int, b: Int): Long { return -(a.toLong()) * -(b.toLong()) }
/** Twice that is 2^63 for the smallest Int twice, one more than the largest Long. */
fun wideEdge(a: Int, b: Int): Long { return -(a.toLong()) * -(b.toLong()) * 2L }
/** Without the smallest Int it fits. */
fun wideEdgeOk(a: Int, b: Int): Long { requires { a > Int.MIN_VALUE }; return -(a.toLong()) * -(b.toLong()) * 2L }
fun wideBad(a: Int, b: Int): Long { return a.toLong() * b.toLong() * 4L }
/** In Int the product does not fit. */
fun narrowBad(a: Int, b: Int): Int { return a * b }
fun narrowOk(a: Int, b: Int): Int { requires { a in -46340..46340 && b in -46340..46340 }; return a * b }
fun narrowEdge(a: Int, b: Int): Int { requires { a in -46341..46341 && b in -46341..46341 }; return a * b }

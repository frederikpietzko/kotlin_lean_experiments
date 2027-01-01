package bank.core
import korrekt.*

fun f(x: Int): Int { ensures { r: Int -> r == x }; return x }
fun fl(x: Long): Long { ensures { r: Long -> r == x }; return x }
fun f2(x: Int, y: Int): Int { requires { x in 0..10 && y in 0..10 }; ensures { r: Int -> r == f(x) + f(y) }; return x + y }
fun fBad(x: Int, y: Int): Long { ensures { r: Long -> r == fl(x.toLong()) + f(y) }; return x.toLong() }
fun Int.fe(): Int { ensures { r: Int -> r == this }; return this }
fun `my fun`(`a b`: Int): Int { ensures { r: Int -> r == `a b` }; return `a b` }
fun res(res: Int, t: Int, measure: Int): Int { requires { res in 0..10 && t in 0..10 && measure >= 0 }; ensures { r: Int -> r >= res }; decreases { measure }; return if (measure == 0) res + t else res(res, t, measure - 1) }
fun c(c: Int, h: Int, round: Int, end: Int, sanity: Int): Int { ensures { r: Int -> r == c }; return if (h > 0) c else if (round > end) c else if (sanity > 0) c else c }
fun clauseBlock(x: Int): Int { requires { x in 0..100 }; ensures { r: Int -> if (x > 0) { val y = x + 1; r < y } else true }; return x }
fun clauseBlockBad(x: Int): Int { requires { x in 0..100 }; ensures { r: Int -> if (x > 0) { val y = x + 1; r > y } else true }; return x }

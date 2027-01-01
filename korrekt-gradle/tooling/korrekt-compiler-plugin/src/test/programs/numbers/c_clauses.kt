package bank.core
import korrekt.*

fun idf(x: Int): Int { return x }
fun isPos(x: Int): Boolean { return x > 0 }
fun cl1(x: Int): Int { requires { x < 100 && x > -100 }; ensures { r: Int -> idf(x + 1) == r }; return x + 1 }
fun cl2(x: Int): Int { ensures { r: Int -> idf(x + 1) == x + 1 }; return x }
fun cl3(x: Int): Int { ensures { r: Int -> !(idf(x + 1) == x + 2) }; return x }
fun cl4(x: Int, y: Int): Int { requires { x > Int.MIN_VALUE && y != 0 }; ensures { r: Int -> x / y == r }; return x / y }
fun cl5(x: Int, y: Int): Boolean { ensures { r: Boolean -> r == (x / y > 0) }; return true }
fun cl5b(x: Int, y: Int): Boolean { ensures { r: Boolean -> !(x / y > 0) || x / y > 0 }; return true }
fun cl6(x: Int): Boolean { ensures { r: Boolean -> r == isPos(x) }; return x > 0 }
fun cl7(x: Int): Int { ensures { r: Int -> r == (if (x > 0) 1 else 2) }; return if (x > 0) 1 else 2 }
fun cl8(x: Int): Int { ensures { r: Int -> r == (if (x > 0) 1 else 2) }; return if (x >= 0) 1 else 2 }
fun cl9(x: Int): Boolean { ensures { r: Boolean -> isPos(if (x > 5) 1 else 0) == r }; return x > 5 }
fun cl10(x: Long): Boolean { ensures { r: Boolean -> r == (idf(x.toInt()) > 0) }; return true }
fun cl11(x: Int): Boolean { requires { 0 < x && x < 10 }; ensures { r: Boolean -> r && isPos(x) == (x > 0) }; return isPos(x) == (x > 0) }
fun cl12(x: Int): Int { requires { x in 1..9 }; ensures { r: Int -> r in 2 until 11 && r !in 20..30 }; return x + 1 }
fun cl13(x: Int): Int { ensures { r: Int -> r == x % 2 || r == 7 }; return 7 }
fun cl14(x: Int, y: Int): Boolean { ensures { r: Boolean -> isPos(x) || isPos(y) || !r }; return x > 0 }
fun cl15(x: Int, y: Int): Boolean { ensures { r: Boolean -> (isPos(x) && isPos(y)) == r }; return x > 0 && y > 0 }
fun cl16(x: Int, y: Int): Boolean { ensures { r: Boolean -> (isPos(x) && isPos(y)) == r }; return x > 0 || y > 0 }

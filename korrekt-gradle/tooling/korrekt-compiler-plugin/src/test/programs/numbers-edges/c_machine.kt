package cm

import korrekt.*
// convOverF is accepted, and that is meant: a clause calculates with numbers without bounds, so its `a + a` is the sum. Only as an argument of a function does a number of a clause have to fit a type (argOverF).
fun half(x: Int): Int { requires { x % 2 == 0 }; ensures { r: Int -> r + r == x }; return x / 2 }
fun idl(x: Long): Long { return x }
fun isEven(x: Int): Boolean { return x % 2 == 0 }
fun argOverF(a: Int): Int { ensures { r: Int -> half(a + a) == a }; return 0 }
fun argOverT(a: Int): Int { requires { a < 1000 && a > -1000 }; ensures { r: Int -> half(a + a) == a }; return 0 }
fun convOverF(a: Int): Int { ensures { r: Int -> (a + a).toLong() == 2L * a }; return 0 }
fun convOverT(a: Int): Int { requires { a < 1000 && a > -1000 }; ensures { r: Int -> (a + a).toLong() == 2L * a }; return 0 }
fun negArgOverF(a: Int): Int { ensures { r: Int -> !(half(a + a) != a) }; return 0 }
fun longArgF(l: Long): Int { ensures { r: Int -> idl(l + 1L) == l + 1L }; return 0 }
fun longArgT(l: Long): Int { requires { l < 1000L }; ensures { r: Int -> idl(l + 1L) == l + 1L }; return 0 }
fun boolArgOverF(a: Int): Int { ensures { r: Int -> isEven(a + a) }; return 0 }
fun boolArgOverNegF(a: Int): Int { ensures { r: Int -> !isEven(a + a + 1) }; return 0 }
fun boolArgOverT(a: Int): Int { requires { a < 1000 && a > -1000 }; ensures { r: Int -> isEven(a + a) && !isEven(a + a + 1) }; return 0 }
fun eqMixF(a: Int): Boolean { ensures { r: Boolean -> r == isEven(a * 2) }; return true }
fun minusF(a: Int): Int { ensures { r: Int -> half(-a - a) == -a }; return 0 }

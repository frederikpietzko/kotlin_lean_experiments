package c

import korrekt.*
// polReqVacF and polReqVac2F are accepted, and that is meant: a `requires` with a division in it says that the divisor is not 0, whatever it says about the result.
fun isSmall(x: Int): Boolean { return x <= 10 }
fun same(p: Boolean, q: Boolean): Boolean { return p == q }
fun pos(x: Int): Int { require(x > 0); return x }

fun polNotF(a: Int): Int { ensures { r: Int -> !(10 / a > 100) }; return 0 }
fun polNotT(a: Int): Int { requires { a != 0 }; ensures { r: Int -> !(10 / a > 100) }; return 0 }
fun polOrLeftF(a: Int): Int { ensures { r: Int -> 10 / a <= 10 || a == 0 }; return 0 }
fun polOrRightT(a: Int): Int { ensures { r: Int -> a == 0 || 10 / a <= 10 }; return 0 }
fun polAndNegF(a: Int): Int { ensures { r: Int -> !(10 / a > 10 && a != 0) }; return 0 }
fun polAndNegT(a: Int): Int { ensures { r: Int -> !(a != 0 && 10 / a > 10) }; return 0 }
fun polEqF(a: Int): Int { requires { a < 100 }; ensures { r: Int -> (10 / a > 10) == (a > 100) }; return 0 }
fun polNeF(a: Int): Int { requires { a < 100 }; ensures { r: Int -> (10 / a > 10) != (a < 100) }; return 0 }
fun polIfCondF(a: Int): Int { ensures { r: Int -> if (10 / a > 10) false else true }; return 0 }
fun polIfBranchF(a: Int): Int { ensures { r: Int -> if (a > 5) 10 / (a - 6) >= 0 else true }; return 0 }
fun polIfBranchT(a: Int): Int { ensures { r: Int -> if (a > 6) 10 / (a - 6) >= 0 else true }; return 0 }
fun polArgF(a: Int): Int { ensures { r: Int -> isSmall(10 / a) }; return 0 }
fun polArgNegF(a: Int): Int { ensures { r: Int -> !isSmall(10 / a) || a != 0 }; return 0 }
fun polBoolArgF(a: Int): Int { ensures { r: Int -> same(10 / a > 100, false) }; return 0 }
fun polBoolArgT(a: Int): Int { requires { a != 0 }; ensures { r: Int -> same(10 / a > 100, false) }; return 0 }
fun polRangeF(a: Int): Int { ensures { r: Int -> !(a in 1..(10 / a)) || a > 0 }; return 0 }
fun polWhenF(a: Int): Int { ensures { r: Int -> when { 10 / a > 5 -> true; else -> true } }; return 0 }
fun polRequireFnF(a: Int): Int { ensures { r: Int -> !(pos(a) > 0) || a > 0 }; return 0 }
fun polNestedNotF(a: Int): Int { ensures { r: Int -> !(!(!(10 / a > 100))) }; return 0 }
fun polImplF(a: Int): Int { ensures { r: Int -> !(a == 0) || 10 / a == 0 }; return 0 }
fun polLetF(a: Int): Int { ensures { r: Int -> run { val t = 10 / a; t > 100 || true } }; return 0 }
fun polRemF(a: Int): Int { ensures { r: Int -> !(7 % a == 100) }; return 0 }
fun polReqVacF(a: Int): Int { requires { !(10 / a > 100) }; ensures { r: Int -> a != 0 }; return 0 }
fun polReqVac2F(a: Int): Int { requires { (10 / a > 100) == false }; ensures { r: Int -> a != 0 }; return 0 }

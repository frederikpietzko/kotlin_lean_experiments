package bank.core
import korrekt.*

// Loop-free forms of loops/r_facts_KKChain, KKChain4, KThenDef, KReqDef: recursion in the place of the loops, so that a definition says nothing useful.
fun k(x: Int): Int { requires { 0 <= x && x <= 1000 }; ensures { r: Int -> r == x + 1 }; decreases { x }; return if (x == 0) 1 else k(x - 1) + 1 }
fun g(x: Int): Int { requires { 0 <= x && x <= 1000 }; ensures { r: Int -> r == k(x) }; decreases { x }; return if (x == 0) k(0) else g(x - 1) + 1 }
fun f(x: Int): Int { requires { x >= 0 && x <= 1000 }; ensures { r: Int -> g(x) == r }; return x + 1 }
fun fBad(x: Int): Int { requires { x >= 0 && x <= 1000 }; ensures { r: Int -> g(x) == r }; return x + 2 }

fun j4(x: Int): Int { requires { 0 <= x && x <= 1000 }; ensures { r: Int -> r == x + 1 }; decreases { x }; return if (x == 0) 1 else j4(x - 1) + 1 }
fun k4(x: Int): Int { requires { 0 <= x && x <= 1000 }; ensures { r: Int -> r == j4(x) }; decreases { x }; return if (x == 0) j4(0) else k4(x - 1) + 1 }
fun g4(x: Int): Int { requires { 0 <= x && x <= 1000 }; ensures { r: Int -> r == k4(x) }; decreases { x }; return if (x == 0) k4(0) else g4(x - 1) + 1 }
fun h4(x: Int): Int { requires { 0 <= x && x <= 1000 }; ensures { r: Int -> r == g4(x) }; decreases { x }; return if (x == 0) g4(0) else h4(x - 1) + 1 }
fun f4(x: Int): Int { requires { x >= 0 && x <= 1000 }; ensures { r: Int -> h4(x) == r }; return x + 1 }
fun f4Bad(x: Int): Int { requires { x >= 0 && x <= 1000 }; ensures { r: Int -> h4(x) == r }; return x + 2 }

fun kd(x: Int): Int { return x + 1 }
fun gd(x: Int): Int { requires { 0 <= x && x <= 1000 }; ensures { r: Int -> r == kd(x) }; decreases { x }; return if (x == 0) kd(0) else gd(x - 1) + 1 }
fun fd(x: Int): Int { requires { x >= 0 && x <= 1000 }; ensures { r: Int -> gd(x) == r }; return x + 1 }
fun fd2(x: Int): Int { requires { x >= 0 && x <= 1000 }; ensures { r: Int -> r == x + 1 }; return gd(x) }
fun fdBad(x: Int): Int { requires { x >= 0 && x <= 1000 }; ensures { r: Int -> gd(x) == r }; return x + 2 }

fun kr(x: Int): Int { return x + 1 }
fun gr(x: Int): Int { requires { 0 <= x && x <= 1000 && kr(x) > 0 }; ensures { r: Int -> r == 7 }; decreases { x }; return if (x == 0) 7 else gr(x - 1) }
fun fr(x: Int): Int { requires { x >= 0 && x <= 1000 }; ensures { r: Int -> gr(x) == r }; return 7 }
fun frBad(x: Int): Int { requires { x >= 0 && x <= 1000 }; ensures { r: Int -> gr(x) == r }; return 8 }

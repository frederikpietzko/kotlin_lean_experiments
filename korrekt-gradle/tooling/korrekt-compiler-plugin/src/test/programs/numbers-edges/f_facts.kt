package f

import korrekt.*

// ---- what a definition says outside of `requires`
fun h(n: Int): Int { requires { n >= 0 }; decreases { n }; return if (n == 0) 0 else if (n < 0) h(n + 1) else h(n - 1) }
fun defMeasureF(x: Int): Int { requires { h(-1) == 0 }; ensures { r: Int -> r == 42 }; return 0 }
fun he(n: Int): Int { requires { n >= 0 }; ensures { r: Int -> r >= 0 }; return n }
fun defEnsF(x: Int): Int { requires { he(-1) == -1 }; ensures { r: Int -> r == 42 }; return 0 }
fun hr(n: Int): Int { requires { n >= 0 }; return n }
fun defReqF(x: Int): Int { requires { hr(-1) == -1 }; ensures { r: Int -> r == 42 }; return 0 }
fun callee(n: Int): Int { requires { n > 5 }; return n }
fun hc(n: Int): Int { return callee(n) }
fun defCalleeReqF(x: Int): Int { requires { hc(1) == 1 }; ensures { r: Int -> r == 42 }; return 0 }

// ---- a contract outside of its `requires`
fun half(x: Int): Int { requires { x >= 0 }; ensures { r: Int -> r >= 0 }; return x / 2 }
fun kOutsideF(a: Int): Int { ensures { r: Int -> half(a) >= 0 }; return 0 }
fun kInsideT(a: Int): Int { requires { a >= 0 }; ensures { r: Int -> half(a) >= 0 }; return 0 }
fun callOutsideF(a: Int): Int { ensures { r: Int -> r >= 0 }; return half(a) }

// ---- the induction hypothesis
fun throwerF(n: Int): Int { requires { n >= 0 }; ensures { r: Int -> r >= 0 && (n == 0 || throwerF(-1) >= 0) }; decreases { n }; if (n < 0) throw IllegalStateException(); return n }
fun liarF(n: Int): Int { requires { n >= 0 }; ensures { r: Int -> liarF(n) == 1 }; decreases { n }; return 0 }
fun upT(n: Int): Int { requires { n >= 0 && n < 1000 }; ensures { r: Int -> r == n && (n == 0 || upT(n - 1) == n - 1) }; decreases { n }; return if (n == 0) 0 else upT(n - 1) + 1 }
fun selfSmallerF(n: Int): Int { requires { n >= 0 }; ensures { r: Int -> n == 0 || selfSmallerF(n - 1) == 4 }; decreases { n }; return 3 }
fun selfBiggerF(n: Int): Int { requires { n >= 0 && n < 100 }; ensures { r: Int -> selfBiggerF(n + 1) == 4 }; decreases { 100 - n }; return 3 }
fun selfNegF(n: Int): Int { ensures { r: Int -> r == 3 && (n >= 0 || selfNegF(5) == 4) }; decreases { n }; return 3 }

// ---- contracts that mention each other. cyc1F has no error of its own: its claim is the contract of cyc2F, which is rejected at cyc2F (it returns 2).
fun mutPF(x: Int): Int { ensures { r: Int -> r == mutQT(x) }; return 1 }
fun mutQT(x: Int): Int { ensures { r: Int -> r == mutPF(x) + 1 }; return 2 }
fun cyc1F(x: Int): Int { ensures { r: Int -> cyc2F(x) == 10 }; return 1 }
fun cyc2F(x: Int): Int { ensures { r: Int -> cyc1F(x) == 10 && r == 10 }; return 2 }
fun cyc3F(x: Int): Int { ensures { r: Int -> r == cyc4T(x) + 1 }; return 5 }
fun cyc4T(x: Int): Int { ensures { r: Int -> r == 5 || r == cyc3F(x) }; return 5 }
fun viaCallF(x: Int): Int { ensures { r: Int -> r == 10 }; return viaCallee(x) }
fun viaCallee(x: Int): Int { ensures { r: Int -> r == 7 }; return 7 }

// ---- recursion: the measure
fun upF(n: Int): Int { decreases { n }; return if (n >= 100) 0 else upF(n + 1) }
fun sameF(n: Int): Int { decreases { n }; return if (n <= 0) 0 else sameF(n) }
fun negF(n: Int): Int { decreases { n }; return if (n == -5) 0 else negF(n - 1) }
fun downT(n: Int): Int { decreases { n }; return if (n <= 0) 0 else downT(n - 1) }
fun shadowF(n: Int): Int { decreases { n }; var n = n; n = n + 1; return if (n <= 1) 0 else shadowF(n - 1) }
fun lastBranchT(n: Int): Int { decreases { if (n > 1000) 0 else n }; return if (n <= 0) 0 else lastBranchT(n - 1) }
fun measOverF(n: Int): Int { decreases { n + 1 }; ensures { r: Int -> r == 1 && n < 2147483647 }; return 1 }
fun measDivF(n: Int): Int { decreases { 100 / n }; ensures { r: Int -> r == 1 && n != 0 }; return 1 }
fun twoCallsT(n: Int): Int { requires { n >= 0 && n <= 20 }; decreases { n }; ensures { r: Int -> r >= 0 && r <= 1 }; return if (n <= 1) n else if (twoCallsT(n - 1) == twoCallsT(n - 2)) 1 else 0 }
fun measLongT(n: Long): Long { decreases { n }; return if (n <= 0L) 0L else measLongT(n / 2L) }
fun measLongF(n: Long): Long { decreases { n }; return if (n == 0L) 0L else measLongF(n / 2L) }

// ---- functions that do not return
fun loopsF(x: Int): Int { decreases { x }; return loopsF(x) + 1 }
fun liar2F(x: Int): Int { decreases { x }; return if (liar2F(x) == 0) 1 else 0 }
fun usesLoopF(x: Int): Int { requires { x > 0 }; ensures { r: Int -> loopsF(x) == loopsF(x) }; return 0 }
fun usesLoopNegT(x: Int): Int { ensures { r: Int -> r == 0 }; return 0 }
fun selfMeasureF(x: Int): Int { decreases { x }; ensures { r: Int -> selfMeasureF(x) == 4 }; return 3 }
fun selfMeasureT(x: Int): Int { decreases { x }; ensures { r: Int -> selfMeasureT(x) == 3 }; return 3 }

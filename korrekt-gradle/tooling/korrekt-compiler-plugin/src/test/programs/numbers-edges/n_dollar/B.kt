package f

import korrekt.*

// JVM: h(x) is 2, so usePkgF and mentionF claim something false. Both are true of `f$h` in A.kt.
fun h(x: Int): Int { return 2 }
fun usePkgF(x: Int): Int { ensures { r: Int -> r == 1 }; return h(x) }
fun usePkgT(x: Int): Int { ensures { r: Int -> r == 2 }; return h(x) }
fun mentionF(x: Int): Int { ensures { r: Int -> h(x) == 1 }; return 0 }

package p

import korrekt.*

private fun helper(x: Int): Int { return 2 }
fun useBF(x: Int): Int { ensures { r: Int -> r == 1 }; return helper(x) }
fun useBT(x: Int): Int { ensures { r: Int -> r == 2 }; return helper(x) }

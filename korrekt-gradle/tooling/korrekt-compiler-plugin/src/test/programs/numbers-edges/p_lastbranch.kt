package p

import korrekt.*

fun lastBranchF(n: Int): Int { decreases { if (n > 0) n else 0 }; return if (n <= 0) 0 else lastBranchF(n - 1) }

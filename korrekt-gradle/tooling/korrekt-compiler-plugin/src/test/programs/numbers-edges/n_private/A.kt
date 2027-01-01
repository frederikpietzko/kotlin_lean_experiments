package p

import korrekt.*

// Two private functions of one name in two files of a package. On the JVM each file calls its own: useAT(x) is 1, useBT(x) is 2, and
// useBF claims 1 where it returns 2. Both backends refuse the second `helper` as an overload, so no function here is proved.
private fun helper(x: Int): Int { return 1 }
fun useAT(x: Int): Int { ensures { r: Int -> r == 1 }; return helper(x) }

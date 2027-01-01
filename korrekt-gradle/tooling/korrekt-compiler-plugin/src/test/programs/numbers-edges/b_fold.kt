package b

import korrekt.*

fun foldF(): Int { ensures { r: Int -> r < 0 }; return 2147483647 + 1 }
fun fold2F(): Int { ensures { r: Int -> r > 0 }; return -Int.MIN_VALUE }
fun fold3F(): Int { ensures { r: Int -> r == 0 }; return 65536 * 65536 }
fun fold4F(): Long { ensures { r: Long -> r < 0L }; return Long.MAX_VALUE + 1L }

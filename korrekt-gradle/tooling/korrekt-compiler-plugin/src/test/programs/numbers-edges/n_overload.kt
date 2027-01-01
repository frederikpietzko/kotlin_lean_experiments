package n

import korrekt.*

fun ov(x: Int): Int { return 1 }
fun ov(x: Long): Int { return 2 }
fun ov(x: Int, y: Int): Int { return 3 }
fun Int.dbl(): Int { return 4 }
fun Long.dbl(): Int { return 5 }
val Int.half: Int get() = 6
val Long.half: Int get() = 7

fun useOv1F(x: Int): Int { ensures { r: Int -> r == 2 }; return ov(x) }
fun useOv1T(x: Int): Int { ensures { r: Int -> r == 1 }; return ov(x) }
fun useOv2F(x: Long): Int { ensures { r: Int -> r == 1 }; return ov(x) }
fun useOv2T(x: Long): Int { ensures { r: Int -> r == 2 }; return ov(x) }
fun useOv3F(x: Int): Int { ensures { r: Int -> r == 1 }; return ov(x, x) }
fun useDblF(x: Int): Int { ensures { r: Int -> r == 5 }; return x.dbl() }
fun useDblT(x: Long): Int { ensures { r: Int -> r == 5 }; return x.dbl() }
fun useHalfF(x: Int): Int { ensures { r: Int -> r == 7 }; return x.half }
fun useHalfT(x: Long): Int { ensures { r: Int -> r == 7 }; return x.half }
fun clauseOvF(x: Int): Int { ensures { r: Int -> ov(x) == 2 }; return 0 }
fun clauseOvT(x: Int): Int { ensures { r: Int -> ov(x) == 1 && ov(x.toLong()) == 2 && ov(x, x) == 3 }; return 0 }

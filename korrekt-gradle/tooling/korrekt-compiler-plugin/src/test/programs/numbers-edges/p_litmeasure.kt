package p

import korrekt.*

fun litMeasureF(n: Int): Int { decreases { 7 }; return if (n <= 0) 0 else litMeasureF(n - 1) }

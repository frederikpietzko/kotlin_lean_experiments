package h

import korrekt.*

fun subShort(x: Int): Int {
    ensures { r: Int -> r == -2147483647 }
    return 0 - Short.MAX_VALUE
}

fun subShortTrue(x: Int): Int {
    ensures { r: Int -> r == -32767 }
    return 0 - Short.MAX_VALUE
}

fun byteMin(x: Int): Int {
    requires { x == -1 }
    ensures { r: Int -> r == 2147483647 }
    return x - Byte.MIN_VALUE
}

fun byteMinTrue(x: Int): Int {
    requires { x == -1 }
    ensures { r: Int -> r == 127 }
    return x - Byte.MIN_VALUE
}

fun clauseShort(x: Int): Int {
    requires { x == 5 }
    ensures { r: Int -> r + Short.MAX_VALUE == 2147483647 }
    return 0
}

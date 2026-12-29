package bank.core

import korrekt.*

data class Link(val value: Int, val next: Link?)
fun size(list: Link?): Long { decreases { list }; ensures { r: Long -> r >= 0 }; if (list == null) return 0; val rest = size(list.next); return if (rest == Long.MAX_VALUE) rest else rest + 1 }
fun halves(n: Int): Int { var x = n; var k = 0; while (x > 0) { decreases { x / 1 }; invariant { k in 0..32 }; x = x / 2; if (k < 32) k++ }; return k }
fun rest(n: Int): Int { requires { n >= 0 }; var x = n; while (x > 9) { decreases { x / 10 }; x -= 10 }; return x }
/** The number in the measure says what the function would. */
fun last(list: Link?, n: Int): Int {
    requires { size(list) == n.toLong() }
    var x = list; var open = n; var r = 0
    while (x != null) { decreases { open }; invariant { size(x) == open.toLong() }; r = x.value; x = x.next; open-- }
    return r
}

package bank.core

import korrekt.*

data class Link(val value: Int, val next: Link?)
fun size(list: Link?): Long { decreases { list }; if (list == null) return 0; val rest = size(list.next); return if (rest == Long.MAX_VALUE) rest else rest + 1 }
fun called(list: Link?): Int { var x = list; while (x != null) { decreases { size(x) }; x = x.next }; return 0 } // ! a decreases measure cannot call functions
fun surely(list: Link?): Int { var x = list; while (x != null) { decreases { x!!.value }; x = x.next }; return 0 } // ! a decreases measure cannot call functions
fun recursive(list: Link?): Int { decreases { size(list) }; if (list == null) return 0; return recursive(list.next) } // ! a decreases measure cannot call functions

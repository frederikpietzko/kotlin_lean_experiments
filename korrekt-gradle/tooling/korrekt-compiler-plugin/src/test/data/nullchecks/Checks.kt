package bank.core

import korrekt.*

// A value that was checked for null can be used afterwards, but only as long as nothing has changed.

internal data class Link(val value: Int, val next: Link?)
internal class Node(var value: Int, var next: Node?)
internal fun cut(@Exclusive n: Node) { n.next = null }

// ---- remembered
internal fun second(list: Link?): Int { ensures { r: Int -> list == null || list.next == null || r == list.next.value }; if (list == null) return 0; val next = list.next; if (next == null) return 1; return next.value }
internal fun both(a: Link?, b: Link?): Int { ensures { r: Int -> a == null || b == null || r == a.value }; if (a == null || b == null) return 7; return if (b.value == 3) a.value else a!!.value }
internal fun three(a: Link?, b: Link?, c: Link?): Boolean { ensures { r: Boolean -> r == (a != null && b != null && c != null) }; if (a == null || b == null || c == null) return false; return a.value == a.value && b == b && c == c }
internal fun mixed(a: Link?, n: Int): Int { ensures { r: Int -> r == (if (a == null || n > 3) 0 else a.value) }; if (a == null || n > 3) return 0; return a.value }
internal fun borrowed(@Borrow n: Node): Int { @Borrow val next = n.next; if (next == null) return 0; return next.value }
internal fun afterChange(@Exclusive n: Node): Int { ensures { r: Int -> r == 0 && n.next == null }; if (n.next == null) return 0; cut(@Exclusive n); return if (n.next == null) 0 else 1 }

// ---- not valid any more
internal fun reassigned(list: Link?): Int { var x = list; if (x == null) return 0; x = x.next; return x!!.value }
internal fun inOneBranch(list: Link?, n: Int): Int { if (n > 0) { if (list == null) return 0 }; return list!!.value }
internal fun inLoop(list: Link?, n: Int): Int { var x = list; if (x == null) return 0; var i = 0; while (i < n) { decreases { n - i }; x = x!!.next; i++ }; return i }
internal fun afterLoop(list: Link?, n: Int): Int { var x = list; if (x == null) return 0; var i = 0; while (i < n) { decreases { n - i }; x = null; i++ }; return x!!.value }
internal fun cutOff(@Exclusive n: Node): Int { if (n.next == null) return 0; cut(@Exclusive n); return n.next!!.value }
internal fun setToNull(@Exclusive n: Node): Int { if (n.next == null) return 0; n.next = null; return n.next!!.value }
internal fun wrongOne(a: Link?, b: Link?): Int { if (a == null) return 0; return b!!.value }
internal fun onlyOne(a: Link?, b: Link?): Int { if (a == null && b == null) return 0; return a!!.value }
internal fun wrongWay(a: Link?, b: Link?): Int { ensures { r: Int -> r == 1 }; if (a == null || b == null) return 0; return 1 }

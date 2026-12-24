package bank.core

import korrekt.*

// Changes through borrowed names. A claim that ignores one of them must not be proved.

internal class Acc(var n: Int) { @Exclusive fun put(x: Int) { n = x }
    @Exclusive fun putBy(x: Int) { @Exclusive val me = this; me.n = x } }
internal class Box(var fixed: Acc, var other: Acc, var item: Acc?) {
    @Exclusive fun deep() { @Exclusive val x = fixed; x.put(1) }
    @Exclusive fun swap() { val x = fixed; fixed = other; other = x }
}
internal fun via(@Exclusive b: Box) { @Exclusive val x = b.fixed; @Exclusive val y = x; y.n = 5 }
internal fun viaOther(@Exclusive b: Box) { @Exclusive val x = b.other; x.n = 5 }

// ---- false claims
internal fun loopSets(@Exclusive b: Box) { ensures { b.fixed.n == old(b.fixed.n) }; @Exclusive val x = b.fixed; var i = 0; while (i < 3) { decreases { 3 - i }; x.n = 7; i++ } }
internal fun loopCalls(@Exclusive b: Box) { ensures { b.fixed.n == old(b.fixed.n) }; @Exclusive val x = b.fixed; var i = 0; while (i < 3) { decreases { 3 - i }; x.put(7); i++ } }
internal fun callBorrows(@Exclusive b: Box) { ensures { b.fixed.n == old(b.fixed.n) }; via(@Exclusive b) }
internal fun methodBorrows(@Exclusive b: Box) { ensures { b.fixed.n == old(b.fixed.n) }; b.deep() }
internal fun methodSwaps(@Exclusive b: Box) { ensures { b.fixed.n == old(b.fixed.n) }; b.swap() }
internal fun cursorMoves(@Exclusive b: Box): Int { ensures { r: Int -> r == old(b.fixed.n) }; @Borrow var c = b.fixed; var i = 0; while (i < 1) { decreases { 3 - i }; c = b.other; i++ }; return c.n }
internal fun loopBorrows(@Exclusive b: Box) { ensures { b.fixed.n == old(b.fixed.n) }; var i = 0; while (i < 3) { decreases { 3 - i }; @Exclusive val x = b.fixed; @Exclusive val y = x; y.putBy(7); i++ } }
internal fun nullablePart(@Exclusive b: Box) { ensures { b.item == null || old(b.item == null) || b.item!!.n == old(b.item!!.n) }; @Exclusive val x = b.item; if (x != null) x.putBy(3) }
internal fun lookedBefore(@Exclusive b: Box): Boolean { ensures { r: Boolean -> r }; @Borrow val x = b.fixed; val before = x.n; via(@Exclusive b); return b.fixed.n == before }
internal fun borrowedThis(@Exclusive a: Acc) { ensures { a.n == old(a.n) }; a.putBy(4) }
internal fun loopSwaps(@Exclusive b: Box) { ensures { b.fixed.n == old(b.fixed.n) }; var i = 0; while (i < 3) { decreases { 3 - i }; val t = b.fixed; b.fixed = Acc(3); b.other = t; i++ } }
internal fun tooMuch(@Exclusive b: Box) { ensures { b.fixed.n == 5 }; via(@Exclusive b) }

// ---- true claims
internal fun otherPart(@Exclusive b: Box) { ensures { b.fixed.n == old(b.fixed.n) }; viaOther(@Exclusive b) }
internal fun otherPartInLoop(@Exclusive b: Box) { ensures { b.fixed.n == old(b.fixed.n) }; @Exclusive val x = b.other; var i = 0; while (i < 3) { decreases { 3 - i }; x.n = 7; i++ } }
internal fun readBefore(@Exclusive b: Box): Int { ensures { r: Int -> r == old(b.fixed.n) && b.fixed.n == 9 }; @Exclusive val x = b.fixed; val o = x.n; x.n = 9; return o }
internal fun otherPartOfCall(@Exclusive b: Box) { ensures { b.other.n == old(b.other.n) }; via(@Exclusive b) }

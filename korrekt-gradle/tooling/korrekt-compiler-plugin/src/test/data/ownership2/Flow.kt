package bank.core

import korrekt.*

// The rules for owning and borrowing: each line with `// !` must be rejected with this message.

class Acc(var n: Int) {
    @Borrow fun get(): Int = n
    @Exclusive fun inc(by: Int): Int { n = by; return by }
    @Unique fun close(): Int { n = 0; return 1 }
    val half: Int get() = n / 2
}
class Node(val value: Int, var next: Node?)
class Box(var item: Acc?, val fixed: Acc, val other: Acc)
data class Data(var n: Int, val acc: Acc)
data class Flat(var n: Int)

fun both(@Exclusive a: Acc, @Exclusive b: Acc) { a.n = 1; b.n = 2 }
fun mix(@Exclusive a: Acc, @Borrow b: Acc): Int { a.n = 1; return b.n }
fun mixed(@Borrow b: Acc, @Exclusive a: Acc): Int { a.n = 1; return b.n }
fun part(@Exclusive b: Box, @Borrow a: Acc?): Int { b.fixed.n = 1; return if (a == null) 0 else a.n }
fun keep(@Unique a: Acc): Acc { a.n = 7; return a }
fun keepAndLook(@Unique a: Acc, @Borrow b: Acc): Int { a.n = 5; return b.n }
fun lookAndKeep(@Borrow b: Acc, @Unique a: Acc): Int { a.n = 5; return b.n }
fun clear(@Exclusive b: Box): Int { b.item = null; return 1 }
fun keepBox(@Unique b: Box): Box = b
fun add(@Exclusive a: Acc, n: Int): Int { a.n = n; return n }
fun look(@Borrow a: Acc?, n: Int): Int = if (a == null) n else a.n
fun lookAll(@Borrow b: Box): Int = b.fixed.n

// ---- what a function says about its parameters, and about `this`
fun says(a: Acc): Int = a.n // ! say what says does with 'a': @Borrow looks at it, @Exclusive changes it and gives it back, @Unique takes it over
class Says(var n: Int) { fun get(): Int = n } // ! say what get does with 'this'
fun Acc.says2(): Int = n // ! say what says2 does with 'this'
fun saysTwo(@Unique @Exclusive a: Acc): Int = a.n // ! @Exclusive and @Unique exclude each other
fun saysTwo2(@Borrow @Exclusive a: Acc): Int = a.n // ! @Borrow and @Exclusive exclude each other
fun annotated(@Unique x: Int): Int = x // ! @Unique is only for mutable objects, and kotlin.Int is immutable
fun annotated2(@Borrow x: Int): Int = x // ! @Borrow is only for mutable objects
@Exclusive fun Int.annotated3(): Int = this // ! @Exclusive is only for mutable objects
@Unique fun noThis(): Acc = Acc(1) // ! @Unique on a function describes 'this', but noThis has none

// ---- what it may do then
fun changesRead(@Borrow a: Acc) { a.n = 2 } // ! 'a' is only borrowed for looking, so it cannot be changed; declare it as '@Exclusive a'
fun changesPart(@Borrow b: Box) { b.fixed.n = 2 } // ! 'b' is only borrowed for looking, so 'b.fixed' cannot be changed
fun returnsRead(@Borrow a: Acc): Acc = a // ! 'a' is only borrowed, so it cannot be stored, returned or handed over; declare it as '@Unique a' if returnsRead should do this
fun storesRead(@Borrow a: Acc, @Exclusive b: Box) { b.item = a } // ! 'a' is only borrowed, so it cannot be stored
fun returnsLent(@Exclusive a: Acc): Acc = a // ! 'a' is only borrowed, so it cannot be stored
fun storesLent(@Exclusive a: Acc, @Exclusive b: Box) { b.item = a } // ! 'a' is only borrowed, so it cannot be stored
fun returnsPart(@Borrow b: Box): Acc = b.fixed // ! 'b' is only borrowed, so 'b.fixed' cannot be stored
class Self(var acc: Acc) { @Borrow fun acc(): Acc = acc } // ! annotate the function with @Unique if it should
class Changes(var n: Int) { @Borrow fun set() { n = 1 } } // ! 'this' is only borrowed for looking, so it cannot be changed; annotate the function with @Exclusive if it should
class Getter(var n: Int) { val next: Int get() { n++; return n } } // ! 'this' is only borrowed for looking
class Passes(var n: Int) { @Exclusive fun inc() { n = 1 }
    @Borrow fun set() { inc() } } // ! 'this' is only borrowed for looking
@Borrow fun Acc.set2() { inc(1) } // ! 'this' is only borrowed for looking
@Exclusive fun Acc.give(): Acc = this // ! 'this' is only borrowed, so it cannot be stored
@Exclusive fun Acc.close2(): Int = close() // ! 'this' is only borrowed, so it cannot be stored, returned or handed over; annotate the function with @Unique
fun changesBorrowed(@Borrow a: Acc): Int = add(@Exclusive a, 1) // ! 'a' is only borrowed for looking

// ---- what has to be written in front of an argument
fun unmarked(@Exclusive a: Acc): Int = add(a, 1) // ! add borrows this object and may change it: write '@Exclusive' in front of it
fun unmarked2(@Borrow a: Acc): Int = look(a, 1) // ! look borrows this object: write '@Borrow' in front of it
fun wrongMarker(@Exclusive a: Acc): Int = add(@Borrow a, 1) // ! add may change 'a': write '@Exclusive' instead of '@Borrow'
fun wrongMarker2(@Exclusive a: Acc): Int = look(@Exclusive a, 1) // ! look only looks at 'a': write '@Borrow' instead of '@Exclusive'
fun markedTake(@Unique a: Acc): Acc = keep(@Borrow a) // ! keep takes this object over, so it is not borrowed; leave out '@Borrow'
fun markedNew(@Unique a: Acc): Box = Box(null, a, @Exclusive a) // ! the new Box takes this object over
fun markedInt(@Exclusive a: Acc): Int = add(@Exclusive a, @Borrow a.n) // ! only mutable objects are borrowed, and kotlin.Int is immutable; leave out '@Borrow'
fun markedFresh(): Int = look(@Borrow Acc(1), 1) // ! a new object is not borrowed from anybody; leave out '@Borrow'
fun markedPart(@Exclusive a: Acc?): Int = look(@Borrow a ?: return 0, 1) // ! '@Borrow' only belongs to the first part of this argument
fun markedClause(@Borrow a: Acc): Int { requires { look(@Borrow a, 1) == 1 }; return 1 } // ! nothing is marked in it; leave out '@Borrow'
fun choice(@Borrow a: Acc, @Borrow b: Acc, c: Boolean): Int = look(if (c) a else b, 1) // ! look only borrows this object, and here it could be one of several
fun choiceForChange(@Exclusive a: Acc, @Exclusive b: Acc, c: Boolean): Int = add(if (c) a else b, 1) // ! add only borrows this object, and here it could be one of several
fun choiceOrNew(@Borrow a: Acc?): Int = look(a ?: Acc(1), 1) // ! look only borrows this object, and here it could be one of several

// ---- what has to be written in front of a local variable
fun takes(@Borrow b: Box): Int { val x = b.fixed; return x.n } // ! 'b' is only borrowed, so 'b.fixed' cannot be stored, returned or handed over; write '@Borrow' in front of 'x' if it should only look at it
fun takes2(@Exclusive b: Box): Int { val x = b.item; return lookAll(@Borrow b) + look(@Borrow x, 1) } // ! 'b' is incomplete here: 'x' took 'b.item' over in line 77 ('@Borrow' in front of 'x' would only look at it), and nothing has replaced it
fun takes3(@Exclusive b: Box): Int { val x = b.item; val y = b.item; b.item = null; return look(@Borrow x, 1) + look(@Borrow y, 1) } // ! 'x' took 'b.item' over
fun looksOnly(@Exclusive b: Box) { @Borrow val x = b.fixed; x.n = 3 } // ! 'x' is only borrowed for looking, so it cannot be changed; write '@Exclusive' in front of 'x' if it should
fun looksOnly2(@Exclusive b: Box): Int { @Borrow val x = b.fixed; return add(@Exclusive x, 1) } // ! 'x' is only borrowed for looking
fun looksOnly3(@Exclusive b: Box): Int { @Borrow val x = b; return add(@Exclusive x.fixed, 1) } // ! 'x' is only borrowed for looking, so 'b.fixed' cannot be changed
fun looksOnly4(@Exclusive b: Box) { @Borrow val x = b.fixed; @Exclusive val y = x; y.n = 1 } // ! 'x' is only borrowed for looking
fun returnsBorrow(@Unique b: Box): Acc { @Borrow val x = b.fixed; return x } // ! 'x' is only borrowed, so it cannot be stored, returned or handed over; leave out the marker in front of 'x' if it should take the object over
fun returnsBorrow2(@Unique b: Box): Acc { @Exclusive val x = b.fixed; return x } // ! 'x' is only borrowed, so it cannot be stored
fun storesBorrow(@Unique b: Box): Box { @Borrow val x = b.fixed; return Box(null, x, Acc(1)) } // ! 'x' is only borrowed, so it cannot be stored
fun takesFromBorrow(@Unique b: Box): Acc { @Borrow val x = b; val y = x.fixed; return y } // ! 'x' is only borrowed, so 'b.fixed' cannot be stored
fun exclusiveVar(@Exclusive b: Box): Int { @Exclusive var x = b.fixed; return x.n } // ! 'x' is borrowed for changing, which only a 'val' can do
fun exclusiveNew(): Int { @Exclusive val x = Acc(1); return x.n } // ! @Exclusive needs exactly one existing object, but this is a new object or a choice
fun exclusiveChoice(@Exclusive b: Box, c: Boolean): Int { @Exclusive val x = if (c) b.fixed else b.other; return x.n } // ! @Exclusive needs exactly one existing object
fun borrowedInt(@Borrow a: Acc): Int { @Borrow val n = a.n; return n } // ! only mutable objects are borrowed, and kotlin.Int is immutable; leave out the marker
fun wrongPlace(@Exclusive b: Box): Int { val x = @Borrow b.fixed; return x.n } // ! this object is handed over here, not borrowed; write '@Borrow' in front of 'x' instead
fun wrongPlace2(@Unique a: Acc, @Exclusive b: Box) { b.item = @Borrow a } // ! this object is handed over here, not borrowed; leave out '@Borrow'
fun twoMarkers(@Exclusive b: Box): Int { @Borrow @Exclusive val x = b.fixed; return x.n } // ! @Borrow and @Exclusive exclude each other

// ---- a change ends @Borrow
fun changed(@Exclusive b: Box): Int { @Borrow val x = b.fixed; b.fixed.n = 3; return x.n } // ! 'x' was borrowed from 'b.fixed', and this ended in line 96, where 'b.fixed.n' got a new value
fun changedPart(@Exclusive b: Box): Int { @Borrow val x = b; b.fixed.n = 3; return x.fixed.n } // ! 'x' was borrowed from 'b', and this ended
fun changedByCall(@Exclusive b: Box): Int { @Borrow val x = b.fixed; add(@Exclusive b.fixed, 1); return x.n } // ! 'x' was borrowed from 'b.fixed', and this ended in line 98, where add may have changed 'b.fixed'
fun changedByMethod(@Exclusive a: Acc): Int { @Borrow val x = a; a.inc(1); return x.n } // ! where inc may have changed 'a'
fun changedAround(@Exclusive b: Box): Int { @Borrow val x = b.item; clear(@Exclusive b); return look(@Borrow x, 1) } // ! where clear may have changed 'b'
fun replacedBelow(@Exclusive b: Box): Int { @Borrow val x = b.item; b.item = null; return look(@Borrow x, 1) } // ! where 'b.item' got a new value
fun handedOver(@Unique a: Acc): Int { @Borrow val x = a; keep(a); return x.n } // ! where 'a' was handed over
fun borrowedAgain(@Exclusive b: Box): Int { @Borrow val x = b.fixed; @Exclusive val y = b.fixed; y.n = 1; return x.n } // ! where 'y' borrowed 'b.fixed' for changing
fun changedInBranch(@Exclusive b: Box, c: Boolean): Int { @Borrow val x = b.item; if (c) { b.item = null }; return look(@Borrow x, 1) } // ! where 'b.item' got a new value
fun changedInLoop(@Exclusive b: Box, k: Int): Int { @Borrow val x = b.item; var i = 0; while (i < k) { decreases { k - i }; clear(@Exclusive b); i++ }; return look(@Borrow x, 1) } // ! where clear may have changed 'b'
fun chosen(@Exclusive b: Box, k: Boolean): Int { @Borrow val c = if (k) b.fixed else b.other; b.fixed.n = 5; return c.n } // ! 'c' was borrowed from 'b.fixed', and this ended
fun cursor(@Exclusive b: Box): Int { @Borrow var c: Acc = b.fixed; clear(@Exclusive b); return c.n } // ! 'c' was borrowed from 'b.fixed', and this ended
fun cursorChanges(@Exclusive n: Node): Int { @Borrow var c: Node? = n; while (c != null) { decreases { c }; c.next = null; c = null }; return 1 } // ! 'c' is only borrowed for looking, so it cannot be changed
fun joinedCursor(@Exclusive b: Box, k: Boolean): Int { @Borrow var c: Acc = b.fixed; if (k) c = b.other; b.other.n = 5; return c.n } // ! 'c' was borrowed from 'b.other', and this ended
fun joinedCursor2(@Exclusive b: Box, k: Boolean): Int { @Borrow var c: Acc = b.fixed; if (k) c = b.other; b.fixed.n = 5; return c.n } // ! 'c' was borrowed from 'b.fixed', and this ended
fun cursorInLoop(@Exclusive b: Box): Int { @Borrow var c: Acc = b.other; var i = 0; var s = 0; while (i < 3) { decreases { 3 - i }; b.fixed.n = i; s = c.n; c = b.fixed; i++ }; return s } // ! 'c' was borrowed from 'b.fixed', and this ended
fun copyOfCursor(@Exclusive b: Box): Int { @Borrow var c: Acc = b.fixed; @Borrow val d = c; c = b.other; b.fixed.n = 5; return d.n } // ! 'd' was borrowed from 'b.fixed', and this ended
fun outOfBlock(c: Boolean): Int { @Borrow var x: Acc? = null; if (c) { val y = Acc(1); x = y }; return look(@Borrow x, 1) } // ! 'x' was borrowed from a variable that only exists in a block

// ---- any use of the original ends @Exclusive
fun usedMeanwhile(@Exclusive b: Box): Int { @Exclusive val x = b.fixed; val r = b.fixed.n; x.n = 3; return r } // ! 'x' was borrowed from 'b.fixed', and this ended in line 116, where 'b.fixed.n' was used
fun usedByCall(@Exclusive b: Box): Int { @Exclusive val x = b.fixed; val r = lookAll(@Borrow b); x.n = 3; return r } // ! where lookAll borrowed 'b'
fun usedByMethod(@Exclusive a: Acc): Int { @Exclusive val x = a; val r = a.get(); x.n = 3; return r } // ! where get borrowed 'a'
fun usedByGetter(@Exclusive a: Acc): Int { @Exclusive val x = a; val r = a.half; x.n = 3; return r } // ! 'x' was borrowed from 'a', and this ended
fun borrowedMeanwhile(@Exclusive b: Box): Int { @Exclusive val x = b.fixed; @Borrow val y = b.fixed; x.n = 3; return y.n } // ! where 'y' borrowed 'b.fixed'
fun twoExclusive(@Exclusive b: Box): Int { @Exclusive val x = b.fixed; @Exclusive val y = b.fixed; y.n = 3; return x.n } // ! where 'y' borrowed 'b.fixed' for changing
fun borrowOfBorrow(@Exclusive b: Box): Int { @Exclusive val x = b.fixed; @Borrow val y = x; val r = b.fixed.n; return r + y.n } // ! 'y' was borrowed from 'b.fixed', and this ended
fun borrowOfBorrow3(@Exclusive b: Box): Int { @Borrow val x = b; @Borrow val y = x.fixed; b.other.n = 1; return y.n } // ! 'y' was borrowed from 'b.fixed', and this ended
fun borrowOfBorrow2(@Exclusive b: Box): Int { @Exclusive val x = b.fixed; @Borrow val y = x; x.n = 1; return y.n } // ! 'y' was borrowed from 'b.fixed', and this ended
fun nestedExclusive(@Exclusive b: Box): Int { @Exclusive val x = b; @Exclusive val y = x.fixed; val r = b.fixed.n; y.n = 1; return r } // ! 'y' was borrowed from 'b.fixed', and this ended
fun nestedExclusive2(@Exclusive b: Box): Int { @Exclusive val x = b; @Exclusive val y = x.fixed; x.fixed.n = 1; y.n = 1; return 1 } // ! 'y' was borrowed from 'b.fixed', and this ended

// ---- the same object twice in one call
fun sameTwice(@Exclusive a: Acc) { both(@Exclusive a, @Exclusive a) } // ! both may change 'a', but also gets it as another argument
fun sameByName(@Exclusive a: Acc) { @Exclusive val b = a; both(@Exclusive a, @Exclusive b) } // ! 'b' was borrowed from 'a', and this ended
fun sameByName2(@Exclusive a: Acc) { @Exclusive val b = a; both(@Exclusive b, @Exclusive a) } // ! 'a' is still needed here, but in line 131, both borrowed 'a'
fun changeAndRead(@Exclusive a: Acc): Int = mix(@Exclusive a, @Borrow a) // ! mix may change 'a'
fun readAndChange(@Exclusive a: Acc): Int = mixed(@Borrow a, @Exclusive a) // ! mixed may change 'a'
fun wholeAndPart(@Exclusive b: Box): Int = part(@Exclusive b, @Borrow b.fixed) // ! part may change 'b', but also gets 'b.fixed', which is not separate from it
fun byCursor(@Exclusive b: Box): Int { @Borrow var c: Acc = b.fixed; return mix(@Exclusive b.fixed, @Borrow c) } // ! mix may change 'b.fixed', but also gets
fun byThis(@Exclusive a: Acc): Int = a.with(@Borrow a) // ! with may change 'a', but also gets it as another argument
@Exclusive fun Acc.with(@Borrow b: Acc): Int { n = 1; return b.n }
fun byWhole(@Exclusive b: Box): Int { @Borrow val x = b; return mix(@Exclusive b.fixed, @Borrow x.other) } // ! mix may change 'b.fixed', but also gets 'b.other' by way of 'x', which borrows 'b'
fun argumentChanges(@Exclusive a: Acc): Int = add(@Exclusive a, add(@Exclusive a, 1)) // ! 'a' is still needed here, but in line 139, add may have changed 'a'
fun argumentReplaces(@Exclusive b: Box): Int { @Exclusive val x = b.item; return if (x != null) mix(@Exclusive x, Acc(clear(@Exclusive b))) else 0 } // ! is still needed here
fun argumentReplaces2(@Exclusive b: Box, c: Boolean): Int = look(@Borrow b.item, if (c) { b.item = null; 5 } else 3) // ! 'b.item' is still needed here
fun thisChanges(@Exclusive a: Acc): Int = a.inc(a.inc(1)) // ! 'a' is still needed here, but in line 142, inc may have changed 'a'

// ---- handing over
fun useAfter(): Int { val a = Acc(1); keep(a); return a.n } // ! 'a' was handed over in line 145, so it cannot be used any more
fun useAfterMethod(): Int { val a = Acc(1); a.close(); return a.n } // ! 'a' was handed over in line 146, so it cannot be used any more
fun handedTwice(): Box { val a = Acc(1); return Box(null, a, a) } // ! 'a' was handed over
fun inLoop(@Unique a: Acc): Int { var i = 0; while (i < 2) { decreases { 2 - i }; keep(a); i++ }; return i } // ! 'a' was handed over
fun beforeBreak(@Unique a: Acc, k: Int): Int { var i = 0; while (i < 3) { decreases { 3 - i }; if (i == k) { keep(a); break }; i++ }; return a.n } // ! 'a' was handed over
fun inBranch(@Unique a: Acc, c: Boolean): Int { if (c) keep(a); return a.n } // ! 'a' was handed over
fun cycle(@Unique n: Node): Node { n.next = n; return n } // ! 'n' was handed over in line 151, while it is still needed
fun moveThenRead(@Unique a: Acc): Int = keepAndLook(a, @Borrow a) // ! 'a' was handed over
fun readThenMove(@Unique a: Acc): Int = lookAndKeep(@Borrow a, a) // ! 'a' is still needed here, but in line 153, 'a' was handed over
fun partOfMoved(@Unique b: Box): Int { @Borrow val x = b.item; val c = keepBox(b); return if (x != null) x.n else 0 } // ! 'x' was borrowed from 'b.item', and this ended
fun toVariable(@Unique a: Acc): Int { val b = a; return a.n } // ! 'b' took 'a' over in line 155 ('@Borrow' in front of 'b' would only look at it), so it cannot be used any more
fun toVariable2(@Unique a: Acc): Int { var b = Acc(1); b = a; return a.n } // ! 'b' took 'a' over
fun byElvis(@Unique a: Acc?): Int { val b = a ?: Acc(1); return look(@Borrow a, 1) } // ! 'b' took 'a' over
fun getHalf(@Unique a: Acc): Int { keep(a); return a.half } // ! 'a' was handed over

// ---- places that stay empty
fun notReplaced(@Exclusive b: Box): Acc? = b.item // ! 'b' goes back to the caller here, but 'b.item' was handed over
fun notReplacedEarly(@Exclusive b: Box, c: Boolean): Acc? { val x = b.item; if (c) return x; b.item = null; return null } // ! 'b' goes back to the caller here, but 'x' took 'b.item' over
fun notReplacedByName(@Exclusive b: Box): Acc? { @Exclusive val x = b; return x.item } // ! 'b' goes back to the caller here
fun incomplete(@Unique b: Box): Int { val x = keep(b.fixed); return clear(@Exclusive b) } // ! 'b' is incomplete here: 'b.fixed' was handed over
fun incomplete2(@Unique b: Box): Box { val x = b.fixed; return b } // ! 'b' is incomplete here
fun incomplete3(@Unique b: Box): Int { val x = b.fixed; @Borrow val c = b; return c.other.n } // ! 'b' is incomplete here

// ---- contracts, `==` and copy()
fun contractChanges(@Exclusive a: Acc): Int { ensures { r: Int -> keep(a).n == r }; return a.n } // ! a contract can only look at objects, and keep may change or keep 'a'
fun contractAboutMoved(@Unique a: Acc): Int { ensures { r: Int -> r == a.n }; return a.n } // ! a was handed over to contractAboutMoved, so 'ensures' can only talk about old(a)
fun changeInContract(@Exclusive a: Acc): Int { requires { a.n++ == 0 }; return 1 } // ! a contract can only look at objects, not change them
fun createInContract(): Int { requires { look(Acc(1), 2) == 1 }; return 1 } // ! a contract cannot create or hand over mutable objects
fun borrowInContract(@Exclusive b: Box): Int { @Borrow val x = b.fixed; b.fixed.n = 1; var i = 0; while (i < 1) { decreases { 1 - i }; invariant { x.n == 1 }; i++ }; return i } // ! 'x' was borrowed from 'b.fixed', and this ended
fun oldOutside(@Borrow a: Acc): Int = old(a.n) // ! old() is only meant for 'ensures' and 'invariant'
fun oldInRequires(@Borrow a: Acc): Int { requires { old(a.n) == 1 }; return a.n } // ! old() is only meant for 'ensures' and 'invariant'
fun oldResult(@Borrow a: Acc): Int { ensures { r: Int -> old(r) == 1 }; return a.n } // ! old() is the value when the function was called, and r did not exist then
fun oldLocal(k: Int): Int { val n = k / 2; var i = 0; while (i < 1) { decreases { 1 - i }; invariant { old(n) == n }; i++ }; return i } // ! and n did not exist then
fun oldOld(@Borrow a: Acc): Int { ensures { r: Int -> old(old(a.n)) == r }; return a.n } // ! old() inside of old()
fun identity(@Borrow a: Acc, @Borrow b: Acc): Boolean = a == b // ! '==' asks whether this is the same object
fun copyShares(@Borrow d: Data): Data = d.copy(n = 1) // ! copy() would share the mutable object 'acc'
class Twice(a: Acc) { var x = a; var y = a } // ! 'a' was handed over
class TwiceInside(a: Acc) { var x: Acc = a; var y: Acc = x } // ! a property cannot start with a mutable object that another property already has

// ---- objects without a name
fun nowhere(): Int { Acc(1).n = 2; return 1 } // ! this object is changed, but not stored anywhere
fun nowhere2(@Exclusive a: Acc, @Exclusive b: Acc, c: Boolean) { (if (c) a else b).n = 2 } // ! this object is changed, but not stored anywhere
fun nowhere3(@Exclusive a: Acc?, @Exclusive b: Acc?) { (a ?: b)?.n = 2 } // ! this object can only be looked at here, because it comes from a choice
fun replaceAll(@Exclusive b: Swap): Int { b.one = Acc(9); return 4 }
class Swap(var one: Acc, var two: Acc)
fun targetReplaced2(@Exclusive b: Swap) { b.one.n = replaceAll(@Exclusive b) } // ! 'b.one' was replaced in line 190, while it is still needed; do this in two steps
fun targetReplaced3(@Exclusive b: Swap) { b.one.n += replaceAll(@Exclusive b) } // ! 'b.one' was replaced in line 191, while it is still needed
fun targetReplaced4(@Exclusive b: Swap): Int = b.one.inc(replaceAll(@Exclusive b)) // ! 'b.one' is still needed here, but in line 192, replaceAll may have changed 'b'
fun cursorMoved(@Borrow b: Swap, @Borrow d: Swap, y: Int): Int { @Borrow var c = b; return look(@Borrow c.one, if (y > 1) { c = d; 1 } else 2) } // ! 'c.one' was replaced in line 193, while it is still needed
fun safeChain(@Unique b: Deep) { b.box?.item?.n = 1 } // ! this object can only be looked at here, because it comes from a choice or a chain of '?.'
class Deep(var box: Box?)
fun contractBorrows(@Exclusive a: Acc, c: Boolean): Int { requires { if (c) { @Exclusive val x = a; x.n == 1 } else true }; return a.n } // ! a contract can only look at objects, not change them
fun contractTakes(@Unique a: Acc, c: Boolean): Int { requires { if (c) { val x = a; x.n == 1 } else true }; return a.n } // ! a contract cannot create or hand over mutable objects
fun contractSets(@Exclusive a: Acc, c: Boolean): Int { requires { if (c) { a.n = 1; true } else true }; return a.n } // ! a contract can only look at objects, not change them
fun targetReplaced(@Exclusive b: Box, c: Boolean) { b.item!!.n = if (c) { b.item = null; 5 } else { b.item = null; 3 } } // ! 'b.item' was replaced in line 199, while it is still needed; do this in two steps

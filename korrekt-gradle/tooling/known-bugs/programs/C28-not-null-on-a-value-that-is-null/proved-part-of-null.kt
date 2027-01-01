package kb.c28
import korrekt.*

data class L(val v: Int)

// `a!!.v` in a branch in which `a` is known to be null: a part is read from the `!!`.
// TRUE on the JVM, and proved today: no call that keeps the `requires` runs the branch. partOfNull(L(3)) is 0.
// It is here because the change for this entry in patches/further-trials.patch writes `().v` for it, which is an internal
// error. patches/last-trials.patch corrects that.
fun partOfNull(a: L?): Int {
    requires { a != null }
    ensures { r: Int -> r == 0 }
    if (a == null) return a!!.v
    return 0
}

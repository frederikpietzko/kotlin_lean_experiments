package kb.c18
import korrekt.*

// `return` out of the lambda of `repeat`: a loop that counts, and that ends when it has counted.
// TRUE on the JVM, and proved today: find(10) is 4, find(100000) is null.
// It is here because the change for this entry in patches/further-trials.patch takes this loop for one that only `return`
// leaves, and rejects this function. patches/last-trials.patch corrects that.
fun find(n: Int): Int? {
    ensures { r: Int? -> r == null || r * r > n && r in 0..99 }
    repeat(100) { if (it * it > n) return it }
    return null
}

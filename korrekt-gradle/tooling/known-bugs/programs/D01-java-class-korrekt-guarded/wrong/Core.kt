package kb.d01
import korrekt.requires
import korrekt.ensures
import korrekt.old
import korrekt.Exclusive

// TRUE on the JVM as long as one thread at a time uses a Counter: inc() counts up to 2000000 and stays there.
class Counter(var count: Int) {
    @Exclusive fun inc(): Int {
        ensures { r: Int -> count == r && r == (if (old(count) < 2000000) old(count) + 1 else old(count)) }
        if (count < 2000000) count++
        return count
    }
}

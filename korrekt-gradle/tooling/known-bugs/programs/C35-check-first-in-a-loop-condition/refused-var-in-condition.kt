package kb.c35
import korrekt.*

data class Lim(val v: Int) { init { require(v >= 0 && v <= 10) } }

// The condition of the loop declares a `var`. TRUE on the JVM: zero(3) is 0 (the condition is false at once: 2 > 5 is false).
// Refused today, with the message of R06 ("only 'val' is allowed inside a contract clause").
// With patches/further-trials.patch that refusal is gone, and the program ends in the internal error of this entry.
fun zero(n: Int): Int {
    requires { n >= 0 && n <= 3 }
    ensures { r: Int -> r == 0 }
    var j = 0
    while (run { var m = Lim(1); m = Lim(2); m.v } > j + 5) { decreases { 10 - j }; invariant { j == 0 }; j = j + 1 }
    return j
}

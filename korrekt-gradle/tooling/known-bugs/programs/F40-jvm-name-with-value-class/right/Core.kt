package kb.f40
import korrekt.*

@JvmInline value class Meters(val m: Int) { init { require(m >= 0) } }

// TRUE on the JVM, and proved today: without '@JvmName' Java cannot write the name of the function (depth-<hash>), so every
// caller is Kotlin code, which makes a Meters with its constructor. other.depth() is 5.
fun depth(m: Meters): Int { ensures { r: Int -> r >= 0 }; return m.m }

// '@JvmName' on a function that takes no value class changes nothing for a proof. plain(-5) is 1.
@JvmName("simple") fun plain(x: Int): Int { ensures { r: Int -> r == 1 }; return 1 }

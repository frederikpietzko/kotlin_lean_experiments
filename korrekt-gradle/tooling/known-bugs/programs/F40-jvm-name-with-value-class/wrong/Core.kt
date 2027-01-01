package kb.f40
import korrekt.*

@JvmInline value class Meters(val m: Int) { init { require(m >= 0) } }
@JvmInline value class Wrapped(val inner: Meters)

// A function that takes a value class has a name on the JVM that Java cannot write. '@JvmName' gives it one that Java can
// write, and Java then calls it with a plain number that the init block of Meters never saw.
// FALSE on the JVM: other.depth(), which is CoreKt.depth(-5) in Java, is -5.
@JvmName("depth") fun depth(m: Meters): Int { ensures { r: Int -> r >= 0 }; return m.m }

// FALSE on the JVM: other.below(), which is CoreKt.ofMeters(-5), is true; other.inner(), which is CoreKt.inner(-5), is -5.
@JvmName("ofMeters") fun Meters.below(): Boolean { ensures { r: Boolean -> !r }; return m < 0 }
@JvmName("inner") fun inner(w: Wrapped): Int { ensures { r: Int -> r >= 0 }; return w.inner.m }

package breaker.core

import korrekt.*

/** Status codes from [first] to [last] are failures. */
public fun statusFrom(first: Int, last: Int): @Portable (Int) -> Boolean {
    ensures { f: (Int) -> Boolean -> first > last || f(first) && f(last) && (last == Int.MAX_VALUE || !f(last + 1)) }
    return { it in first..last }
}

/** What [a] or [b] calls a failure. */
public fun anyOf(@Trusted a: @Portable (Int) -> Boolean, @Trusted b: @Portable (Int) -> Boolean): @Portable (Int) -> Boolean = { a(it) || b(it) }

/** A law. Nobody calls it, but it is proved for every [status]. A contract of [anyOf] could only talk about certain ones. */
internal fun anyOfLaw(a: @Portable (Int) -> Boolean, b: @Portable (Int) -> Boolean, status: Int) {
    ensures { anyOf(a, b)(status) == (a(status) || b(status)) }
}

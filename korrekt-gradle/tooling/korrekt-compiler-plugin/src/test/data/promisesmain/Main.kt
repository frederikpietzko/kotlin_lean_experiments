package difftest

import bank.core.*
import korrekt.*

fun attempt(name: String, body: () -> Any?) = println("$name: " + try { body() } catch (e: Throwable) { e::class.simpleName + generateSequence(e.cause) { it.cause }.joinToString("") { " <- " + it::class.simpleName } })
class Mine : Exception()
fun endless(n: Int): Int = endless(n + 1) + 1

fun main() {
    val g = Guarded(Meter(1, { if (it == 9) throw Mine() else it * 2 }))
    attempt("works") { g.change { it.tick() } }
    attempt("own exception") { g.change { it.tick(); throw Mine() } } // `tick` was finished, so the meter is fine
    attempt("still usable") { g.look { it.last } }
    val h = Guarded(Meter(2, { if (it == 3) throw Mine() else it * 2 }))
    attempt("broken promise") { h.change { it.tick() } }
    attempt("not usable") { h.change { it.tick() } }
    attempt("not even for looking") { h.look { it.last } }
    attempt("function") { ask(1) { throw Mine() } }
    attempt("through another function") { ask(1, askLater { throw Mine() }) }
    attempt("in a contract") { ask(1) { it } }
    attempt("inline") { inPlace(9) }
    attempt("halves") { both({ 1 }, { throw Mine() }) }
    attempt("endless") { ask(1, ::endless) }
}

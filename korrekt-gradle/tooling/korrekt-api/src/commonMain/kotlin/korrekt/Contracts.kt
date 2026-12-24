package korrekt

/*
 * The contract language. Every function is an empty inline function, so code compiles and behaves the same without the
 * compiler plugin. With the plugin, clauses in a verified package are proved and then removed from the compiled code.
 * Clauses must come first in a function or loop body, and are read over unbounded integers.
 */

/** What callers must guarantee. */
public inline fun requires(predicate: () -> Boolean) {}

/** What the function guarantees for its result, for example `ensures { r: Int -> r >= 0 }`. */
public inline fun <T> ensures(predicate: (T) -> Boolean) {}

/** What holds before every iteration of the enclosing loop. */
public inline fun invariant(predicate: () -> Boolean) {}

/** Termination measure: an `Int` or `Long` that shrinks towards zero, or a value of a recursive core type. */
public inline fun decreases(measure: () -> Any?) {}

/** What the function guarantees when it returns, for functions without a result: `ensures { counter.n == old(counter.n) + 1 }`. */
public inline fun ensures(predicate: () -> Boolean) {}

/**
 * The value of an expression when the function was called. Only for contracts: in `ensures`, a parameter that the function
 * may change stands for its state afterwards, so `old(account.balance)` is needed to talk about the state before.
 */
public inline fun <T> old(value: T): T = value

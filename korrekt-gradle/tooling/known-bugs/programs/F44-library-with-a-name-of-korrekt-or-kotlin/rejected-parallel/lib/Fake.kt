package korrekt

// A library of the build: another module, compiled on its own and without korrekt. It declares a function with the full name
// korrekt.parallel. It has one parameter more than korrekt's, and it runs its first function twice.
fun <A, B, R> parallel(first: () -> A, second: () -> B, combine: (A, B) -> R, again: Int): R { first(); return combine(first(), second()) }

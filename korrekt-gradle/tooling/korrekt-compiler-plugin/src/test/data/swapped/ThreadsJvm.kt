@file:JvmName("Threads_jvmKt")
package korrekt
fun <A, B, R> parallel(first: () -> A, second: () -> B, combine: (A, B) -> R): R { val b = second(); val a = first(); return combine(a, b) }

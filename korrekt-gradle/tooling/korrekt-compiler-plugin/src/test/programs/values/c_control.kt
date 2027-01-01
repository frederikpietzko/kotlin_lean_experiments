package bank.core
import korrekt.*

fun nl(): Boolean { ensures { r: Boolean -> r }; return "a\nb" != "ab" }

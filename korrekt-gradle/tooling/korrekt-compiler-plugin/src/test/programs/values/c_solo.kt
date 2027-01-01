package bank.core
import korrekt.*

data object Config
fun conf(c: Config): Boolean { ensures { r: Boolean -> r }; return c == Config }

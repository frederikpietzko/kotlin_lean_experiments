package gl

import korrekt.*

var hidden: Int = 0
val tick: Int get() { hidden = hidden + 1; return hidden }
fun sameF(): Boolean { ensures { r: Boolean -> r }; return tick == tick }

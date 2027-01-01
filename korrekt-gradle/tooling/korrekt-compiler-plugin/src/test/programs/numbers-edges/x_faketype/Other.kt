typealias I = Int

object kotlin { data class Int(val v: I) { operator fun plus(o: Int): Int = this } }

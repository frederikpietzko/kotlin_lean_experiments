package bank.core

enum class Level { LOW, HIGH }

fun higher(a: Level, b: Level): Boolean = a > b

fun same(x: Int): Int = x
fun same(x: Long): Long = x

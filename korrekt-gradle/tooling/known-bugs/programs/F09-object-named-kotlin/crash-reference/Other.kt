// Not in the core, and in no package: an object named `kotlin`.
object kotlin {
    fun require(value: Boolean) { throw IllegalStateException("not Kotlin's require") }
    fun run(block: () -> Int): Int = 42
}

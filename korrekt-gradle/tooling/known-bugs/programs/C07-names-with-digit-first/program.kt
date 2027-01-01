package kb.c07
import korrekt.*

data class `1x`(val `2y`: Int, val `größe`: Int)

// TRUE on the JVM: `3f`(`1x`(3, 4), 0) is 3.
fun `3f`(`4p`: `1x`, k: Int): Int {
    ensures { r: Int -> r == `4p`.`2y` }
    val `5l` = `4p`.`2y`
    return `5l`
}

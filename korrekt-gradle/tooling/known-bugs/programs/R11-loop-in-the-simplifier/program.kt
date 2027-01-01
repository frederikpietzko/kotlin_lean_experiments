package kb.r11
import korrekt.*

// TRUE on the JVM: match writes `own` and leaves `other` alone, and it returns quantity, so quantity - r is 0.
// Book().submit(true, 5) is 5; wanted(true) is 0 before it and 5 behind it, wanted(false) is 0 before it and behind it.
class Side(val buying: Boolean) {
    var best: Int = 0
    var size: Int = 0
    init { require(this.best >= 0 && this.size in 0..1000) }
}

/** Is lent both sides for changing. */
internal fun match(@Exclusive own: Side, @Exclusive other: Side, quantity: Int): Int {
    requires { own.buying != other.buying && quantity in 1..1000 && own.best <= 1000000 }
    ensures { r: Int -> r in 0..quantity }
    ensures { r: Int -> own.best == old(own.best) + r && other.best == old(other.best) - (quantity - r) }
    own.best += quantity
    return quantity
}

class Book {
    private val purchases: Side = Side(true)
    private val sales: Side = Side(false)
    init { require(purchases.buying && !sales.buying) }

    @Exclusive fun submit(buying: Boolean, quantity: Int): Int {
        ensures { r: Int -> r < 0 || wanted(buying) == old(wanted(buying)) + r && wanted(!buying) == old(wanted(!buying)) - (quantity - r) }
        if (quantity !in 1..1000) return -1
        if ((if (buying) purchases.best else sales.best) > 1000000) return -1
        return if (buying) match(@Exclusive purchases, @Exclusive sales, quantity) else match(@Exclusive sales, @Exclusive purchases, quantity)
    }

    @Borrow fun wanted(buying: Boolean): Int {
        ensures { r: Int -> r >= 0 }
        return if (buying) purchases.best else sales.best
    }
}

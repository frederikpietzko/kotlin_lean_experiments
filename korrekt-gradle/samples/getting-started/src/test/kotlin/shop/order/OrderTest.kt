package shop.order

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

/** What the proof does not say: that the rules are the ones we want, and that unverified code cannot get around them. */
class OrderTest {
    @Test fun `an order can be paid in parts and shipped`() {
        var order: Order = Draft
        for (c in listOf(Place(100), Pay(40), Pay(60), Ship)) order = (decide(order, c) as Accepted).order
        assertEquals(Shipped(100), order)
    }

    @Test fun `ordinary code cannot create an overpaid order`() {
        assertThrows(IllegalArgumentException::class.java) { Placed(total = 100, paid = 101) }
        assertThrows(IllegalArgumentException::class.java) { Placed(total = 100, paid = 0).copy(paid = -1) }
    }
}

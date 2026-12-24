package bill.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Examples of the intended behaviour, and what unverified code gets to see. Runs on the JVM and as native code. */
class BillTest {
    private fun after(vararg events: Event) = events.fold(Bill()) { bill, event -> reduce(bill, event) }

    @Test fun splitsWithoutLosingACent() {
        val bill = after(Digit(1), Digit(0), Digit(0), Digit(0), MorePeople) // 10.00 for three, 10 % tip
        assertEquals(Bill(total = 1000, tipPercent = 10, people = 3), bill)
        assertEquals(Split(tip = 100, share = 366, oneCentMore = 2), split(bill))
    }

    @Test fun ignoresDigitsBeyondTheMaximum() = assertEquals(9_999_999, after(*Array(12) { Digit(9) }).total)

    /** True for every bill, but the prover did not find a proof for the general statement. So these are examples, for every number of people and every tip. */
    @Test fun minusUndoesPlus() {
        for (people in 1 until MAX_PEOPLE) Bill(people = people).let { assertEquals(it, reduce(reduce(it, MorePeople), FewerPeople)) }
        for (tip in 0 until MAX_TIP step 5) Bill(tipPercent = tip).let { assertEquals(it, reduce(reduce(it, MoreTip), LessTip)) }
    }

    @Test fun ordinaryCodeCannotCreateAnInvalidState() {
        assertFailsWith<IllegalArgumentException> { Bill(tipPercent = 3) }
        assertFailsWith<IllegalArgumentException> { Bill().copy(people = 0) }
        assertFailsWith<IllegalArgumentException> { Digit(10) }
    }
}

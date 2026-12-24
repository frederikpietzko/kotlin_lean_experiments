package billing.app;

import static org.junit.jupiter.api.Assertions.*;

import billing.core.Installments;
import billing.core.Plan;
import billing.core.Split;
import billing.core.Vat;
import billing.core.VatRate;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** Which guarantees of the core survive when the caller is Java. */
class InteropTest {
    @Test void rendersAnInvoice() {
        assertEquals("""
            net       109.24
            VAT        20.75  (19 %)
            total     129.99
            3 x 10.84 + 9 x 10.83
            """, Invoice.render(129_99, VatRate.STANDARD, 12));
    }

    @Test void paymentsAddUp() {
        var plan = Installments.plan(100, 7);
        assertEquals(100, IntStream.range(0, 7).mapToLong(i -> Installments.payment(plan, i)).sum());
    }

    /** No contract can know the legal VAT rates, and none says what a payment outside of the plan is. */
    @Test void factsTheProofsDoNotCover() {
        assertArrayEquals(new int[] {19, 7, 0}, Arrays.stream(VatRate.values()).mapToInt(VatRate::percent).toArray());
        var plan = Installments.plan(100, 7);
        assertEquals(0, Installments.payment(plan, -1));
        assertEquals(0, Installments.payment(plan, 7));
    }

    @Test void initChecksRunForJavaToo() {
        assertThrows(IllegalArgumentException.class, () -> new Split(-1, 0, VatRate.EXEMPT));
        assertThrows(IllegalArgumentException.class, () -> new Plan(100, 7, 100, 0));
    }

    /** Java can pass null where Kotlin does not allow it. The compiled null checks of public functions stop that. */
    @Test void nullIsRejectedAtTheBoundary() {
        assertThrows(NullPointerException.class, () -> Vat.splitGross(100, null));
        assertThrows(NullPointerException.class, () -> new Split(1, 1, null));
    }

    /** Kotlin's `internal` is public in the class file. Only `@JvmSynthetic` keeps such a function out of javac's sight. */
    @Test void internalFunctionsNeedJvmSynthetic() {
        var internal = Arrays.stream(Installments.class.getMethods()).filter(m -> m.getName().equals("sumOfPayments")).findFirst().orElseThrow();
        assertTrue(Modifier.isPublic(internal.getModifiers()));
        assertTrue(internal.isSynthetic());
    }
}

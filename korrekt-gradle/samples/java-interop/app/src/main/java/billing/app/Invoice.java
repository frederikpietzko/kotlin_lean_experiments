package billing.app;

import billing.core.Installments;
import billing.core.OutOfRange;
import billing.core.Split;
import billing.core.Vat;
import billing.core.VatRate;

/** Plain Java on top of the verified core. */
final class Invoice {
    private Invoice() {}

    static String render(long gross, VatRate rate, int payments) {
        // Kotlin's sealed interface is sealed for Java too: javac rejects this switch if a case is missing.
        return switch (Vat.splitGross(gross, rate)) {
            case Split split -> """
                net   %10s
                VAT   %10s  (%d %%)
                total %10s
                %s""".formatted(euros(split.getNet()), euros(split.getVat()), split.getRate().percent(), euros(gross), payments(gross, payments));
            case OutOfRange error -> "cannot bill " + euros(error.getGross()) + "\n";
        };
    }

    private static String payments(long gross, int count) {
        var plan = Installments.plan(gross, count);
        if (plan == null) return "no payment plan\n";
        var higher = plan.getLarger() == 0 ? "" : plan.getLarger() + " x " + euros(plan.getBase() + 1) + " + ";
        return higher + (count - plan.getLarger()) + " x " + euros(plan.getBase()) + "\n";
    }

    private static String euros(long cents) {
        return "%s%d.%02d".formatted(cents < 0 ? "-" : "", Math.abs(cents / 100), Math.abs(cents % 100));
    }
}

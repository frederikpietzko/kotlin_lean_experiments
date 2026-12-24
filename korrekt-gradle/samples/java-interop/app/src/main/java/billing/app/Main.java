package billing.app;

import billing.core.VatRate;

public final class Main {
    public static void main(String[] args) {
        long gross = args.length > 0 ? Long.parseLong(args[0]) : 129_99;
        int payments = args.length > 1 ? Integer.parseInt(args[1]) : 12;
        System.out.print(Invoice.render(gross, VatRate.STANDARD, payments));
    }
}

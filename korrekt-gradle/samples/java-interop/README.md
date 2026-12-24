# Java interop: VAT and payment plans

The [`core`](core/src/main/kotlin/billing/core) is verified Kotlin. The [`app`](app/src/main/java/billing/app/Invoice.java) is plain Java and uses it like any library.

```sh
mise run run:java
./gradlew -q :samples:java-interop:app:run --args="100000 7"     # 1000.00 € in 7 payments
```

```java
return switch (Vat.splitGross(gross, rate)) {        // javac knows all cases
    case Split split -> …
    case OutOfRange error -> …
};
```

## What is proved

- Net plus VAT is always exactly the price on the receipt.
- The VAT is off by at most half a cent from the exact value.
- All payments of a plan add up to the total, for every total and up to 60 payments. `sumOfPayments` is a loop that only exists for this proof.
- There is a plan exactly if the total and the number of payments are in range.

**Not proved:** the Java code, and the VAT rates themselves. If 19 were changed to 20, everything would still be proved. `InteropTest` therefore checks the rates.

## What Java callers can and cannot break

| Java does this | Result |
|---|---|
| Creates an invalid `Split` or `Plan` | `IllegalArgumentException`, because `init` checks stay in the compiled code |
| Passes `null` where Kotlin does not allow it | `NullPointerException` at the boundary, before verified code runs |
| Passes any number | Fine. Public functions must work for all values |
| Forgets a case in `switch` | Compile error |
| Calls an `internal` function | **Possible.** Kotlin compiles top-level `internal` functions to public ones. Preconditions are not checked there. `@JvmSynthetic` hides the function from javac, but not from reflection |

`InteropTest` covers the first two rows and the last one.

## What happened while writing it

- The rounding formula was proved at the first attempt.
- `sumOfPayments` was not, because the contract of `payment` said too little for its callers. The function is now a single expression without a contract, and callers know its value.

## Pros

- Java needs no plugin, no Kotlin knowledge and no Lean. It is a normal dependency.
- Good candidate for old Java systems: move one risky calculation into a verified module and leave the rest as it is.
- Rounding rules, a classic source of one-cent errors, are proved completely.

## Cons and limits

- **Java code itself cannot be verified.** You have to rewrite the calculation in Kotlin.
- No `BigDecimal`, which most Java billing code uses. You convert at the boundary, and the conversion is not proved.
- A payment plan is a formula (`payment(plan, index)`) and not a `List<Payment>`, because there are no lists yet.
- `@JvmSynthetic` has to be added by hand to `internal` functions with preconditions. The plugin does not warn about it.

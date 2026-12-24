# Spring Boot: bank transfers

A REST service with a database. The rules for a transfer are in the verified [`core`](core/src/main/kotlin/bank/core/Transfer.kt), a module without any dependency on Spring. [`app`](app/src/main/kotlin/bank/app) loads the accounts, asks the core, and saves the result.

```sh
mise run run:spring-boot        # http://localhost:8080
curl localhost:8080/accounts/alice
curl -H 'content-type: application/json' -d '{"from":"alice","to":"bob","amount":100000}' localhost:8080/transfers
```

Spring Boot 4.2.1, JDBC, H2 in memory. All amounts are in cents.

## What is proved

For all accounts and amounts:

- No money appears or disappears: both balances before equal both balances after, plus the fee.
- Only the balances change. No other field of an account does.
- Nothing is booked from or to a frozen account, between currencies, to the same account, or above the daily limit.
- The overdraft limit holds, because every `Account` checks it when it is created.
- The fee is 0.15 %, rounded up to a full cent.
- The reason for a refusal is true. For example, `INSUFFICIENT_FUNDS` is only returned if the money is really missing.

**Not proved:** SQL, transactions, JSON, HTTP status codes, the clock, and that `spentToday` was calculated correctly.

## The important lesson: the proof does not see the database

`Accounts.findForUpdate` locks both rows. Without `for update`, the core is still fully proved, and the bank is broken:

| 200 parallel transfers | With the lock | Without |
|---|---|---|
| Alice to Bob | All money accounted for | **Too much money** in the system: 4.75 € in one run |
| In both directions | All money accounted for | Deadlock errors |

The function is right for the accounts it is given, but the accounts were out of date. `BankTest` covers this with a test, as you would without any proof.

## What happened while writing it

- **The daily limit did not work for huge amounts.** `amount + spentToday > DAILY_LIMIT` wraps around to a negative number. This is easy to overlook in a review.
- A negative `spentToday` was accepted.
- **The first contracts allowed "always refuse"**, and also a wrong sign in `available`. One clause that explains each refusal closed this gap: afterwards all 31 small changes to the code were rejected, compared with 25 of 31 before.

## Pros

- The split is one that many Spring projects want anyway: decisions in the core, effects outside.
- Sealed results map well to HTTP. A new kind of result is a compile error wherever it is not handled.
- Spring, Jackson and JDBC work with core classes as usual. Database rows go through the constructor, so a corrupt row stops with an exception before it reaches verified code.
- The tests of the app can concentrate on SQL, locking and HTTP.

## Cons and limits

- The proof covers about 35 lines. Most of the risk of such a service is in the other lines.
- No `BigDecimal`: money has to be `Long` in cents.
- No lists: "the sum of today's transfers" is calculated in SQL and simply passed in.
- **Do not use core classes as JPA entities.** Hibernate creates objects without your constructor, so the `init` checks that the proofs rely on would not run. This sample uses plain JDBC. (Not tried here.)

# Order book: two parts change at once

Buyers and sellers place orders. An order trades at once with the best orders of the other side, and the rest of it waits. This sample is about **borrowing**: one step changes two sorted lists at the same time, in one of them every order from the front to the place where the new one belongs.

```sh
mise run run:exchange
./gradlew :samples:order-book:core:korrektVerify
```

| Module | Content |
|---|---|
| `core` | [`OrderBook`](core/src/main/kotlin/exchange/core/OrderBook.kt), its two [sides](core/src/main/kotlin/exchange/core/Side.kt), and their [lists](core/src/main/kotlin/exchange/core/Orders.kt), verified |
| `app` | An [exchange](app/src/main/kotlin/exchange/Exchange.kt) with one `Guarded` book for each good. Ordinary Kotlin |

## What is proved

For every book and every order:

- **Nothing appears and nothing gets lost.** What an order trades and what is left of it add up to its quantity. The other side has exactly that much less afterwards.
- **Nobody pays more or gets less than they wanted.**
- **The best partner comes first**, and among equal prices the one who has waited longest. The price is the one of the order that waited.
- **Nobody waits although there is a partner.** The best purchase is always below the best sale.
- `cancel` returns what the order still wanted, and the book has exactly that much less.
- Both lists stay sorted by price and then by age, and the counters match them.
- No overflow, no `!!` that fails, and every recursion ends.

**Not proved:** what the app makes of it. The contract of `submit` also doesn't repeat that the best partner comes first, only the one of `trade` says it. An ordinary test compares whole books with an obvious implementation.

## How the markers read

```kotlin
internal fun match(@Exclusive own: Side, @Exclusive other: Side, …): Accepted {
    ensures { r: Accepted -> volume(own.best) == old(volume(own.best)) + r.waiting && volume(other.best) == old(volume(other.best)) - traded(r.trades) }
    …
        val order = Order(id, own.rankOf(price), waiting)
        own.best = insert(own.best, order)      // hands the list over and gets it back
```

- **`@Exclusive`** on both sides: `match` can change them, and nobody else can in the meantime. `match(@Exclusive purchases, @Exclusive purchases, …)` does not compile. Without this rule, the contract above would be wrong: both lines would talk about the same list.
- **`@Unique`** for orders: `insert` takes over an order and a list. Afterwards, `order` cannot be used any more. An order that is in two lists, or twice in one, does not compile.
- **`@Borrow`** for everything that only reads, such as `volume`.

One object is only complete if all its parts are there. The first version said `own.best = insert(own.best, Order(id, own.rankOf(price), waiting))`. It was rejected: `own` was used while its list was handed over. If `rankOf` had looked at the list, it would have seen one that is being changed.

## What happened while writing it

- **The proof found no mistake in this core.** The first version of the code was right, and almost all of the time went into the contracts, and into how to write the code so that the prover copes with it. That is the price of the approach. What the contracts are good for shows when the code changes, see the table below.
- **State that is only there for the proof is a bad sign.** The first version kept the newest id inside of each side, because the lists needed it to stay sorted. A function `newest(list)` that only contracts call does the same without a field.
- **The tool was not ready for it.** So many claims about two recursive lists at once were more than any other sample had needed. Three things had to be fixed in the plugin first: it crashed on sealed classes with a recursive class inside, `!buying` was not allowed in a contract, and the prover ran in circles when it unfolded a list too early. The tool is young, and an unusual core still finds its limits.

To measure the contracts, the core was changed in 30 places, one at a time:

| | |
|---|---|
| Rejected by the ownership check, in 3 to 4 seconds | 5 |
| Rejected by a proof, 17 of them with a counterexample | 24 |
| Accepted | 1 |

The one that got through booked trades at the **wrong price**: the one that the new order offered, instead of the one that the waiting order asked for. Nobody paid more than they wanted, so every contract was fine with it. One more line in the contract of `trade` was proved at once, and now this change is rejected, too.

## Pros

- Changes of two lists in one step, without copies, and the contract covers both.
- All 28 functions are proved automatically.
- The rules of the market are in the contracts of `submit` and `cancel`. They can be read without the code.

## Cons and limits

- **The contracts are longer than the code** for lists: `insert` has 7 short lines of code and 5 long ones of contracts. And `sorted`, `newest`, `volume` and others only exist for contracts.
- **The way the code is written matters.** A function with an `if` in the middle doubles the cases that have to be proved. `price()` and `rankOf()` exist for that reason: they cut the time for `trade` in half.
- Each side holds 1,000 orders. `insert` and `trade` are recursive, and the proof does not know that the stack ends somewhere. A [test](app/src/test/kotlin/exchange/ExchangeTest.kt) fills the book.
- An order is refused if its own side is full, even if it could trade completely.
- `insert` walks through the list. For more orders you would want a tree, and with it much harder proofs.
- The build makes sure that nobody uses a book without its lock. That an order for tea and one for coffee belong together would be up to you, and so would be the order of the locks: two threads that take the same two locks in different order can wait for each other for ever.
- Compiling takes 46 s with proofs, and half a second without.

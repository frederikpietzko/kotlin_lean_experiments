# Getting started: the life of an order

The smallest setup: **one module, one verified package**. `shop.order` is the core. `shop.Main` next to it is ordinary Kotlin with strings, loops and output.

```sh
mise run run:getting-started
./gradlew :samples:getting-started:korrektVerify
./gradlew -q :samples:getting-started:run --args="place:100 pay:100 ship"
```

## What is proved

For every order and every command ([`Order.kt`](src/main/kotlin/shop/order/Order.kt)):

- Only an order that is paid in full gets shipped.
- Cancelling returns exactly what was paid.
- A new order has the requested price and nothing paid. A payment is recorded in full and does not change the price.
- A valid command is never refused.
- No calculation overflows, and no `init` check fails.

**Not proved:** that these are the rules you want, that the texts are parsed correctly, and what `Main` does with the result.

## Try to break it

Change `order.paid < order.total` to `order.paid > order.total` and compile. The error is at the contract line that is violated, with an order and a command that show it.

## What happened while writing it

- **The first version was wrong.** It could ship an order with more paid than its total, and `total - paid` could overflow. The cause was the type: it allowed such orders. The `init` check in `Placed` fixes that for the whole program, not only for the proof.
- **The first contracts were too weak.** They were proved, but an order that starts with 1 cent paid would have passed as well. So would a shop that never ships. The three clauses for "a valid command is accepted" came later, and were proved without extra work.

## Pros

- A state machine with sealed types is the best fit for this approach. Everything is proved automatically in about 6 seconds.
- You can start inside an existing module, with one package.
- The contracts read like the rules a product owner would write.

## Cons and limits

- An order with a **list of items** is not possible. The core only knows the total.
- "If … then" has to be written as `r !is Accepted || …`, which takes practice.
- Commands like `Place` accept any amount, and the core has to refuse bad ones. Preconditions on public functions are not allowed, because ordinary code could ignore them.
- Incremental compilation is off for the whole module, not only for the package. For a big module, put the core into a module of its own, as the other samples do.

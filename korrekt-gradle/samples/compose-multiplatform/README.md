# Compose Multiplatform: split the bill

<img src="desktop.png" width="260" align="right" alt="The app: a bill of 10.00 €, 10 % tip, three people">

One UI and one verified state for desktop and iOS. The [`core`](core/src/commonMain/kotlin/bill/core/Bill.kt) has a `reduce(bill, event)` and a `split(bill)`. The [UI](app/src/commonMain/kotlin/bill/app/App.kt) only sends events and shows results.

```sh
mise run run:desktop
open samples/compose-multiplatform/iosApp/iosApp.xcodeproj       # iOS: press Run in Xcode
```

Compose Multiplatform 1.13.0. For a real iPhone, select your team under *Signing & Capabilities* first.

## What is proved

- **No sequence of button presses leads to an invalid state** or a crash in the state logic.
- Typing a digit changes only the amount. The buttons for tip and people never change the amount.
- Backspace takes back a digit that was accepted.
- Everybody's share, plus the extra cents, is exactly the bill plus the tip.
- The tip is rounded to the nearest cent.

**Not proved:** that a button sends the right event, that the screen shows the right number, and everything about layout. One UI test clicks through the real screen for that.

## What has been run

| | State |
|---|---|
| Desktop app | Started, and UI test passed |
| Core tests | Passed on the JVM and as native macOS code |
| iOS app | Built with Xcode for the simulator, proofs included. **Never started**: no simulator runtime is installed on this machine |

To run it, install a simulator with `xcodebuild -downloadPlatform iOS` (several GB). Tests in the simulator are off by default and are enabled with `-PiosSimulatorTests`.

## What happened while writing it

- **The verifier found a crash.** The state allowed any tip from 0 to 30 %. From 3 %, "less tip" leads to −2 %, and the `init` check throws an exception in the UI. The state now only allows multiples of 5.
- **Two true laws could not be proved automatically**: "minus takes back a plus", and "no button changes more than one thing", both about the whole `reduce` function. The first is now a unit test for every number of people and every tip, and the second is partly covered by the contract of `reduce`.
- Contracts of a reducer tend to repeat its code. `type` and `erase` are therefore small functions without a contract, and the interesting rule about them is a law.

## Pros

- A reducer as in MVI or Redux fits very well: pure, small, and used by all platforms.
- The proof covers iOS and desktop at the same time. It runs once, and the other targets reuse the result.
- A failed proof fails the Xcode build, with the Kotlin file and line (checked with `xcodebuild`).
- UI code gets simpler, because invalid states do not exist.

## Cons and limits

- The proof takes about 15 seconds, a lot for 36 lines of code. Every change to the core costs that.
- Whoever builds the iOS app needs Java **and** Lean on the Mac.
- Formatting (`"3.66 €"`) and parsing are outside of the core, because strings are.
- If a function has an `ensures`, its callers only know that contract. Laws over several steps are then often out of reach.
- Seven kinds of events work well. A real screen with lists, loading states and text fields would not fit into the subset today.

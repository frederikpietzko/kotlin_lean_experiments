# Demo: Kotlin contracts proved in Lean

You need [mise](https://mise.jdx.dev). It installs the pinned JDK 25, Kotlin 2.5.0 and Lean 4.37.1 (Lean is a 690 MB
download and takes 3.3 GB on disk). Run everything from this folder.

```sh
mise trust
mise install
mise run demo
```

| Command | What it does |
|---|---|
| `mise run demo` | Tour: proves the sample core, catches four seeded bugs, rejects a cheating proof |
| `mise run prove` | Proves `core/` and lists which functions needed a hand-written proof |
| `mise run verify <dir>` | Compiles and proves your own directory; `--core <package>` selects the package (default `bank.core`), `--total-boundary` forbids preconditions on public functions |
| `mise run diff` | Compares the Lean translation with the JVM on 50,807 inputs |
| `mise run test` | All checks with their expected outcomes, then `diff` (about 50 s) |
| `mise run clean` | Deletes everything that was built |

## Try it

In `core/Transfer.kt`, change `to.balance + amount` to `to.balance + 2 * amount` and run `mise run prove`. The build fails
at the contract that no longer holds, with example values. Undo the change and it passes again.

For your own code, write contracts like those in `core/` with `import korrekt.*`. If a function is true but not proved
automatically, add `Foo.lean` next to `Foo.kt` with a theorem named `<package>.<function>.proof`; `core/Arith.lean` has
two short examples. The generated Lean, including the statement to prove, is in `out/work-user/Gen.lean`.

What the subset supports and what is missing: `../spike.md`. Conclusions: `reports/Lean proofs for a strict Kotlin core.md`
in the project root.

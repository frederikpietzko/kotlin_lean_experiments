#!/usr/bin/env bash
set -uo pipefail
say() { printf '\n\033[1m== %s\033[0m\n' "$*"; }
say "1. Prove the sample core (core/*.kt, hand-written proofs in core/*.lean)"
tools/verify.sh core core || exit 1
cat out/work-core/report.txt
say "2. The contracts are gone from the bytecode: midpoint"
javap -c -cp out/core bank.core.ArithKt | sed -n '/int midpoint/,/ireturn/p'
say "3. Four seeded bugs (t/bugs/Bugs.kt): each must be a compiler error with a counterexample"
tools/verify.sh t/bugs bugs && { echo "BUG ACCEPTED"; exit 1; }
say "4. A false contract with a proof that fakes the axiom audit (t/cheat4/F.lean)"
tools/verify.sh t/cheat4 cheat4 && { echo "CHEAT ACCEPTED"; exit 1; }
say "Done"
echo "The generated Lean is in out/work-core/Gen.lean. Try your own code: mise run verify <dir>"

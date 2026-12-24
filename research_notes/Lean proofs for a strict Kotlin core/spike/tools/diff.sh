#!/usr/bin/env bash
# The same functions as JVM bytecode and as generated Lean, on the same boundary and random inputs.
set -euo pipefail
W=out/work-diff
tools/verify.sh t/diff diff -P plugin:korrekt:verify=false
kotlinc t/diffmain -d out/diffmain -cp out/dsl.jar:out/diff
java -cp "out/diffmain:out/diff:$KOTLIN_LIB/kotlin-stdlib.jar" difftest.MainKt >out/jvm.txt
cp t/Diff.lean $W/; export LEAN_PATH=$W:lean
lean -R $W -o $W/Gen.olean $W/Gen.lean; lean -R $W --run $W/Diff.lean >out/lean.txt
paste -d' ' out/jvm.txt out/lean.txt | awk '
  $1!=$5 || $2!=$6 || $3!=$7 { print "inputs out of step: " $0; bad=1; exit }
  $4==$8 { same++; next }
  $8=="!overflow" { wraps++; next }
  { bad=1; if (diff++ < 5) print "DIFFERENT " $1 "(" $2 ", " $3 "): JVM " $4 ", Lean " $8 }
  END { printf "%d cases: %d equal, %d where the JVM wraps and the model reports overflow, %d different\n", NR, same, wraps, diff; exit bad || NR==0 }'

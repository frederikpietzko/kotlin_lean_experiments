#!/usr/bin/env bash
# verify.sh <source dir> <name> [compiler args]: compile with the plugin. Classes go to out/<name>, generated Lean to
# out/work-<name>. The exit code is the compiler's: 0 only if everything in package $CORE is proved.
set -uo pipefail
src=$1 n=$2; shift 2
rm -rf "out/$n" "out/work-$n"; mkdir -p "out/work-$n"
kotlinc "$src" -d "out/$n" -cp out/dsl.jar -Xplugin=out/plugin.jar -P "plugin:korrekt:core=${CORE:-bank.core}" \
  -P "plugin:korrekt:lean=$LEANHOME" -P "plugin:korrekt:work=out/work-$n" -P plugin:korrekt:rt=lean "$@"

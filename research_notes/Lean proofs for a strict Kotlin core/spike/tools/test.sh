#!/usr/bin/env bash
# Every check runs once, four at a time, and is compared with its expected outcome.
set -uo pipefail
mkdir -p out/log
check() { # name|exit code|compiler args|text that must occur|...
  IFS='|' read -ra f <<<"$1"; local n=${f[0]} src=t/${f[0]} bad=; [ "$n" = core ] && src=core
  tools/verify.sh "$src" "$n" ${f[2]} >"out/log/$n" 2>&1; local code=$?
  [ $code = "${f[1]}" ] || bad="exit code $code instead of ${f[1]}"
  for p in "${f[@]:3}"; do grep -qF -- "$p" "out/log/$n" || bad="$bad missing: $p"; done
  local got=$(grep -oE 'cannot prove (in )?[A-Za-z0-9_]+' "out/log/$n" | sort -u | wc -l) want=$(printf '%s\n' "${f[@]:3}" | grep -oE '(^|in )[a-zA-Z0-9]+(:|$)' | sort -u | wc -l)
  case $n in bugs|loops|noparams2) [ $got = $want ] || bad="$bad errors for $got functions instead of $want";; esac
  if [ -z "$bad" ]; then echo "ok    $n"; else echo "FAIL  $n: $bad (see out/log/$n)"; return 1; fi
}
export -f check
total=-P\ plugin:korrekt:boundary=total
tr '\n' '\0' <<E2 | xargs -0 -n1 -P4 bash -c 'check "$1"' _
core|0||15 core functions|all proved
honest|0||all proved
capture|1||cannot prove in pick
capture2|1||cannot prove in next
capture3|0||all proved
noparams|0||all proved
noparams2|1||cannot prove in wrong: ensures
bugs|1||midpointNaive: overflow|transferDouble: ensures|mayLogIn: ensures|divide: division
loops|1||wrongInvariant: invariant|spin: obligation
cheat1|1||declaration uses \`sorry\`
cheat2|1||Illegal axiom detected: 'trust_me'
cheat3|1||final check failed
cheat4|1||Illegal axiom detected: 'trust_me'
cheat5|1||kernel rejected the solution
subset|1||found 'var n'|Plain: core types|Base: core types
subset2|1||IrTryImpl|'as' casts|kotlin.io.println|noMeasure needs a 'decreases
subset3|1||top-level property counter
boundary|0|$total|all proved
boundary2|1|$total|precondition its unverified callers
E2

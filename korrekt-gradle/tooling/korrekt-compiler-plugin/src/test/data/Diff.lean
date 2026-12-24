import Gen
class Sh (a : Type) where sh : a → String
instance : Sh Int32 := ⟨fun x => toString x.toInt⟩
instance : Sh Int64 := ⟨fun x => toString x.toInt⟩
instance : Sh Bool := ⟨toString⟩
def out [Sh a] (x : Kt.K a) : String := match x with
  | none => "!diverges" | some (.error e) => "!" ++ ((toString (repr e)).splitOn ".").getLast! | some (.ok v) => Sh.sh v
def xs : List Int := [0, 1, -1, 2, -2, 3, 5, 7, 10, 13, 97, 100, -100, 1000, 1001, 2147483647, 2147483646, -2147483648, -2147483647, 1073741824, -1073741824, 46340, 46341, -1499591369, 648258640, 154112043, 31936245, -1986441000, -284989606, -1847456881, -324187610, 1922895273, -443753964, 2045500108, 1539610315, -23, -7, -42, 9, -45, 13, -21, 11, 44, 27, -37, -47]
def run [Sh a] (n : String) (f : Int32 → Int32 → Kt.K a) : IO Unit := do
  for a in xs do for b in xs do IO.println s!"{n} {a} {b} {out (f (Int32.ofInt a) (Int32.ofInt b))}"
def main : IO Unit := do
  run "divI" bank.core.divI
  run "remI" bank.core.remI
  run "arithI" bank.core.arithI
  run "mixed" bank.core.mixed
  run "wide" bank.core.wide
  run "narrow" bank.core.narrow
  run "cmp" bank.core.cmp
  run "shortAnd" bank.core.shortAnd
  run "shortOr" bank.core.shortOr
  run "shapes" bank.core.shapes
  run "smart" bank.core.smart
  run "eqs" bank.core.eqs
  run "elvis" bank.core.elvis
  run "nullCmp" bank.core.nullCmp
  run "bang" bank.core.bang
  run "color" bank.core.color
  run "loop" bank.core.loop
  run "nested" bank.core.nested
  run "gcd" bank.core.gcd
  run "shadow" bank.core.shadow
  run "thrown" bank.core.thrown
  run "blockExpr" bank.core.blockExpr
  run "evenOdd" bank.core.evenOdd
  run "ranges" bank.core.ranges
  run "values" bank.core.values
  run "enums" bank.core.enums
  run "items" bank.core.items
  run "extensions" bank.core.extensions

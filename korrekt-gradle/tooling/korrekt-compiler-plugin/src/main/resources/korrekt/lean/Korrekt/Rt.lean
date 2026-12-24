/-
Korrekt runtime model: the hand-written, trusted Lean meaning of the Kotlin subset.
Every operation the plugin can emit is defined here, together with its (proved) specification.
-/
import Lean
import Std.WP
import Std.Tactic.Do

set_option experimental.vcgen true
set_option linter.unusedVariables false

open Std.WP Lean.Order

namespace Kt

/-- Why a Kotlin computation does not return normally. `overflow` does not exist in Kotlin (the
JVM wraps): modelling it as a failure makes "proved" imply "never wraps". -/
inductive Err | overflow | divByZero | nullPointer | classCast | thrown
deriving Repr, DecidableEq

/-- `none` = does not terminate, `some (error e)` = throws, `some (ok v)` = returns `v`. -/
abbrev K (α : Type) := ExceptT Err Option α

/-- `At "File.kt:12 what" p` is `p`, labelled with the Kotlin source position it stems from. -/
def At (loc : String) (p : Prop) : Prop := p
@[simp, grind =] theorem At_eq (l p) : At l p = p := rfl
instance [h : Decidable p] : Decidable (At l p) := h

/-- Clause-level call: `x` returns normally and its value satisfies `P`. -/
def Returns (x : K α) (P : α → Prop) : Prop := match x with | some (.ok v) => P v | _ => False
@[simp, grind =] theorem Returns_pure (v : α) (P) : Returns (pure v) P = P v := rfl
@[simp, grind =] theorem Returns_throw (e) (P : α → Prop) : Returns (throw e) P = False := rfl
@[simp, grind =] theorem Returns_bind (x : K α) (f : α → K β) (P) :
    Returns (x >>= f) P = Returns x (fun v => Returns (f v) P) := by
  rcases x with _ | (e | v) <;> rfl
@[simp] theorem Returns_ite [Decidable c] (a b : K α) (P) :
    Returns (if c then a else b) P = if c then Returns a P else Returns b P := by split <;> rfl
theorem Returns_iff (x : K α) (P) : Returns x P ↔ ∃ v, x = pure v ∧ P v := by
  rcases x with _ | (e | v)
  · simp [Returns]; intro v h; cases h
  · simp [Returns]; intro v h; cases h
  · simp only [Returns]; constructor
    · intro h; exact ⟨v, rfl, h⟩
    · rintro ⟨w, h, hp⟩; cases h; exact hp
grind_pattern Returns_iff => Returns x P
instance [DecidablePred P] : Decidable (Returns x P) := by unfold Returns; split <;> infer_instance

/-- Total correctness as a plain statement: `x` returns normally with a value satisfying `Q`. -/
theorem triple_iff (P : Prop) (x : K α) (Q : α → Prop) : ⦃ P ⦄ x ⦃ Q ⦄ ↔ (P → Returns x Q) := by
  rw [Triple.iff]; rcases x with _ | (e | v)
  · constructor
    · intro h p; have := h p; simp [ExceptT.wp_apply_eq, ExceptT.run, Option.wp_apply_eq, pushOption] at this
    · intro h p; exact (h p).elim
  · constructor
    · intro h p; have := h p; simp [ExceptT.wp_apply_eq, ExceptT.run, Option.wp_apply_eq, pushOption] at this
    · intro h p; exact (h p).elim
  · exact Iff.rfl

/-- A proved contract also lets callers identify the result with the call inside clauses. -/
theorem strengthen {P : Prop} {x : K α} {Q : α → Prop} (h : ⦃ P ⦄ x ⦃ Q ⦄) :
    ⦃ P ⦄ x ⦃ fun r => Q r ∧ x = pure r ⦄ := by
  rw [triple_iff] at *; intro p
  obtain ⟨v, hv, hq⟩ := (Returns_iff _ _).mp (h p)
  exact (Returns_iff _ _).mpr ⟨v, hv, hq, hv⟩

attribute [grind =] Int.tmod_self Int.tdiv_self

/-! ### Integers: exact JVM values, with leaving the range modelled as a failure -/

abbrev InI32 (x : Int) : Prop := -2147483648 ≤ x ∧ x ≤ 2147483647
abbrev InI64 (x : Int) : Prop := -9223372036854775808 ≤ x ∧ x ≤ 9223372036854775807

theorem i32_ofInt {x : Int} (h : InI32 x) : (Int32.ofInt x).toInt = x := by
  rw [Int32.toInt_ofInt]; exact Int.bmod_eq_of_le (by simp [Int32.size]; omega) (by simp [Int32.size]; omega)
theorem i64_ofInt {x : Int} (h : InI64 x) : (Int64.ofInt x).toInt = x := by
  rw [Int64.toInt_ofInt]; exact Int.bmod_eq_of_le (by simp [Int64.size]; omega) (by simp [Int64.size]; omega)
/-- Two machine integers with the same value are the same. -/
@[ext, grind ext] theorem i32_ext (a b : Int32) (h : a.toInt = b.toInt) : a = b := Int32.toInt_inj.mp h
@[ext, grind ext] theorem i64_ext (a b : Int64) (h : a.toInt = b.toInt) : a = b := Int64.toInt_inj.mp h
grind_pattern i32_ofInt => (Int32.ofInt x).toInt
grind_pattern i64_ofInt => (Int64.ofInt x).toInt

def chk32 (loc : String) (x : Int) : K Int32 := if InI32 x then pure (Int32.ofInt x) else throw .overflow
def chk64 (loc : String) (x : Int) : K Int64 := if InI64 x then pure (Int64.ofInt x) else throw .overflow
@[spec] theorem chk32.spec (l x) : ⦃ At l (InI32 x) ⦄ chk32 l x ⦃ fun r => r.toInt = x ⦄ := by
  rw [triple_iff]; intro h; unfold chk32; rw [ite_eq_left (show InI32 x from h)]; exact i32_ofInt h
@[spec] theorem chk64.spec (l x) : ⦃ At l (InI64 x) ⦄ chk64 l x ⦃ fun r => r.toInt = x ⦄ := by
  rw [triple_iff]; intro h; unfold chk64; rw [ite_eq_left (show InI64 x from h)]; exact i64_ofInt h

/-- Kotlin `/`: truncates toward zero, throws on zero. -/
def div32 (l : String) (a b : Int) : K Int32 := if b = 0 then throw .divByZero else chk32 l (a.tdiv b)
def div64 (l : String) (a b : Int) : K Int64 := if b = 0 then throw .divByZero else chk64 l (a.tdiv b)
/-- Kotlin `%`: sign of the dividend, throws on zero. -/
def rem32 (l : String) (a b : Int) : K Int32 := if b = 0 then throw .divByZero else chk32 l (a.tmod b)
def rem64 (l : String) (a b : Int) : K Int64 := if b = 0 then throw .divByZero else chk64 l (a.tmod b)

/-- Everything a linear solver needs to know about truncated division. -/
abbrev DivFacts (a b q : Int) : Prop :=
  q = a.tdiv b ∧ a = b * q + a.tmod b ∧ (0 ≤ a → 0 < b → 0 ≤ q ∧ q ≤ a ∧ b * q ≤ a ∧ a < b * q + b)
theorem divFacts (a b : Int) : DivFacts a b (a.tdiv b) := by
  refine ⟨rfl, (Int.mul_tdiv_add_tmod a b).symm, fun ha hb => ?_⟩
  have h1 := Int.mul_tdiv_add_tmod a b
  have h2 := Int.tmod_nonneg b ha
  have h3 := Int.tmod_lt_of_pos a hb
  have h4 := Int.tdiv_nonneg ha (Int.le_of_lt hb)
  have h5 : a.tdiv b ≤ a := Int.tdiv_le_self b ha
  exact ⟨h4, h5, by omega, by omega⟩

abbrev RemFacts (a b r : Int) : Prop := r = a.tmod b ∧ (0 ≤ a → 0 < b → 0 ≤ r ∧ r < b)

theorem tdiv_in32 {a b : Int} (h0 : b ≠ 0) (ha : InI32 a) (h : ¬(a = -2147483648 ∧ b = -1)) : InI32 (a.tdiv b) := by
  have hn := Int.natAbs_tdiv_le_natAbs a b
  by_cases hm : a = -2147483648
  · refine ⟨by omega, ?_⟩
    by_cases hb : 0 < b
    · have := Int.tdiv_nonneg (a := -a) (b := b) (by omega) (by omega)
      rw [Int.neg_tdiv] at this; omega
    · have h1 := Int.mul_tdiv_add_tmod a b
      have h2 := Int.tmod_nonneg (a := -a) b (by omega)
      rw [Int.neg_tmod] at h2
      false_or_by_contra
      have := Int.mul_le_mul_of_nonneg_right (a := b) (b := -2) (c := a.tdiv b) (by omega) (by omega)
      omega
  · constructor <;> omega
theorem tmod_in32 {a b : Int} (ha : InI32 a) : InI32 (a.tmod b) := by
  have hn : (a.tmod b).natAbs ≤ a.natAbs := by rw [Int.natAbs_tmod]; exact Nat.mod_le ..
  by_cases h : 0 ≤ a
  · have := Int.tmod_nonneg b h; constructor <;> omega
  · have h2 := Int.tmod_nonneg (a := -a) b (by omega)
    rw [Int.neg_tmod] at h2; constructor <;> omega
theorem tdiv_in64 {a b : Int} (h0 : b ≠ 0) (ha : InI64 a) (h : ¬(a = -9223372036854775808 ∧ b = -1)) : InI64 (a.tdiv b) := by
  have hn := Int.natAbs_tdiv_le_natAbs a b
  by_cases hm : a = -9223372036854775808
  · refine ⟨by omega, ?_⟩
    by_cases hb : 0 < b
    · have := Int.tdiv_nonneg (a := -a) (b := b) (by omega) (by omega)
      rw [Int.neg_tdiv] at this; omega
    · have h1 := Int.mul_tdiv_add_tmod a b
      have h2 := Int.tmod_nonneg (a := -a) b (by omega)
      rw [Int.neg_tmod] at h2
      false_or_by_contra
      have := Int.mul_le_mul_of_nonneg_right (a := b) (b := -2) (c := a.tdiv b) (by omega) (by omega)
      omega
  · constructor <;> omega
theorem tmod_in64 {a b : Int} (ha : InI64 a) : InI64 (a.tmod b) := by
  have hn : (a.tmod b).natAbs ≤ a.natAbs := by rw [Int.natAbs_tmod]; exact Nat.mod_le ..
  by_cases h : 0 ≤ a
  · have := Int.tmod_nonneg b h; constructor <;> omega
  · have h2 := Int.tmod_nonneg (a := -a) b (by omega)
    rw [Int.neg_tmod] at h2; constructor <;> omega
@[spec] theorem div32.spec (l a b) : ⦃ At l (b ≠ 0 ∧ InI32 a ∧ ¬(a = -2147483648 ∧ b = -1)) ⦄ div32 l a b ⦃ fun r => DivFacts a b r.toInt ⦄ := by
  rw [triple_iff]; rintro ⟨h0, ha, h⟩; have h := tdiv_in32 h0 ha h
  unfold div32 chk32; rw [ite_eq_right h0, ite_eq_left h]
  show DivFacts a b _; rw [i32_ofInt h]; exact divFacts a b
@[spec] theorem rem32.spec (l a b) : ⦃ At l (b ≠ 0 ∧ InI32 a) ⦄ rem32 l a b ⦃ fun r => RemFacts a b r.toInt ⦄ := by
  rw [triple_iff]; rintro ⟨h0, h⟩; have h := tmod_in32 (b := b) h
  unfold rem32 chk32; rw [ite_eq_right h0, ite_eq_left h]
  show RemFacts a b _; rw [i32_ofInt h]; exact ⟨rfl, fun ha hb => ⟨Int.tmod_nonneg b ha, Int.tmod_lt_of_pos a hb⟩⟩
@[spec] theorem div64.spec (l a b) : ⦃ At l (b ≠ 0 ∧ InI64 a ∧ ¬(a = -9223372036854775808 ∧ b = -1)) ⦄ div64 l a b ⦃ fun r => DivFacts a b r.toInt ⦄ := by
  rw [triple_iff]; rintro ⟨h0, ha, h⟩; have h := tdiv_in64 h0 ha h
  unfold div64 chk64; rw [ite_eq_right h0, ite_eq_left h]
  show DivFacts a b _; rw [i64_ofInt h]; exact divFacts a b
@[spec] theorem rem64.spec (l a b) : ⦃ At l (b ≠ 0 ∧ InI64 a) ⦄ rem64 l a b ⦃ fun r => RemFacts a b r.toInt ⦄ := by
  rw [triple_iff]; rintro ⟨h0, h⟩; have h := tmod_in64 (b := b) h
  unfold rem64 chk64; rw [ite_eq_right h0, ite_eq_left h]
  show RemFacts a b _; rw [i64_ofInt h]; exact ⟨rfl, fun ha hb => ⟨Int.tmod_nonneg b ha, Int.tmod_lt_of_pos a hb⟩⟩

/-- `Int.toLong()`; total. -/
def i2l (a : Int32) : Int64 := Int64.ofInt a.toInt
@[simp, grind =] theorem i2l_toInt (a : Int32) : (i2l a).toInt = a.toInt :=
  i64_ofInt ⟨by have := Int32.le_toInt a; omega, by have := Int32.toInt_lt a; omega⟩

/-! ### Null, preconditions, unreachable code -/

def nn (l : String) (x : Option α) : K α := match x with | some v => pure v | none => throw .nullPointer
@[simp, grind =] theorem nn_some (l) (v : α) : nn l (some v) = pure v := rfl
@[simp, grind =] theorem nn_none (l) : nn l (none : Option α) = throw .nullPointer := rfl
@[spec] theorem nn.spec (l) (x : Option α) : ⦃ At l (x ≠ none) ⦄ nn l x ⦃ fun r => x = some r ⦄ := by
  cases x <;> simp [triple_iff]

/-- A class invariant, for a value that may be null. -/
def OptInv (P : α → Prop) : Option α → Prop | none => True | some v => P v
@[simp, grind =] theorem OptInv_none (P : α → Prop) : OptInv P none = True := rfl
@[simp, grind =] theorem OptInv_some (P : α → Prop) (v) : OptInv P (some v) = P v := rfl
instance [DecidablePred P] : Decidable (OptInv P x) := by cases x <;> simp only [OptInv] <;> infer_instance

/-- `require(c)` / `check(c)`. -/
def req (l : String) (c : Prop) [Decidable c] : K Unit := if c then pure () else throw .thrown
@[spec] theorem req.spec (l c) [Decidable c] : ⦃ At l c ⦄ req l c ⦃ fun _ => c ⦄ := by
  rw [triple_iff]; intro h; have h : c := h; simp [req, h]

/-- `throw ...` / `error(...)`: verified code has to prove it unreachable. -/
def unreachable (l : String) : K α := throw .thrown
@[spec] theorem unreachable.spec (l) : ⦃ At l False ⦄ (unreachable l : K α) ⦃ fun _ => False ⦄ := by
  rw [triple_iff]; intro h; exact h.elim

/-- Brings a proved fact into the context, for example that an enum value is one of its entries. -/
def known {p : Prop} (_ : p) : K Unit := pure ()
@[spec] theorem known.spec {p : Prop} (h : p) : ⦃ True ⦄ known h ⦃ fun _ => p ⦄ := by
  rw [triple_iff]; intro _; exact h

/-! Contracts may mention core functions; these equations let the prover compute with their bodies. -/
@[simp, grind =] theorem Returns_chk32 (P : Int32 → Prop) : Returns (chk32 l x) P = (InI32 x ∧ P (Int32.ofInt x)) := by
  by_cases h : InI32 x
  · unfold chk32; rw [ite_eq_left h]; exact propext ⟨fun p => ⟨h, p⟩, fun p => p.2⟩
  · unfold chk32; rw [ite_eq_right h]; exact propext ⟨fun p => p.elim, fun p => (h p.1).elim⟩
@[simp, grind =] theorem Returns_chk64 (P : Int64 → Prop) : Returns (chk64 l x) P = (InI64 x ∧ P (Int64.ofInt x)) := by
  by_cases h : InI64 x
  · unfold chk64; rw [ite_eq_left h]; exact propext ⟨fun p => ⟨h, p⟩, fun p => p.2⟩
  · unfold chk64; rw [ite_eq_right h]; exact propext ⟨fun p => p.elim, fun p => (h p.1).elim⟩
@[simp, grind =] theorem Returns_div32 (P : Int32 → Prop) : Returns (div32 l a b) P = (b ≠ 0 ∧ InI32 (a.tdiv b) ∧ P (Int32.ofInt (a.tdiv b))) := by
  unfold div32; split <;> simp_all
@[simp, grind =] theorem Returns_div64 (P : Int64 → Prop) : Returns (div64 l a b) P = (b ≠ 0 ∧ InI64 (a.tdiv b) ∧ P (Int64.ofInt (a.tdiv b))) := by
  unfold div64; split <;> simp_all
@[simp, grind =] theorem Returns_rem32 (P : Int32 → Prop) : Returns (rem32 l a b) P = (b ≠ 0 ∧ InI32 (a.tmod b) ∧ P (Int32.ofInt (a.tmod b))) := by
  unfold rem32; split <;> simp_all
@[simp, grind =] theorem Returns_rem64 (P : Int64 → Prop) : Returns (rem64 l a b) P = (b ≠ 0 ∧ InI64 (a.tmod b) ∧ P (Int64.ofInt (a.tmod b))) := by
  unfold rem64; split <;> simp_all
@[simp, grind =] theorem Returns_req (c) [Decidable c] (P : Unit → Prop) : Returns (req l c) P = (c ∧ P ()) := by
  unfold req; split <;> simp_all
@[simp, grind =] theorem Returns_known {p : Prop} (h : p) (P : Unit → Prop) : Returns (known h) P = P () := rfl

/-! ### Products of two bounded variables

`price * percent` is not linear, so the arithmetic solvers give up on it. With bounds on both factors it is enclosed by four
linear inequalities (the McCormick envelope). `kt_products` finds such bounds and adds the inequalities. -/

theorem product_bounds {x y a b c d : Int} (h1 : a ≤ x) (h2 : x ≤ b) (h3 : c ≤ y) (h4 : y ≤ d) :
    c * x + a * y - a * c ≤ x * y ∧ d * x + b * y - b * d ≤ x * y ∧ x * y ≤ d * x + a * y - a * d ∧ x * y ≤ b * y + c * x - b * c := by
  have p1 := Int.mul_nonneg (Int.sub_nonneg_of_le h1) (Int.sub_nonneg_of_le h3)
  have p2 := Int.mul_nonneg (Int.sub_nonneg_of_le h2) (Int.sub_nonneg_of_le h4)
  have p3 := Int.mul_nonneg (Int.sub_nonneg_of_le h1) (Int.sub_nonneg_of_le h4)
  have p4 := Int.mul_nonneg (Int.sub_nonneg_of_le h2) (Int.sub_nonneg_of_le h3)
  refine ⟨?_, ?_, ?_, ?_⟩ <;> grind

/-- Loop invariants arrive as a meet in the lattice of propositions. -/
theorem meet_and (p q : Prop) : (p ⊓ q) = (p ∧ q) :=
  propext ⟨fun h => ⟨meet_le_left p q h, meet_le_right p q h⟩, fun h => (le_meet (p ∧ q) p q And.left And.right) h⟩

/-- Marks definitions that `kt_products` unfolds in order to find bounds. -/
register_simp_attr kt_unfold

/-- `e` and all its subterms. -/
def subterms (e : Lean.Expr) (acc : Array Lean.Expr := #[]) : Array Lean.Expr := match e with
  | .app f a => subterms a (subterms f (acc.push e))
  | .lam _ t b _ | .forallE _ t b _ => subterms b (subterms t acc)
  | .letE _ t v b _ => subterms b (subterms v (subterms t acc))
  | .mdata _ b | .proj _ _ b => subterms b (acc.push e)
  | _ => acc.push e

open Lean Elab Tactic Meta in
elab "kt_products" : tactic => withMainContext do
  let decls := (← getLCtx).foldl (init := #[]) fun acc d => if d.isImplementationDetail then acc else acc.push d
  let mut props := #[← instantiateMVars (← getMainTarget)]
  for d in decls do
    let t ← instantiateMVars d.type
    if (← isProp t) then props := props.push t
  let mut products : Array Expr := #[]
  let mut limits : Array Int := #[0, -2147483648, 2147483647, -9223372036854775808, 9223372036854775807]
  for t in props do
    for e in subterms t do
      if e.hasLooseBVars then continue
      if let some n := e.int? then limits := limits ++ #[n - 1, n, n + 1]
      if e.isAppOfArity ``HMul.hMul 6 then
        if (e.getArg! 0).isConstOf ``Int && (e.getArg! 4).int?.isNone && (e.getArg! 5).int?.isNone && !products.contains e then products := products.push e
  let todo := products.toList.take 8
  for e in todo do
    for v in #[e.getArg! 4, e.getArg! 5] do
      for (type, low, high) in #[(``Int32.toInt, ``Int32.le_toInt, ``Int32.toInt_lt), (``Int64.toInt, ``Int64.le_toInt, ``Int64.toInt_lt)] do
        if v.isAppOfArity type 1 then
          for fact in #[low, high] do
            let p := mkApp (mkConst fact) v.appArg!
            liftMetaTactic fun g => do return [(← (← g.assert `range (← inferType p) p).intro1P).2]
  -- The factor of one product may be bounded only by the envelope of another one, hence the second round.
  for e in if todo.length > 1 then todo ++ todo else todo do
    let (x, y) := (e.getArg! 4, e.getArg! 5)
    let provable (upper : Bool) (v : Expr) (n : Int) : TacticM (Option Expr) := withMainContext do
      let lit := toExpr n
      let claim := if upper then mkApp4 (mkConst ``LE.le [.zero]) (mkConst ``Int) (mkConst ``Int.instLEInt) v lit else mkApp4 (mkConst ``LE.le [.zero]) (mkConst ``Int) (mkConst ``Int.instLEInt) lit v
      let m ← mkFreshExprMVar claim
      let s ← saveState
      try
        let rest ← Tactic.run m.mvarId! (evalTactic (← `(tactic| omega)))
        if rest.isEmpty then return some (← instantiateMVars m) else s.restore; return none
      catch _ => s.restore; return none
    let sorted := (limits.qsort (· < ·)).toList.eraseDups.toArray
    -- The tightest bound among the numbers seen so far; provability is monotone, so bisect.
    let best (upper : Bool) (v : Expr) : TacticM (Option (Expr × Int)) := do
      let c := if upper then sorted else sorted.reverse
      let mut lo := 0; let mut hi := c.size; let mut found := none
      while lo < hi do
        let mid := (lo + hi) / 2
        match ← provable upper v c[mid]! with
        | some p => found := some (p, c[mid]!); hi := mid
        | none => lo := mid + 1
      return found
    if let (some (a, la), some (b, lb), some (c, lc), some (d, ld)) := (← best false x, ← best true x, ← best false y, ← best true y) then
      limits := limits ++ #[la * lc, la * ld, lb * lc, lb * ld]
      let p ← withMainContext <| mkAppM ``product_bounds #[a, b, c, d]
      liftMetaTactic fun g => do
        let (_, g) ← (← g.assert `bounds (← inferType p) p).intro1P
        return [g]

open Lean Elab Tactic in
/-- Runs a tactic with a time budget of its own; running out of it is an ordinary failure that `first` and `try` can handle. -/
elab "kt_budget " t:tacticSeq : tactic => do
  let outer ← readThe Core.Context
  -- A budget inside of another one cannot spend more than what is left there.
  let spent := (← IO.getNumHeartbeats) - outer.initHeartbeats
  let left := if outer.maxHeartbeats == 0 then 200000 * 1000 else outer.maxHeartbeats - spent
  if left == 0 then throwError "budget: nothing left"
  let limited (x : TacticM Unit) := withCurrHeartbeats <| withTheReader Core.Context ({ · with maxHeartbeats := min left (200000 * 1000) }) x
  tryCatchRuntimeEx (limited (evalTactic t)) fun e => throwError "budget: {e.toMessageData}"
macro "kt_try " t:tacticSeq : tactic => `(tactic| try kt_budget ($t))

open Lean Elab Tactic in
/-- Tries a tactic on every goal, with one budget for all of them: a false claim often leaves many goals that nothing can close. -/
elab "kt_goals " t:tacticSeq : tactic => do
  let mut left := 300000 * 1000
  let mut open_ := #[]
  for g in ← getGoals do
    setGoals [g]
    if left > 0 then
      let start ← IO.getNumHeartbeats
      let saved ← saveState
      let limit := left
      try tryCatchRuntimeEx (withCurrHeartbeats <| withTheReader Core.Context ({ · with maxHeartbeats := limit }) (evalTactic t)) fun e => throwError "budget: {e.toMessageData}"
      catch _ => saved.restore
      left := left - ((← IO.getNumHeartbeats) - start)
    open_ := open_ ++ (← getUnsolvedGoals)
  setGoals open_.toList

macro "kt_split_solve" : tactic => `(tactic| (
  all_goals (repeat' apply And.intro)
  all_goals (first | omega | (false_or_by_contra; kt_products; (first | omega | grind)))
  done))
/-- Closes the goal with the help of `kt_products`, or leaves it as it was. -/
macro "kt_nonlinear" : tactic => `(tactic| kt_try (
  (try subst_vars)
  (try simp +zetaDelta only [Kt.At_eq, Kt.meet_and, kt_unfold, Int32.reduceToInt, Int64.reduceToInt] at *)
  first
  | kt_budget ((try simp); kt_split_solve)
  | kt_budget (simp [*]; kt_split_solve)))

/-! ### Counterexample search: run the model on random inputs, preferring boundary values and numbers from the source -/

/-- A generator with a depth limit; it reads the interesting numbers and steps a pseudo-random state. -/
abbrev Gen (α : Type) := Nat → ReaderT (Array Int) (StateM UInt64) α
def pick (n : Nat) : ReaderT (Array Int) (StateM UInt64) Nat := do
  let s ← get; let s := s ^^^ (s <<< 13); let s := s ^^^ (s >>> 7); let s := s ^^^ (s <<< 17); set s
  return ((s * 2685821657736338717) >>> 33).toNat % n
class Samples (α : Type) where gen : Gen α
def oneOf (xs : Array α) (h : xs.size ≠ 0 := by decide) : Gen α := fun _ => do
  let i ← pick xs.size; return if h' : i < xs.size then xs[i] else xs[0]'(Nat.pos_of_ne_zero h)
def anInt : Gen Int := fun _ => do let xs ← read; return xs.getD (← pick xs.size) 0
instance : Samples Int32 := ⟨fun d => return Int32.ofInt (← anInt d)⟩
instance : Samples Int64 := ⟨fun d => return Int64.ofInt (← anInt d)⟩
instance : Samples Bool := ⟨oneOf #[true, false]⟩
instance : Samples String := ⟨oneOf #["", "a", "b"]⟩
instance [Samples α] : Samples (Option α) := ⟨fun d => do if (← pick 4) = 0 then return none else return some (← Samples.gen d)⟩
instance [Samples α] [Samples β] : Samples (α × β) := ⟨fun d => do let a ← Samples.gen d; let b ← Samples.gen d; return (a, b)⟩

def boundaries : Array Int := #[0, 1, -1, 2, 3, 7, 10, 100, 46341, -2147483648, 2147483647, 2147483646, 9223372036854775807, -9223372036854775808]
/-- Tries inputs for a few seconds and prints the shortest violation. -/
def search [Samples α] (name : String) (constants : Array Int) (violation : α → Option String) : IO Unit := do
  let start ← IO.monoMsNow; let mut state : UInt64 := 88172645463325252; let mut best : Option String := none
  let numbers := boundaries ++ constants.flatMap fun n => #[n - 1, n, n + 1]
  for i in [0 : 200000] do
    if i % 256 = 0 && (← IO.monoMsNow) - start > (if best.isSome then 1000 else 6000) then break
    let (x, s) := (Samples.gen (i % 4) numbers).run state; state := s
    if let some v := violation x then
      if best.all (v.length < ·.length) then best := some v
  if let some v := best then IO.println s!"KT-CEX⟦{name}⟧⟦{v}⟧"

def outcome [Repr α] (x : K α) : String := match x with
  | none => "does not terminate"
  | some (.error .overflow) => "integer overflow"
  | some (.error .divByZero) => "division by zero"
  | some (.error .nullPointer) => "null dereference"
  | some (.error .classCast) => "failed cast"
  | some (.error .thrown) => "throws"
  | some (.ok v) => s!"returns {repr v}"

/-! ### Reporting open goals with their Kotlin positions -/
open Lean Elab Tactic Meta in
/-- Turn every open goal into one machine-readable error carrying the `At` label. -/
elab "kt_report" : tactic => do
  let goals ← getUnsolvedGoals
  for g in goals do
    g.withContext do
      let t ← instantiateMVars (← g.getType)
      let loc := match t.getAppFnArgs with
        | (``Kt.At, #[.lit (.strVal s), _]) => s
        | _ => "?"
      let hyps ← (← getLCtx).foldlM (init := #[]) fun acc d => do
        if d.isImplementationDetail then return acc
        let ty ← instantiateMVars d.type
        if (← isProp ty) then
          let s := toString (← ppExpr ty)
          if s.length > 300 then return acc
          return acc.push s
        return acc
      logError m!"KT-OPEN⟦{loc}⟧⟦{← ppExpr (match t.getAppFnArgs with | (``Kt.At, #[_, p]) => p | _ => t)}⟧⟦{String.intercalate "; " hyps.toList}⟧"
      g.admit
end Kt

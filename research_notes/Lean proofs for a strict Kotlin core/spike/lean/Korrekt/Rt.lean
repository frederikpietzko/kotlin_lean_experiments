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
@[spec] theorem nn.spec (l) (x : Option α) : ⦃ At l (x.isSome = true) ⦄ nn l x ⦃ fun r => x = some r ⦄ := by
  cases x <;> simp [triple_iff]

/-- `require(c)` / `check(c)`. -/
def req (l : String) (c : Prop) [Decidable c] : K Unit := if c then pure () else throw .thrown
@[spec] theorem req.spec (l c) [Decidable c] : ⦃ At l c ⦄ req l c ⦃ fun _ => c ⦄ := by
  rw [triple_iff]; intro h; have h : c := h; simp [req, h]

/-- `throw ...` / `error(...)`: verified code has to prove it unreachable. -/
def unreachable (l : String) : K α := throw .thrown
@[spec] theorem unreachable.spec (l) : ⦃ At l False ⦄ (unreachable l : K α) ⦃ fun _ => False ⦄ := by
  rw [triple_iff]; intro h; exact h.elim

/-! ### Counterexample search: run the model on boundary values -/

class Samples (α : Type) where samples : Nat → List α
def ints : List Int := [0, 1, -1, 2, 3, 7, 10, 100, 46341, 65536, -2147483648, 2147483647, 2147483646]
instance : Samples Int32 := ⟨fun _ => ints.map Int32.ofInt⟩
instance : Samples Int64 := ⟨fun _ => (ints ++ [9223372036854775807, -9223372036854775808]).map Int64.ofInt⟩
instance : Samples Bool := ⟨fun _ => [true, false]⟩
instance [Samples α] : Samples (Option α) := ⟨fun n => none :: (Samples.samples n).map some⟩
/-- Diagonal enumeration of a product, so that late components vary early. -/
def pairs (xs : List α) (ys : List β) (cap : Nat) : List (α × β) := Id.run do
  let xa := xs.toArray; let ya := ys.toArray
  let mut out := #[]
  for s in [0 : xa.size + ya.size] do
    for i in [0 : s + 1] do
      if h : i < xa.size ∧ s - i < ya.size then
        if out.size < cap then out := out.push (xa[i], ya[s - i])
  return out.toList
instance [Samples α] [Samples β] : Samples (α × β) := ⟨fun n => pairs (Samples.samples n) (Samples.samples n) 3000⟩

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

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
  q = a.tdiv b ∧ b * q + a.tmod b = a ∧ (0 ≤ a → 0 < b → 0 ≤ q ∧ q ≤ a ∧ b * q ≤ a ∧ a < b * q + b)
theorem divFacts (a b : Int) : DivFacts a b (a.tdiv b) := by
  refine ⟨rfl, Int.mul_tdiv_add_tmod a b, fun ha hb => ?_⟩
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

/-- A call of a function value. Whoever has one knows that it works for every argument. -/
def call (l : String) (x : K α) : K α := x
@[spec] theorem call.spec (l) (x : K α) : ⦃ At l (Returns x (fun _ => True)) ⦄ call l x ⦃ fun r => x = pure r ⦄ := by
  rw [triple_iff]; intro h; obtain ⟨v, hv, _⟩ := (Returns_iff _ _).mp h; exact (Returns_iff _ _).mpr ⟨v, hv, hv⟩
/-- The result of a program, if there is one. It tells the prover that a program has only one result: from `x = pure a` and `x = pure b` follows `a = b`. -/
def out (x : K α) : Option α := match (x : Option (Except Err α)) with | some (.ok v) => some v | _ => none
theorem out_pure (a : α) : out (pure a) = some a := rfl
grind_pattern out_pure => (pure a : K α)
/-- Numbers with the same value are the same, also inside of `some`. The prover works with values, so it needs to see that `some` only depends on them. -/
def some32 (n : Int) : Option Int32 := some (Int32.ofInt n)
def some64 (n : Int) : Option Int64 := some (Int64.ofInt n)
theorem some32_eq (a : Int32) : some a = some32 a.toInt := by simp [some32]
theorem some64_eq (a : Int64) : some a = some64 a.toInt := by simp [some64]
grind_pattern some32_eq => (some a : Option Int32)
grind_pattern some64_eq => (some a : Option Int64)
/-- `f(x)` for a function value. It has a name because the prover looks for it: that is where it uses what is known about `f`. -/
def app1 (f : α → K ρ) (x : α) : K ρ := f x
def app2 (f : α → β → K ρ) (x : α) (y : β) : K ρ := f x y
def app3 (f : α → β → γ → K ρ) (x : α) (y : β) (z : γ) : K ρ := f x y z
/-- What is known about a function value: for arguments that passed their `init` checks (`P`), it returns, and the result satisfies `E`. -/
def Fn0 (E : ρ → Prop) (f : K ρ) : Prop := Returns f E
def Fn1 (P : α → Prop) (E : α → ρ → Prop) (f : α → K ρ) : Prop := ∀ x, P x → Returns (app1 f x) (E x)
def Fn2 (P : α → Prop) (P₂ : β → Prop) (E : α → β → ρ → Prop) (f : α → β → K ρ) : Prop := ∀ x y, P x → P₂ y → Returns (app2 f x y) (E x y)
def Fn3 (P : α → Prop) (P₂ : β → Prop) (P₃ : γ → Prop) (E : α → β → γ → ρ → Prop) (f : α → β → γ → K ρ) : Prop := ∀ x y z, P x → P₂ y → P₃ z → Returns (app3 f x y z) (E x y z)
@[simp, grind =] theorem Fn0_eq (E : ρ → Prop) (f : K ρ) : Fn0 E f = Returns f E := rfl
theorem Fn1.use {P : α → Prop} {E : α → ρ → Prop} {f : α → K ρ} {x} (h : Fn1 P E f) (p : P x) : Returns (app1 f x) (E x) := h x p
theorem Fn2.use {P : α → Prop} {P₂ : β → Prop} {E : α → β → ρ → Prop} {f : α → β → K ρ} {x y} (h : Fn2 P P₂ E f) (p : P x) (p₂ : P₂ y) : Returns (app2 f x y) (E x y) := h x y p p₂
theorem Fn3.use {P : α → Prop} {P₂ : β → Prop} {P₃ : γ → Prop} {E : α → β → γ → ρ → Prop} {f : α → β → γ → K ρ} {x y z} (h : Fn3 P P₂ P₃ E f) (p : P x) (p₂ : P₂ y) (p₃ : P₃ z) :
    Returns (app3 f x y z) (E x y z) := h x y z p p₂ p₃
grind_pattern Fn1.use => Fn1 P E f, app1 f x
grind_pattern Fn2.use => Fn2 P P₂ E f, app2 f x y
grind_pattern Fn3.use => Fn3 P P₂ P₃ E f, app3 f x y z
theorem Fn1.else (P : α → Prop) (E : α → ρ → Prop) (f : α → K ρ) : Fn1 P E f ∨ ∃ x, P x ∧ ¬Returns (app1 f x) (E x) := by simp only [Fn1]; grind
theorem Fn2.else (P : α → Prop) (P₂ : β → Prop) (E : α → β → ρ → Prop) (f : α → β → K ρ) : Fn2 P P₂ E f ∨ ∃ x y, P x ∧ P₂ y ∧ ¬Returns (app2 f x y) (E x y) := by simp only [Fn2]; grind
theorem Fn3.else (P : α → Prop) (P₂ : β → Prop) (P₃ : γ → Prop) (E : α → β → γ → ρ → Prop) (f : α → β → γ → K ρ) :
    Fn3 P P₂ P₃ E f ∨ ∃ x y z, P x ∧ P₂ y ∧ P₃ z ∧ ¬Returns (app3 f x y z) (E x y z) := by simp only [Fn3]; grind
grind_pattern Fn1.else => Fn1 P E f
grind_pattern Fn2.else => Fn2 P P₂ E f
grind_pattern Fn3.else => Fn3 P P₂ P₃ E f
theorem Returns.weaken {x : K α} {P Q : α → Prop} (h : Returns x P) (w : ∀ r, P r → Q r) : Returns x Q := by
  obtain ⟨v, hv, hp⟩ := (Returns_iff _ _).mp h; exact (Returns_iff _ _).mpr ⟨v, hv, w v hp⟩

/-- To compare values of a type that contains itself. -/
def someEq {a b : α} : Decidable (a = b) → Decidable (some a = some b)
  | isTrue h => isTrue (congrArg some h)
  | isFalse h => isFalse fun e => h (Option.some.inj e)
/-- A class invariant, for a value that may be null. -/
def OptInv (P : α → Prop) : Option α → Prop | none => True | some v => P v
@[simp, grind =] theorem OptInv_none (P : α → Prop) : OptInv P none = True := rfl
@[simp, grind =] theorem OptInv_some (P : α → Prop) (v) : OptInv P (some v) = P v := rfl
instance [DecidablePred P] : Decidable (OptInv P x) := by cases x <;> simp only [OptInv] <;> infer_instance

/-- `R` between two values that may be null, and both are or none is. -/
def Same (R : α → α → Prop) : Option α → Option α → Prop | none, none => True | some x, some y => R x y | _, _ => False
@[simp, grind =] theorem Same_none (R : α → α → Prop) : Same R none none = True := rfl
@[simp, grind =] theorem Same_some (R : α → α → Prop) (x y) : Same R (some x) (some y) = R x y := rfl
@[simp, grind =] theorem Same_left (R : α → α → Prop) (y) : Same R none (some y) = False := rfl
@[simp, grind =] theorem Same_right (R : α → α → Prop) (x) : Same R (some x) none = False := rfl
@[grind →] theorem Same_null {R : α → α → Prop} {a b} (h : Same R a b) : (a = none ↔ b = none) := by cases a <;> cases b <;> simp_all [Same]
instance {R : α → α → Prop} [∀ x y, Decidable (R x y)] : Decidable (Same R a b) := by cases a <;> cases b <;> simp only [Same] <;> infer_instance

/-- How `vcgen` says that a match on `some` failed. -/
theorem not_some {x : Option α} : (∀ v, x = some v → False) = (x = none) := by cases x <;> simp

/-- An object is larger than a nullable property of it, and `some` does not make up for that. -/
@[grind =] theorem sizeOf_some' [SizeOf α] (x : α) : sizeOf (some x) = 1 + sizeOf x := by simp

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

theorem Returns_nn (l) (x : Option α) (P : α → Prop) : Returns (nn l x) P = ∃ v, x = some v ∧ P v := by cases x <;> simp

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
elab "kt_budget " small:(num)? t:tacticSeq : tactic => do
  let outer ← readThe Core.Context
  -- A budget inside of another one cannot spend more than what is left there.
  let spent := (← IO.getNumHeartbeats) - outer.initHeartbeats
  let left := if outer.maxHeartbeats == 0 then 200000 * 1000 else outer.maxHeartbeats - spent
  if left == 0 then throwError "budget: nothing left"
  let limited (x : TacticM Unit) := withCurrHeartbeats <| withTheReader Core.Context ({ · with maxHeartbeats := min left ((small.map (·.getNat)).getD 200000 * 1000) }) x
  tryCatchRuntimeEx (limited (evalTactic t)) fun e => throwError "budget: {e.toMessageData}"
macro "kt_try " t:tacticSeq : tactic => `(tactic| try kt_budget ($t))
open Lean Elab Command in
/-- Functions without `ensures` are transparent to the prover. For a few with several early returns, Lean fails to derive the usual equation, but the general one is enough. -/
elab "kt_transparent " f:ident : command => do
  let before ← get
  elabCommand (← `(attribute [grind =] $f))
  if (← get).messages.hasErrors && !before.messages.hasErrors then
    set before
    elabCommand (← `(attribute [grind =] $(mkIdentFrom f (f.getId.str "eq_def"))))
open Lean Elab Tactic in
/-- `try` that also survives if the simplifier goes round in circles. -/
elab "kt_maybe " t:tacticSeq : tactic => do
  let saved ← saveState
  try tryCatchRuntimeEx (evalTactic t) fun e => throwError "{e.toMessageData}" catch _ => saved.restore

open Lean Elab Tactic in
/-- Tries a tactic on every goal, with a budget for all of them: a false claim often leaves many goals that nothing can close.
First everyone gets what most goals need, and then those that ran out get more. Success costs nothing, so a contract can have many clauses,
but attempts that fail use up the budget.
`kt_goals 20 tac` is for a last attempt with little hope: a false claim would use up the whole budget, so everyone gets an equal share of a small one. -/
elab "kt_goals " small:(num)? t:tacticSeq : tactic => do
  let mut todo := (← getGoals).toArray.zipIdx
  let mut left := (match small with | some n => n.getNat | none => max 300000 (10000 * todo.size)) * 1000
  let mut open_ : Array (MVarId × Nat) := #[]
  let rounds := if small.isSome then [none, none] else [some 40000, some 400000]
  for (round, i) in rounds.zipIdx do
    let mut again := #[]
    for h : k in [0:todo.size] do
      let (g, n) := todo[k]
      setGoals [g]
      let limit := match round with
        | some r => if i == 0 then r * 1000 else min left (r * 1000)
        | none => left / (todo.size - k)
      let mut ranOut := limit == 0
      if limit > 0 then
        let start ← IO.getNumHeartbeats
        let saved ← saveState
        let failed ← try tryCatchRuntimeEx (withCurrHeartbeats <| withTheReader Core.Context ({ · with maxHeartbeats := limit }) (evalTactic t)) (fun e => throwError "budget: {e.toMessageData}"); pure false
          catch _ => saved.restore; pure true
        let used := (← IO.getNumHeartbeats) - start
        ranOut := failed && used ≥ limit
        if small.isSome || i > 0 && failed then left := left - used
      let rest := (← getUnsolvedGoals).toArray.map (·, n)
      if ranOut && i + 1 < rounds.length then again := again ++ rest else open_ := open_ ++ rest
    todo := again
  setGoals ((open_.qsort fun a b => a.2 < b.2).toList.map (·.1))

macro "kt_split_solve" : tactic => `(tactic| (
  all_goals (repeat' apply And.intro)
  all_goals (first | omega | (false_or_by_contra; kt_products; (first | omega | grind)))
  done))
/-! ### Contracts that call functions

`depth(rest) + depth(done) == old(depth(list))` cannot be left to `grind` alone: it would unfold `depth` again and again, and does not find
the calls to which the contract of `depth` has to be applied. `kt_compute` does both in a fixed order. -/

theorem pure_inj {a b : α} : ((pure a : K α) = pure b) = (a = b) := by
  apply propext; constructor
  · intro h; injection h with h; injection h
  · intro h; rw [h]
theorem known_result {x : K α} {P : α → Prop} (h : x = pure a) (h' : ∃ v, x = pure v ∧ P v) : P a := by
  obtain ⟨v, h1, h2⟩ := h'; rw [pure_inj.mp (h.symm.trans h1)]; exact h2
theorem same_result {x : K α} (h : x = pure a) (h' : x = pure b) : a = b := pure_inj.mp (h.symm.trans h')

open Lean Elab Tactic in
/-- Opens the claims about calls in all hypotheses. The goal stays as it is, because it asks for a value that is not known yet. -/
elab "kt_open_calls" : tactic => withMainContext do
  let mut hs := #[]
  for d in ← getLCtx do
    if !d.isImplementationDetail && ((← instantiateMVars d.type).find? (·.isConstOf ``Kt.Returns)).isSome then hs := hs.push (mkIdent d.userName)
  if hs.isEmpty then return
  evalTactic (← `(tactic| try simp only [Kt.Returns_iff] at $[$hs:ident]*))

open Lean Meta in
/-- The parts of a conjunction, each with its proof. -/
partial def parts (t p : Expr) : Array (Expr × Expr) :=
  if t.isAppOfArity ``And 2 then
    let a := t.appFn!.appArg!; let b := t.appArg!
    parts a (mkApp3 (mkConst ``And.left) a b p) ++ parts b (mkApp3 (mkConst ``And.right) a b p)
  else #[(t, p)]

theorem option_cases (x : Option α) : x = none ∨ ∃ v, x = some v := by cases x <;> simp

open Lean Meta in
/-- `cases h` for `h : ∃ x, p x`, without the general machinery of `cases`, which takes much longer when there are many hypotheses. -/
def openExists (g : MVarId) (h : FVarId) : MetaM MVarId := g.withContext do
  let .app (.app (.const _ us) α) p ← instantiateMVars (← h.getType) | throwError "not an existential"
  -- `∃ v, f x = pure v ∧ ..`, and the result of `f x` has a name already
  if let .lam _ _ (.app (.app (.const ``And _) e) _) _ := p then if let some (_, call, r) := e.eq? then if r.isAppOf ``Pure.pure && !call.hasLooseBVars then
    for d in ← getLCtx do
      if d.isImplementationDetail || d.isLet then continue
      let some (_, call', r') := (← instantiateMVars d.type).eq? | continue
      if call' == call && r'.isAppOf ``Pure.pure then
        let q ← mkAppM ``known_result #[d.toExpr, .fvar h]
        let (_, g') ← (← g.assert (← mkFreshUserName `fact) (← instantiateMVars (← inferType q)).headBeta q).intro1P
        return ← g'.tryClear h
  let target ← g.getType
  let name := match p with | .lam n .. => n | _ => `x
  let t ← withLocalDeclD (← mkFreshUserName name) α fun x => do mkForallFVars #[x] (← mkArrow (p.beta #[x]) target)
  let new ← mkFreshExprSyntheticOpaqueMVar t (← g.getTag)
  g.assign (mkAppN (mkConst ``Exists.elim us) #[α, p, target, .fvar h, new])
  let (_, g') ← (← new.mvarId!.clear h).introNP 2
  return g'

open Lean Elab Tactic Meta in
/-- Splits `∧` and `∃` in the hypotheses, replaces variables by what they are equal to, keeps one result for each call,
and tells hypotheses with the same name apart. -/
elab "kt_facts" : tactic => liftMetaTactic fun g => do
  let mut g := g
  let mut go := true
  while go do
    go := false
    -- All `∧` at once and then all `∃`: looking for equations again after each of them would take most of the time.
    let mut split := true
    while split do
      split := false
      let (ands, some_) ← g.withContext do
        let mut ands := #[]
        let mut some_ := none
        for d in ← getLCtx do
          if d.isImplementationDetail || d.isLet then continue
          let t ← instantiateMVars d.type
          if t.isAppOfArity ``And 2 then ands := ands.push (d, t)
          else if some_.isNone && t.isAppOfArity ``Exists 2 then some_ := some d.fvarId
        return (ands, some_)
      if !ands.isEmpty then
        let mut new := #[]
        for (d, t) in ands do for (t, p) in parts t d.toExpr do new := new.push { userName := d.userName, type := t, value := p }
        g ← (← g.assertHypotheses new).2.tryClearMany (ands.map (·.1.fvarId)); split := true
      else if let some h := some_ then
        g ← openExists g h; split := true
    if let some g' ← observing? (substVars g) then
      if g' != g then g := g'; go := true
    let same ← g.withContext do
      let mut same := #[]
      for d in ← getLCtx do
        if d.isImplementationDetail || d.isLet then continue
        if let some (_, a, b) := (← instantiateMVars d.type).eq? then if a == b then same := same.push d.fvarId
      return same
    unless same.isEmpty do g ← g.tryClearMany same
    if go then continue
    -- `length x = pure a` and `length x = pure b`: the simplifier would go round in circles.
    let twice ← g.withContext do
      let mut seen : Array (Expr × Expr × LocalDecl) := #[]
      for d in ← getLCtx do
        if d.isImplementationDetail || d.isLet then continue
        let some (_, call, result) := (← instantiateMVars d.type).eq? | continue
        unless result.isAppOf ``Pure.pure do continue
        if let some (_, first, h) := seen.find? (·.1 == call) then return some (h, first, d, result)
        seen := seen.push (call, result, d)
      return none
    if let some (h, first, h', result) := twice then
      if first != result then
        g ← g.withContext do
          let p ← mkAppM ``same_result #[h.toExpr, h'.toExpr]
          return (← (← g.assert (← mkFreshUserName `same) (← inferType p) p).intro1P).2
      g ← g.clear h'.fvarId; go := true
  g.withContext do
    let mut l ← getLCtx
    let mut n := 0
    for d in l do
      if !d.isImplementationDetail && d.userName.hasMacroScopes && (← isProp d.type) then n := n + 1; l := l.setUserName d.fvarId (← mkFreshUserName (Name.mkSimple s!"fact{n}"))
    let m ← mkFreshExprMVarAt l (← getLocalInstances) (← g.getType) .syntheticOpaque
    g.assign m
    return [m.mvarId!]

/-- Closes the goal with the help of `kt_products`, or leaves it as it was. -/
macro "kt_nonlinear" : tactic => `(tactic| kt_try (
  (try subst_vars)
  (try simp +zetaDelta only [Kt.At_eq, Kt.meet_and, Kt.Fn0_eq, kt_unfold, Int32.reduceToInt, Int64.reduceToInt] at *)
  first
  | kt_budget ((try simp); kt_split_solve)
  | kt_budget (simp [*]; kt_split_solve)
  -- Inside of a loop with `return`, the invariants only hold for `ret = none`, which has to be found first.
  | kt_budget ((simp only [Bool.false_eq_true, or_false] at *); kt_facts; (try simp only [forall_const] at *); kt_facts; (try simp); kt_split_solve)))

open Lean Elab Tactic Meta in
/-- `kt_instances [k, ..] [f, ..]`: applies the contracts `k` to every call of the functions `f` in the goal and the hypotheses. -/
elab "kt_instances" "[" ks:ident,* "]" "[" fs:ident,* "]" : tactic => do
  let names ← fs.getElems.mapM fun f => realizeGlobalConstNoOverload f
  let isCall (e : Expr) := e.getAppFn.isConst && names.contains e.getAppFn.constName!
  let contracts ← withMainContext <| ks.getElems.filterMapM fun k => return (← getLCtx).findFromUserName? k.getId
  let known ← withMainContext do
    let mut props := #[← instantiateMVars (← getMainTarget)]
    for d in ← getLCtx do
      if !d.isImplementationDetail && !(contracts.any (·.fvarId == d.fvarId)) then props := props.push (← instantiateMVars d.type)
    return props
  let mut calls : Array Expr := #[]
  for t in known do for e in subterms t do
    if isCall e && !e.hasLooseBVars && !calls.contains e then calls := calls.push e
  for k in contracts do
    for e in calls.toList.take 24 do
      liftMetaTactic fun g => g.withContext do
        let (xs, bs, body) ← forallMetaTelescope (← instantiateMVars k.type)
        let some p := (subterms body).find? fun p => isCall p && p.getAppNumArgs == e.getAppNumArgs && p.getAppFn == e.getAppFn | return [g]
        unless ← isDefEq p e do return [g]
        let mut v := k.toExpr
        for (x, _) in xs.zip bs do
          if ← isProp (← inferType x) then break
          v := mkApp v (← instantiateMVars x)
        let t ← instantiateMVars (← inferType v)
        if t.hasExprMVar || known.contains t then return [g]
        let (_, g) ← (← g.assert (← mkFreshUserName `call) t v).intro1P
        return [g]
    -- Otherwise the simplifier would find the general claim and drop its own instances as known.
    liftMetaTactic fun g => return [← g.tryClear k.fvarId]
open Lean Elab Tactic Meta in
/-- An enum value that is compared with some of the entries must be one of the others if it is none of these. `grind` does not know that by itself. -/
elab "kt_enums" : tactic => liftMetaTactic fun g => g.withContext do
  let env ← getEnv
  let mut props := #[← instantiateMVars (← g.getType)]
  for d in ← getLCtx do if !d.isImplementationDetail then props := props.push (← instantiateMVars d.type)
  let mut facts : Array Expr := #[]
  for t in props do for e in subterms t do
    let some (.const n _, a, b) := e.eq? | continue
    if !env.contains (n.str "all'") then continue
    for x in [a, b] do if !x.hasLooseBVars && !(x.isConst && env.isConstructor x.constName!) then
      let p := mkApp (mkConst (n.str "all'")) x
      if !facts.contains p then facts := facts.push p
  let mut g := g
  for p in facts do g := (← (← g.assert (← mkFreshUserName `entries) (← inferType p) p).intro1P).2
  return [g]
open Lean Elab Tactic Meta in
/-- What a contract says about a call only holds if the precondition does. This proves the preconditions, so that the results are known.
Otherwise `grind` would try every number that it can find as the result. -/
elab "kt_premises" : tactic => do
  for h in (← withMainContext getLCtx).getFVarIds do
    let found ← withMainContext do
      let some d := (← getLCtx).find? h | return none
      if d.isImplementationDetail || d.isLet then return none
      let .forallE _ a b _ ← instantiateMVars d.type | return none
      return if !b.hasLooseBVars && (b.find? (·.isConstOf ``Pure.pure)).isSome && (← isProp a) then some (a, b, d.userName) else none
    let some (a, b, name) := found | continue
    let saved ← saveState
    try
      let p ← withMainContext <| mkFreshExprSyntheticOpaqueMVar a
      let rest ← Tactic.run p.mvarId! (evalTactic (← `(tactic| kt_budget 10000 (first | omega | grind))))
      unless rest.isEmpty do throwError "still open"
      liftMetaTactic fun g => do
        let (_, g) ← (← g.assert name b (mkApp (.fvar h) (← instantiateMVars p))).intro1P
        return [← g.tryClear h]
    catch _ => saved.restore
open Lean Elab Tactic Meta in
/-- Functions like `if (list == null) 0 else list.id` leave a `match` behind when nothing is known about `list`, and `same(a, b)` stays as it is
when only `a` is known. Claims about `x!!` need a value of `x`. This looks at both cases, for at most three such values. `grind` would rather compare the branches of all the matches
with each other, and give up. Fails if there is no such value. -/
elab "kt_matches" "[" fs:ident,* "]" : tactic => do
  let names ← fs.getElems.mapM fun f => realizeGlobalConstNoOverload f
  let known (x : Expr) := x.isAppOf ``Option.none || x.isAppOf ``Option.some
  let before ← getGoals
  for _ in [0:3] do
    let mut open_ := #[]
    for g in ← getGoals do
      setGoals [g]
      let found ← withMainContext do
        let mut props := #[← instantiateMVars (← getMainTarget)]
        for d in ← getLCtx do if !d.isImplementationDetail && !d.isLet then if ← isProp d.type then props := props.push (← instantiateMVars d.type)
        for t in props do for e in subterms t do
          let args := e.getAppArgs
          let args := if let some i := isMatcherAppCore? (← getEnv) e then args.extract i.getFirstDiscrPos (i.getFirstDiscrPos + i.numDiscrs)
            else if e.getAppFn.isConst && names.contains e.getAppFn.constName! && args.any known then args
            -- `∃ v, x = some v ∧ ..`, which is what `x!!` in a contract becomes
            else if let some (.lam _ _ b _) := (if e.isAppOfArity ``Exists 2 then some e.appArg! else none) then
              if let some (_, x, .app (.app (.const ``Option.some _) _) (.bvar 0)) := (if b.isAppOfArity ``And 2 then b.appFn!.appArg! else b).eq? then #[x] else #[]
            else #[]
          for x in args do
            if !x.hasLooseBVars && !known x then if (← whnfR (← inferType x)).isAppOf ``Option then return some x
        return none
      if let some x := found then
        let saved ← saveState
        try
          let x ← withMainContext <| Term.exprToSyntax x
          evalTactic (← `(tactic| (rcases Kt.option_cases $x with h | ⟨_, h⟩) <;> (try simp only [h] at *)))
        catch _ => saved.restore
      open_ := open_ ++ (← getUnsolvedGoals).toArray
    setGoals open_.toList
  if (← getGoals) == before then throwError "nothing to split"

/-- `!!b`, where the inner `!` comes from the code and the outer one from a contract. -/
theorem not_decide_not (b : Bool) : (!decide (¬ (b = true))) = b := by cases b <;> rfl
theorem returns_of_eq {x : K α} {v : α} (h : x = pure v) : Returns x (fun r => r = v) := (Returns_iff x _).mpr ⟨v, h, rfl⟩
open Lean Elab Tactic Meta in
/-- `same(a, b) = pure true` as a claim about the result, if something is known about the arguments. Then the simplifier can look into the function. -/
elab "kt_close_calls" "[" fs:ident,* "]" : tactic => do
  let names ← fs.getElems.mapM fun f => realizeGlobalConstNoOverload f
  liftMetaTactic fun g => g.withContext do
    let mut g := g
    for d in ← getLCtx do
      if d.isImplementationDetail || d.isLet then continue
      let some (_, call, result) := (← instantiateMVars d.type).eq? | continue
      if result.isAppOf ``Pure.pure && call.getAppFn.isConst && names.contains call.getAppFn.constName! && call.getAppArgs.any (·.isAppOf ``Option.some) then
        g ← g.withContext do
          let p ← mkAppM ``returns_of_eq #[d.toExpr]
          return (← (← (← g.assert (← mkFreshUserName `call) (← inferType p) p).intro1P).2.tryClear d.fvarId)
    return [g]
/-- `kt_compute [f, ..] [k, ..] [i, ..]`: computes with the functions `f` as far as their arguments are known, uses the contracts `k` for the other calls,
and leaves the rest to `grind`. The class invariants `i` contain such calls themselves. -/
macro "kt_compute" "[" fs:ident,* "]" "[" ks:ident,* "]" "[" is:ident,* "]" : tactic => do
  let rules := #[``Kt.Returns_bind, ``Kt.Returns_pure, ``Kt.Returns_ite, ``Kt.Returns_nn, ``Kt.Returns_req, ``Kt.Returns_known, ``Kt.Returns_chk32, ``Kt.Returns_chk64,
    ``Kt.Returns_div32, ``Kt.Returns_div64, ``Kt.Returns_rem32, ``Kt.Returns_rem64, ``Kt.At_eq, ``Kt.meet_and, ``Kt.pure_inj, ``decide_eq_true_eq, ``Int32.reduceToInt,
    ``Int64.reduceToInt, ``Option.some.injEq, ``true_implies, ``reduceCtorEq, ``reduceIte, ``or_false, ``false_or, ``or_true, ``true_or, ``and_true, ``true_and, ``and_false,
    ``false_and, ``false_implies, ``implies_true, ``not_true_eq_false, ``not_false_eq_true, ``exists_eq_left', ``Classical.not_not, ``Bool.decide_eq_true, ``Kt.not_decide_not,
    ``Int.add_zero, ``Int.zero_add, ``Int.sub_zero] -- without these, `0 = x + 0` would rewrite 0 forever
  let lemmas (fs : Array Lean.Ident) : Lean.MacroM (Array (Lean.TSyntax `Lean.Parser.Tactic.simpLemma)) := fs.mapM fun f => `(Lean.Parser.Tactic.simpLemma| $f:ident)
  let ss ← lemmas (fs.getElems ++ is.getElems ++ rules.map Lean.mkIdent)
  let known ← lemmas (is.getElems ++ rules.map Lean.mkIdent)
  `(tactic| (
    -- Often the results of all calls are known already, and looking into the functions would only make it harder.
    (kt_maybe simp +zetaDelta only [$known,*] at *)
    all_goals kt_facts
    all_goals (kt_maybe simp_all only [$known,*])
    all_goals kt_facts
    all_goals (try kt_budget 6000 (kt_open_calls; kt_facts; grind))
    all_goals (kt_maybe simp +zetaDelta only [$ss,*] at *)
    all_goals kt_facts
    all_goals (kt_maybe simp_all only [$ss,*])
    all_goals kt_facts
    all_goals kt_instances [$ks,*] [$fs,*]
    all_goals (kt_maybe simp_all only [$ss,*])
    all_goals kt_facts
    all_goals kt_open_calls
    all_goals kt_facts
    all_goals (kt_maybe simp_all only [$ss,*])
    all_goals kt_facts
    all_goals kt_premises
    all_goals kt_facts
    all_goals (kt_maybe simp only [$ss,*, *])
    -- `-funext`: without it, `grind` compares each `fun v => …` in the goal with every other one, which takes minutes if the claim is wrong.
    -- After a split, what can be proved needs little work.
    all_goals first
      | kt_budget 60000 (grind -funext)
      | (kt_matches []; all_goals kt_facts; all_goals (repeat' apply And.intro); all_goals kt_budget 15000 (grind -funext))
      | (kt_matches [$fs,*]; all_goals kt_close_calls [$fs,*]; all_goals (kt_maybe simp only [$ss,*] at *); all_goals kt_facts; all_goals kt_open_calls; all_goals kt_facts; all_goals (repeat' apply And.intro); all_goals kt_budget 15000 (grind -funext))
      | (kt_matches []; all_goals kt_facts; all_goals (repeat' apply And.intro); all_goals kt_budget 70000 (grind -funext))
      | (grind -funext)))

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
def maybe (g : ReaderT (Array Int) (StateM UInt64) α) : ReaderT (Array Int) (StateM UInt64) (Option α) := do
  if (← pick 3) = 0 then return none else return some (← g)
instance : Samples Unit := ⟨fun _ => return ()⟩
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

def outcome [Repr α] (x : K α) (describe : α → String := fun v => s!"returns {repr v}") : String := match x with
  | none => "does not terminate"
  | some (.error .overflow) => "integer overflow"
  | some (.error .divByZero) => "division by zero"
  | some (.error .nullPointer) => "null dereference"
  | some (.error .classCast) => "failed cast"
  | some (.error .thrown) => "throws"
  | some (.ok v) => describe v

/-! ### Reporting open goals with their Kotlin positions -/
open Lean Elab Tactic Meta in
/-- Turn every open goal into one machine-readable error carrying the `At` label. If there is none, a file says at once that this proof is finished:
Lean prints everything in the order of the source, so it would be lost if another proof runs out of time. -/
elab "kt_report" : tactic => do
  let goals ← getUnsolvedGoals
  if goals.isEmpty then if let some n ← Term.getDeclName? then try IO.FS.withFile "done.txt" .append (·.putStrLn n.toString) catch _ => pure ()
  for g in goals do
    g.withContext do
      let t := (← instantiateMVars (← g.getType)).consumeMData
      let loc := match t.getAppFnArgs with
        | (``Kt.At, #[.lit (.strVal s), _]) => s
        | _ => "?"
      let hyps ← (← getLCtx).foldlM (init := #[]) fun acc d => do
        if d.isImplementationDetail then return acc
        let ty ← instantiateMVars d.type
        if d.userName.eraseMacroScopes != `entries && (← isProp ty) then
          let s := toString (← ppExpr ty)
          if s.length > 300 then return acc
          return acc.push s
        return acc
      logError m!"KT-OPEN⟦{loc}⟧⟦{← ppExpr (match t.getAppFnArgs with | (``Kt.At, #[_, p]) => p | _ => t)}⟧⟦{String.intercalate "; " hyps.toList}⟧"
      g.admit
end Kt

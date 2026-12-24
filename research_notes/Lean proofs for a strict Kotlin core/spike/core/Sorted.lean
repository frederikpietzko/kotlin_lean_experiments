/-! Hand-written proofs for Sorted.kt. -/

theorem bank.core.insertSorted.proof : bank.core.insertSorted.Obligation := by
  intro x xs ih
  unfold bank.core.insertSorted
  vcgen [ih] with (try finish)
  all_goals (try cases ‹bank.core.IntList›) <;> grind

/-- `append` as a total function: the generated definition always returns. -/
def app : bank.core.IntList → bank.core.IntList → bank.core.IntList
  | .Nil, ys => ys
  | .Cons h t, ys => .Cons h (app t ys)

theorem append_eq (xs ys) : bank.core.append xs ys = pure (app xs ys) := by
  induction xs with
  | Nil => rw [bank.core.append]; rfl
  | Cons h t ih => rw [bank.core.append]; simp [ih, app]

theorem app_assoc (a b c) : app (app a b) c = app a (app b c) := by
  induction a with
  | Nil => rfl
  | Cons h t ih => simp [app, ih]

theorem bank.core.appendAssociative.proof : bank.core.appendAssociative.Obligation := by
  intro _ a b c
  rw [Kt.triple_iff]
  simp [bank.core.appendAssociative, append_eq, app_assoc]

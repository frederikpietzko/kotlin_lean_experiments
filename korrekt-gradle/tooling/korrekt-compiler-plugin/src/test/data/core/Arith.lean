/-! Hand-written proofs for Arith.kt. The statements (`….Obligation`) are generated from the Kotlin contracts. -/

/-- 0 ≤ amount * basisPoints ≤ amount * 10000 is nonlinear, so it is supplied as a hint. -/
theorem bank.core.feeCents.proof : bank.core.feeCents.Obligation := by
  intro amount basisPoints
  unfold bank.core.feeCents
  have lo := @Int.mul_nonneg amount.toInt basisPoints.toInt
  have hi := @Int.mul_le_mul_of_nonneg_left basisPoints.toInt 10000 amount.toInt
  vcgen with (try finish)
  all_goals grind

/-- i ≤ 65534 bounds i * (i + 1), and with it the running sum. -/
theorem bank.core.sumTo.proof : bank.core.sumTo.Obligation := by
  intro n
  unfold bank.core.sumTo
  vcgen with (try finish)
  have hi := @Int.mul_le_mul i.toInt (i.toInt + 1) 65534 65535
  have lo := @Int.mul_nonneg i.toInt (i.toInt + 1)
  grind

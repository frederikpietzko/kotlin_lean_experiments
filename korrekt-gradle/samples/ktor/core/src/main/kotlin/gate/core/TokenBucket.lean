/-! Hand-written proof for TokenBucket.kt. The statement (`….Obligation`) is generated from the Kotlin contracts. -/

/-- Waiting at least as long as told refills at least what was missing. The one step that needs help is
    `retry * rate ≤ (then - now) * rate`: a product of two variables, where neither bound is a number. -/
theorem gate.core.waitingIsEnough.proof : gate.core.waitingIsEnough.Obligation := by
  intro request refill policy limited before «then»
  unfold gate.core.waitingIsEnough gate.core.request.Contract at *
  vcgen [request] with (try finish)
  rename_i _ ht _
  -- What the two contracts say about the bucket now, about its state later, and about the earlier request.
  obtain ⟨later, hl, _⟩ := (Kt.Returns_iff _ _).mp ((Kt.triple_iff _ _ _).mp (refill policy t.bucket «then») (by grind))
  obtain ⟨verdict, hv, _⟩ := (Kt.Returns_iff _ _).mp ((Kt.triple_iff _ _ _).mp (request policy before t.bucket.updated) (by grind))
  have enough := @Int.mul_le_mul_of_nonneg_right t.retryAfterMillis.toInt («then».millis.toInt - t.bucket.updated.millis.toInt) policy.perSecond.toInt
  clear request refill
  subst ht
  simp [hl, hv] at *
  grind

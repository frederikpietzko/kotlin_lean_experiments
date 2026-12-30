package korrekt.lean

import korrekt.pipeline.Problem
import java.io.File

/*
 * What the translator to Lean and the checker with Lean agree on: the form of a problem, and the runtime that generated code is written
 * against. Whoever writes another checker for Lean problems, or another translator for the Lean checker, needs only this.
 */

/** The proof automation in the runtime and the base names of the checker were tested with this version only. */
const val LEAN_VERSION = "4.37.1"

/** `Korrekt/Rt.lean`: the model of Kotlin in Lean (numbers, errors, loops), and the tactics `kt_…` that prove things about it. */
object LeanRuntime {
    val source: String by lazy { LeanRuntime::class.java.getResource("/korrekt/lean/Korrekt/Rt.lean")!!.readText() }
}

/** A verified Kotlin file: where it is, and what the positions in the generated Lean call it. */
class LeanSource(val path: String, val label: String)

/**
 * The claim about one function `name`. [auto]: the theorem `name.proof` with the automatic proof. [check]: the theorem `name.verified`, which
 * follows from any proof of `name.proof`. [cex]: a search for a counterexample, or empty. [renamed]: Lean names of variables that have another
 * name in Kotlin. [readable], [path] and [line]: the function for people, and where its code is.
 */
class LeanContract(val name: String, val auto: String, val check: String, val cex: String, val renamed: Map<String, String>, val readable: String, val path: String, val line: Int)

/** [definitions]: the module `Gen`, with the model of the core and for each function what is to be proved. */
class LeanProblem(val definitions: String, val contracts: List<LeanContract>, val sources: List<LeanSource>) : Problem {
    override val format get() = FORMAT
    override val claims get() = contracts.size
    override fun write(directory: File) { directory.mkdirs(); File(directory, "Gen.lean").writeText(definitions) }

    companion object { const val FORMAT = "lean" }
}

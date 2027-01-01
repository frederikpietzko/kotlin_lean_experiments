package korrekt.viper.translator

/*
 * Viper as a tree, second part: the statements of a proof. The code of a function is translated to this tree once. Its method is printed
 * from the tree (VprMethod.kt), and what the function is as a fact is computed from the same tree (VprDefinition.kt). So the checks of the
 * code and the definition that other proofs use cannot say different things.
 */

/** A place in the Kotlin code: the label of its file as in `ViperSource.label`, and the line and the column, both counted from 1. */
data class Spot(val label: String, val line: Int, val column: Int) {
    override fun toString() = "$label:$line:$column"
}

/**
 * A label as the frontend writes it for every backend, `File.kt:12:5 overflow`, as its place and the rest, which is what could not be
 * proved there. It is read exactly as the Lean checker reads it. Null if [loc] has another form.
 */
fun spot(loc: String): Pair<Spot, String>? =
    Regex("(.+?\\.kt):(\\d+):(\\d+) (.*)").matchEntire(loc)?.destructured?.let { (label, line, column, what) -> Spot(label, line.toInt(), column.toInt()) to what }

sealed class St

/**
 * Declares the variable [name]. With a [value] it has that value from here on. Without one it is some value of its [type] that nobody
 * knows, until something is assigned to it. A name is declared once in a method, in front of every statement that reads or assigns the
 * variable, and at any depth: the printer moves all declarations to the top, so the variable can be used after the branch that declared it.
 */
data class Local(val name: String, val type: Ty, val value: Ex? = null) : St()

data class Assign(val name: String, val value: Ex) : St()

/** From here on [name] is some value of its [type] that nobody knows: everything that was known about the variable is forgotten. */
data class Havoc(val name: String, val type: Ty) : St()

/**
 * One claim that the prover has to decide, with the place [at] in the Kotlin code and the words [what] that an error names
 * (`cannot prove in f: <what>`). The words and the label of the place are one line each: the table of the checks has a row for each check.
 *
 * [kept]: what the code after the check knows. True: the claim, whether or not it could be proved. That is right where the result of the
 * checked operation implies it, as for an overflow or a null check. False: nothing. The claim is then judged in a branch of its own that
 * ends, so a claim that fails neither hides a later one nor helps it.
 *
 * [runtime]: whether the check is part of what the code does. True: where the claim is false the Kotlin code throws, as for an overflow,
 * a division by zero, a null check, `require`, the init check of a constructor or the call of a function value. Then the function returns
 * only if the claim holds, and its definition says so. False: the claim is only something to prove, as for a `requires` clause of a
 * called function, a measure, an invariant or an `ensures` clause. The definition leaves it out.
 */
data class Check(val claim: Ex, val at: Spot, val what: String, val kept: Boolean, val runtime: Boolean) : St()

/** A check from a label of the frontend, see [spot]. */
fun check(claim: Ex, loc: String, kept: Boolean, runtime: Boolean): Check {
    val (at, what) = requireNotNull(spot(loc)) { "not the label of a check: $loc" }
    return Check(claim, at, what, kept, runtime)
}

/**
 * States a [fact] without a proof. It may only say what a statement in front of it implies, such as what a division gives or the `ensures`
 * clauses of a function after its call. The definition of the function therefore leaves it out. `Assume(FALSE)` ends the way through the
 * code, which is what the round of a loop does; code with it has no definition.
 *
 * [optional]: the fact is one that the proof may use and does not need, namely the definitions of functions. The line of this statement
 * is then one of the `definitions` lines of the method (see `ViperFunction.definitions`): the checker also tries the proof without it.
 */
data class Assume(val fact: Ex, val optional: Boolean = false) : St()

/**
 * The values of a call of the core function with the Viper name [function]: [target], if there is one, becomes what the call returns, and
 * for each (parameter of the function, variable) of [outs] the variable becomes what that changed parameter is afterwards. That the call
 * returns is assumed. Everything at [Level.TOP]. The checks of the `requires` clauses come in front of this statement and the [Assume] of
 * the `ensures` clauses behind it, as statements of their own.
 *
 * The variables that are written must differ from each other and must not occur in [args]: the arguments are those from before the call.
 */
data class CallCore(val target: String?, val function: String, val args: List<Ex>, val outs: List<Pair<String, String>> = emptyList()) : St()

/**
 * Two ways through the code. The report of the checks follows [then] first, and with it the code behind the branch (see [Method.print]):
 * [then] has to be the side that the Lean backend proves first, if both backends are to name the same checks first.
 */
data class Branch(val test: Ex, val then: List<St>, val otherwise: List<St> = emptyList()) : St()

/**
 * A branch that is taken or not, nobody knows which. With [round] the [body] is one round of a loop: the printer ends it, so nothing of
 * it reaches the code behind it, and its checks come late in the report (see [Method.print]).
 */
data class Choice(val body: List<St>, val round: Boolean = false) : St()

/** Leaves the function. The statements in front of it have given the result and the changed parameters their values. */
object Return : St() {
    override fun toString() = "Return"
}

/** A place that the code must not get to, such as a `throw`: the claim `false`, which is part of what the code does, and the end of the way. */
data class Unreachable(val at: Spot, val what: String) : St()

/** [Unreachable] from a label of the frontend, see [spot]. */
fun unreachable(loc: String): Unreachable {
    val (at, what) = requireNotNull(spot(loc)) { "not the label of a check: $loc" }
    return Unreachable(at, what)
}

/** A line for people who read the generated program. */
data class Comment(val text: String) : St()

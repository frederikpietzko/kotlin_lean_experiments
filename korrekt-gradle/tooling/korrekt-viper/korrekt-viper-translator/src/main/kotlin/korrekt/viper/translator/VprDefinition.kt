package korrekt.viper.translator

/*
 * What a function is, as a fact for the proofs that may look into it: for which arguments its code returns, and what it returns then.
 * These terms are not translated from the Kotlin code a second time. They are computed from the statements of the proof method, so a
 * definition cannot say anything else than the code whose checks are proved.
 */

/**
 * What the code of a function does, as terms over its parameters. [ok]: the code returns for these arguments (no check that is part of the
 * code fails, no place that must not be reached is reached, every called function returns). [value]: what it returns then. [outs]: what
 * each changed parameter is then, with the name of the parameter. [value] and [outs] mean nothing where [ok] is false, so a fact has to
 * say them behind it:
 * `forall a :: { h$$ok(a) } { h$$val(a) }  h$$ok(a) == ok && (h$$ok(a) ==> h$$val(a) == value && h$$out$p(a) == out_p)`.
 *
 * [value] is null for a function without a result. If the code never returns, [ok] is `false`, [value] is null and [outs] is empty.
 */
class Definition(val ok: Ex, val value: Ex?, val outs: List<Pair<String, Ex>>) {
    /** How many parts the terms have together. */
    val size: Int get() = ok.size + (value?.size ?: 0) + outs.sumOf { it.second.size }
}

/**
 * The definition of the core function with the Viper name [function] from the statements of its code, or null if the code has none that
 * this function can give.
 *
 * [body] is the code as it is in the proof method, with the statements that give the result and the changed parameters their first
 * values. [parameters] are the names that the terms may mention. [result] is the variable that holds the result at a [Return] and at the
 * end of the code, null for a function that returns nothing. [outs] has, for each changed parameter, its name and the variable that holds
 * the object. [fresh] gives names for `let` that occur nowhere else in the program.
 *
 * How the statements are read:
 * - [Check] with `runtime`: the code only goes on if the claim holds. Without `runtime` the check is left out.
 * - [Unreachable]: the code does not return on this way.
 * - [CallCore]: the code only goes on if the call returns, and the written variables are the parts of the call.
 * - [Assume]: left out, because it only says what the statements in front of it imply.
 * - [Branch]: a conditional term. The variables that the branches assign are joined (`test ? then : otherwise`) and the code behind the
 *   branch is read once, so the terms grow with the length of the code and not with the number of ways through it. If a branch has left
 *   the function, the code behind it counts for the other ways only.
 * - [Local] and [Assign]: the value is put where the variable is read. A value that is read more than once is bound with `let`.
 * - [Return], and the end of the code: the terms end with the values that the variables for the result and the changed parameters have.
 *
 * The terms come ready for a fact: without marks of built values, with the calls of [function] itself at [Level.MIDDLE] and all other
 * calls at [Level.TOP], and with a new name for everything they bind.
 *
 * Null, never a guess, if
 * - the code has a [Havoc], a [Choice] or an `Assume(FALSE)` where it can get to (a loop has no definition);
 * - an expression that the code computes with has a quantifier (the claims of checks that are no part of the code do not count);
 * - the terms together have more than [limit] parts;
 * - a term would mention a variable that is no parameter: something was read that nothing was assigned to.
 *
 * A name that the code binds must not be the name of one of its variables. Otherwise this throws, like `subst`.
 */
fun definition(
    function: String, parameters: List<String>, body: List<St>, result: String?, outs: List<Pair<String, String>>, fresh: () -> String, limit: Int,
): Definition? {
    val known = parameters.toSet()
    val definer = Definer(known, listOfNotNull(result) + outs.map { it.second })
    val flow = definer.flow(body + Return, emptyMap()) ?: return null
    val terms = (listOf(flow.ok) + (flow.values ?: emptyList())).map { definer.resolve(it) }
    if (terms.sumOf { it.size } > limit) return null
    if (terms.any { term -> term.free().any { it !in known } }) return null
    val ready = terms.map { term -> term.renamed(fresh, emptyMap()).atLevel { if (it.function == function) Level.MIDDLE else Level.TOP } }
    if (flow.values == null) return Definition(ready[0], null, emptyList())
    val first = if (result == null) 1 else 2
    return Definition(ready[0], if (result == null) null else ready[1], outs.mapIndexed { i, (parameter, _) -> parameter to ready[first + i] })
}

/** What every variable is at one place of the code: a parameter, a number, a truth value, or a name of [Definer.bindings]. */
private typealias Values = Map<String, Ex>

private fun both(a: Ex, b: Ex): Ex = when { a == FALSE || b == FALSE -> FALSE; a == TRUE -> b; b == TRUE -> a; else -> Op(Bin.AND, a, b) }
private fun choose(test: Ex, a: Ex, b: Ex): Ex = when { a == b -> a; a == TRUE && b == FALSE -> test; a == FALSE && b == TRUE -> Not(test); else -> Cond(test, a, b) }
private fun choose(test: Ex, a: List<Ex>?, b: List<Ex>?): List<Ex>? = when { a == null -> b; b == null -> a; else -> a.zip(b) { x, y -> choose(test, x, y) } }
/** Small enough to be written again wherever it is read. */
private fun atom(e: Ex) = e is Var || e is Num || e is Truth || e is App && e.args.isEmpty()

/** Reads the statements of one function. Its classes are inside of it, so that their names are free for the rest of the package. */
private class Definer(private val parameters: Set<String>, private val watched: List<String>) {
    /**
     * What a stretch of code does. [ok]: it does not fail. [returned]: it left the function; this and the rest only mean something where
     * [ok] holds. [values]: the result and the changed parameters where it left the function; null if it never does, and then [returned]
     * is `false`. [after]: the variables where it got to its end; null if it never does.
     */
    class Flow(val ok: Ex, val returned: Ex, val values: List<Ex>?, val after: Values?)

    /** What stands between a place of the code and its end, and so decides about the code behind it. */
    private sealed class Passed
    /** Something that must hold for the code to go on. */
    private class Needs(val claim: Ex) : Passed()
    /** A branch that left the function on some ways, see [Flow]. */
    private class Left(val ok: Ex, val returned: Ex, val values: List<Ex>) : Passed()

    /**
     * Every value that is not an atom, under a name of its own, in the order in which the code computes them: a value only mentions names
     * from before it. The names are not Viper names; [resolve] puts the values in their places.
     */
    private val bindings = ArrayList<Pair<String, Ex>>()

    private fun bind(value: Ex): Ex = if (atom(value)) value else Var("#${bindings.size}").also { bindings += it.name to value }

    /** [e] as it is at a place with these [values], or null if it has a quantifier. */
    private fun read(e: Ex, values: Values): Ex? {
        var quantified = false
        e.each { if (it is Forall) quantified = true }
        return if (quantified) null else e.unmarked().subst(values)
    }

    /** A variable is what the way that was taken made it. Where the ways agree, nothing has to be chosen. */
    private fun joined(test: Ex, a: Values, b: Values): Values {
        val all = LinkedHashMap<String, Ex>()
        for (name in a.keys + b.keys) { val x = a[name] ?: Var(name); val y = b[name] ?: Var(name); all[name] = if (x == y) x else bind(Cond(test, x, y)) }
        return all
    }

    fun flow(statements: List<St>, start: Values): Flow? {
        var values = start
        val passed = ArrayList<Passed>()
        var end = null as Flow?
        for (s in statements) {
            when (s) {
                is Comment -> {}
                is Assume -> if (s.fact == FALSE) return null
                is Havoc, is Choice -> return null
                is Check -> if (s.runtime) passed += Needs(read(s.claim, values) ?: return null)
                is Unreachable -> end = Flow(FALSE, FALSE, null, null)
                Return -> end = Flow(TRUE, TRUE, watched.map { values[it] ?: Var(it) }, null)
                is Local -> values = when {
                    s.value != null -> values + (s.name to bind(read(s.value, values) ?: return null))
                    // Unknown from here on. Written as itself, it would be taken for the parameter of that name.
                    s.name in parameters -> return null
                    else -> values + (s.name to Var(s.name))
                }
                is Assign -> values = values + (s.name to bind(read(s.value, values) ?: return null))
                is CallCore -> {
                    val args = s.args.map { bind(read(it, values) ?: return null) }
                    passed += Needs(Core(s.function, Part.Ok, Level.TOP, args))
                    if (s.target != null) values = values + (s.target to bind(Core(s.function, Part.Val, Level.TOP, args)))
                    for ((parameter, variable) in s.outs) values = values + (variable to bind(Core(s.function, Part.Out(parameter), Level.TOP, args)))
                }
                is Branch -> {
                    val test = bind(read(s.test, values) ?: return null)
                    val a = flow(s.then, values) ?: return null
                    val b = flow(s.otherwise, values) ?: return null
                    val ok = choose(test, a.ok, b.ok)
                    val returned = choose(test, a.returned, b.returned)
                    val left = choose(test, a.values, b.values)
                    val after = when { a.after == null -> b.after; b.after == null -> a.after; else -> joined(test, a.after, b.after) }
                    if (after == null) end = Flow(ok, returned, left, null)
                    else { passed += if (left == null) Needs(ok) else Left(ok, bind(returned), left); values = after }
                }
            }
            // What stands behind a statement that the code never gets past is not read.
            if (end != null) break
        }
        var ok = end?.ok ?: TRUE
        var returned = end?.returned ?: FALSE
        var left = end?.values
        for (p in passed.asReversed()) when (p) {
            is Needs -> ok = both(p.claim, ok)
            is Left -> {
                ok = both(p.ok, choose(p.returned, TRUE, ok))
                left = choose(p.returned, p.values, left)
                returned = choose(p.returned, TRUE, returned)
            }
        }
        return Flow(ok, returned, left, if (end == null) values else null)
    }

    /**
     * [term] with the values of the names that it uses. A value that is used once is written in its place; one that is used more often is
     * bound with `let` around the term, the earlier values outside. A value that is not used is not written at all.
     */
    fun resolve(term: Ex): Ex {
        val uses = HashMap<String, Int>()
        fun count(e: Ex) = e.each { if (it is Var) uses.merge(it.name, 1, Int::plus) }
        count(term)
        // Backward, because a value mentions earlier names only: when a value turns out to be used, so are the names in it.
        val used = BooleanArray(bindings.size)
        for (i in bindings.indices.reversed()) if ((uses[bindings[i].first] ?: 0) > 0) { used[i] = true; count(bindings[i].second) }
        val once = HashMap<String, Ex>()
        val bound = ArrayList<Pair<String, Ex>>()
        for (i in bindings.indices) if (used[i]) {
            val (name, value) = bindings[i]
            val written = value.subst(once)
            if (uses[name] == 1) once[name] = written else bound += name to written
        }
        return bound.foldRight(term.subst(once)) { (name, value), body -> Let(name, value, body) }
    }
}

/** The expression with a new name from [fresh] for everything that it binds with `let`; [names] are the new names of the bindings around it. */
private fun Ex.renamed(fresh: () -> String, names: Map<String, String>): Ex = when (this) {
    is Var -> names[name]?.let { Var(it) } ?: this
    is Num, is Truth -> this
    is App -> copy(args = args.map { it.renamed(fresh, names) })
    is Core -> copy(args = args.map { it.renamed(fresh, names) })
    is Mark -> copy(of = of.renamed(fresh, names))
    is Op -> copy(left = left.renamed(fresh, names), right = right.renamed(fresh, names))
    is Not -> copy(of = of.renamed(fresh, names))
    is Cond -> copy(test = test.renamed(fresh, names), then = then.renamed(fresh, names), otherwise = otherwise.renamed(fresh, names))
    is Let -> { val new = fresh(); Let(new, value.renamed(fresh, names), body.renamed(fresh, names + (name to new))) }
    is Forall -> {
        val inner = names - variables.map { it.first }.toSet()
        copy(triggers = triggers.map { t -> t.map { it.renamed(fresh, inner) } }, body = body.renamed(fresh, inner))
    }
}

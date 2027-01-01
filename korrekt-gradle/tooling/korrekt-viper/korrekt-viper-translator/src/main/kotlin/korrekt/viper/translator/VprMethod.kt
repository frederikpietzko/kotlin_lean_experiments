package korrekt.viper.translator

/*
 * The proof of one function as Viper text: a method without a contract, whose `assert` lines are the claims. Viper has one space of names
 * for everything, lets no name hide another one, and ends the life of a variable with the block that declares it. So this printer declares
 * every variable at the top of the method, makes the names that it needs itself different from every name in the method, and refuses names
 * that Viper would not take.
 */

/** The label at the end of the code of a method. Every `return` jumps to it, and what the function promises is checked behind it. */
const val END = "end\$"

/**
 * The proof of one function: a method with the Viper name [name] over the [parameters] of the function. [front] is what the proof may
 * assume (the switches of facts, the `requires` clauses) and what it declares for the result, [body] is the code, and [after] are the
 * checks of what the function promises: every [Return] of the code, and its end, lead there.
 */
class Method(val name: String, val parameters: List<Pair<String, Ty>>, val front: List<St>, val body: List<St>, val after: List<St>) {
    /**
     * The method as text.
     *
     * A [Check] is one line `assert <claim>   // File.kt:3:5 what`, in a branch of its own that ends if the claim is not [Check.kept]. A
     * `return` is a jump forward to the label [END]; nothing ever jumps backward or into a block.
     *
     * All variables are declared at the top, in the order of their declarations: those of the [Local] statements, and those that the printer
     * makes for [Havoc], [Choice] and checks (`h$1`, `c$1`, `round$1`, with numbers that leave out every name that occurs in the method).
     * A variable that is declared this way is unknown until something is assigned to it, which is what a [Local] without a value means.
     *
     * [CheckLine.order] is the place of a check, from 1, in the order in which the Lean backend reports the open claims of a function; of
     * several failed checks only the first ones are shown. Lean proves a function way by way, and a check has its place here where the
     * first way gets to it:
     * - Without branches and loops the order is that of the text.
     * - At a [Branch] the first side comes first, together with all the code behind the branch up to the end of the function, the checks
     *   of [after] included; then the other side. A [Choice] without a round is a branch whose first side is its body. So the checks
     *   behind a branch come before the checks of its other side, and what a function promises is checked for a `return` in the first
     *   side before the code behind the branch is.
     * - A loop comes in three parts: the code in front of it with its invariant on entry, then the code behind the loop up to the end of
     *   the function, and only then one round. So the checks of a round ([Choice.round]) come after the checks of everything that
     *   follows the loop on its way, the checks of [after] included, and before the other side of a branch that the loop is in. Of two
     *   loops one after the other, the round of the second one comes before the round of the first. A round in a round comes after the
     *   rest of the outer round.
     * - A way ends at a [Return] (it goes on in [after]), at an [Unreachable] and at `Assume(FALSE)`. Checks that no way gets to come
     *   last, in the order of the text.
     *
     * Lean lists a claim once for each way on which it stays open, and a check has one place here. So the order is that of Lean if every
     * failed check fails on the first way that gets to it. A check that holds on that way and fails on a later one comes earlier here
     * than in the report of Lean.
     *
     * Throws if the tree is none that can be printed safely: a name that is declared twice, a variable that is read or assigned in front
     * of its declaration or without one, a [Havoc] with another type than the declared one, a name that an expression binds and that is
     * a variable as well, a name that Viper does not take or that is the name of the method, a [Return] in [after] (it would be a jump
     * backward, which Viper reads as a loop), a [CallCore] that writes a variable twice or one of its own arguments, or a check whose
     * words or label have a line break in them.
     */
    fun print(): MethodText = MethodPrinter(this).print()
}

/**
 * The [lines] of a method, none of them with a line break, and its [checks] in the order of their lines. [optional]: the indexes of the
 * lines of the [Assume] statements that are optional, the first line being 0.
 */
class MethodText(val lines: List<String>, val checks: List<CheckLine>, val optional: List<Int> = emptyList())

/**
 * A check of a printed method. Its `assert` is the line with the index [line] of [MethodText.lines], the first line being 0. [at] and
 * [what] are those of the [Check] or [Unreachable]; [order] is explained at [Method.print].
 */
class CheckLine(val line: Int, val at: Spot, val what: String, val order: Int)

/**
 * The words that Viper 26.08 keeps for itself: the keywords of its parser and of the plugins that Silicon loads. Silicon refused each of
 * them as the name of a variable, and took the other keywords of the plugins (`is`, `low`, `rel`, `unreachable`). A keyword with something
 * behind it is a name like any other (`in$1`), so no name with the forms that the translator gives to names from Kotlin is refused.
 */
private val RESERVED = setOf(
    "acc", "adt", "apply", "applying", "assert", "asserting", "assume", "axiom", "Bool", "decreases", "define", "derives", "domain", "else", "elseif",
    "ensures", "epsilon", "exhale", "exists", "false", "field", "fold", "forall", "forperm", "function", "goto", "if", "import", "in", "inhale", "Int",
    "interpretation", "intersection", "invariant", "label", "let", "lhs", "Map", "method", "Multiset", "new", "none", "null", "old", "package", "perm",
    "Perm", "predicate", "quasihavoc", "quasihavocall", "range", "Rational", "Ref", "refute", "requires", "result", "returns", "Seq", "Set", "setminus",
    "subset", "true", "unfold", "unfolding", "union", "unique", "var", "while", "wildcard", "without", "write",
)
private val IDENTIFIER = Regex("[A-Za-z_$][A-Za-z0-9_$]*")
private const val LINE_BREAKS = "\n\r\u0085\u2028\u2029"

/** Calls [visit] for the expression and for every part of it. */
internal fun Ex.each(visit: (Ex) -> Unit) {
    visit(this)
    when (this) {
        is Var, is Num, is Truth -> {}
        is App -> args.forEach { it.each(visit) }
        is Core -> args.forEach { it.each(visit) }
        is Mark -> of.each(visit)
        is Op -> { left.each(visit); right.each(visit) }
        is Not -> of.each(visit)
        is Cond -> { test.each(visit); then.each(visit); otherwise.each(visit) }
        is Let -> { value.each(visit); body.each(visit) }
        is Forall -> { triggers.forEach { t -> t.forEach { it.each(visit) } }; body.each(visit) }
    }
}

/** Text for a comment: on one line whatever it contains, so that no line of the program moves. */
internal fun plain(text: String): String = buildString { for (c in text) append(if (c.isISOControl() || c == '\u2028' || c == '\u2029') ' ' else c) }

/** Prints one method. The classes for the order of its checks are inside of it, so that their names are free for the rest of the package. */
private class MethodPrinter(private val method: Method) {
    /** The lines between the declarations and the closing brace. */
    private val code = ArrayList<String>()
    /** For each check, in the order of the text: the index of its line in [code], and its place and words. */
    private val found = ArrayList<Triple<Int, Spot, String>>()
    /** The indexes in [code] of the lines that the proof may do without. */
    private val optional = ArrayList<Int>()
    private val parameters = method.parameters.map { it.first }.toSet()
    /** The variables that are declared so far, in the order of their declarations. */
    private val locals = LinkedHashMap<String, Ty>()
    /** Every name in the method: variables, bound ones too, and functions. Only asked, never listed. */
    private val used = HashSet<String>()
    private val bound = LinkedHashSet<String>()
    private val counters = HashMap<String, Int>()

    fun print(): MethodText {
        identifier(method.name)
        require(method.name != END) { "$END is the label in every method, so it is the name of none" }
        require(parameters.size == method.parameters.size) { "${method.name} has two parameters with one name" }
        for (p in parameters) { identifier(p); require(p != END) { "$END is the label of ${method.name}" }; own(p) }
        used += parameters; used += END; used += method.name
        for (part in listOf(method.front, method.body, method.after)) gather(part)
        require(!returns(method.after)) { "a return behind the end of ${method.name}" }

        val front = emit(method.front, 1)
        val body = emit(method.body, 1)
        line(1, "label $END")
        val after = emit(method.after, 1)
        for (b in bound) {
            require(b !in locals && b !in parameters && b != END) { "$b is bound in an expression of ${method.name} and is a variable of it as well" }
            own(b)
        }

        val head = listOf("method ${method.name}(${method.parameters.joinToString(", ") { (name, type) -> "$name: $type" }})", "{") +
            locals.map { (name, type) -> "  var $name: $type" }
        val place = places(front, body, after, found.size)
        return MethodText(head + code + "}", found.mapIndexed { i, (line, at, what) -> CheckLine(head.size + line, at, what, place[i]) }, optional.map { head.size + it })
    }

    private fun identifier(name: String) = require(IDENTIFIER.matches(name) && name !in RESERVED) { "'$name' cannot be a name in Viper (in ${method.name})" }
    /** Viper has one space of names: a method and something in it cannot have the same one. */
    private fun own(name: String) = require(name != method.name) { "$name is the name of the method, and of something in it as well" }

    /** Finds every name in [statements], so that the printer can make names that are none of them. */
    private fun gather(statements: List<St>) {
        for (s in statements) when (s) {
            is Local -> { used += s.name; s.value?.let { gather(it) } }
            is Assign -> { used += s.name; gather(s.value) }
            is Havoc -> used += s.name
            is Check -> gather(s.claim)
            is Assume -> gather(s.fact)
            is CallCore -> {
                used += listOfNotNull(s.target) + s.outs.map { it.second }
                for (part in listOf(Part.Ok, Part.Val) + s.outs.map { Part.Out(it.first) }) used += coreName(s.function, part, Level.TOP)
                s.args.forEach { gather(it) }
            }
            is Branch -> { gather(s.test); gather(s.then); gather(s.otherwise) }
            is Choice -> gather(s.body)
            Return, is Unreachable, is Comment -> {}
        }
    }

    private fun gather(e: Ex) {
        e.each {
            when (it) {
                is Var -> used += it.name
                is App -> used += it.function
                is Core -> used += coreName(it.function, it.part, it.level)
                is Let -> { used += it.name; bound += it.name }
                is Forall -> for ((name, _) in it.variables) { used += name; bound += name }
                else -> {}
            }
        }
    }

    private fun returns(statements: List<St>): Boolean =
        statements.any { it == Return || it is Branch && (returns(it.then) || returns(it.otherwise)) || it is Choice && returns(it.body) }

    private fun line(depth: Int, text: String) {
        require('\n' !in text && '\r' !in text) { "a line break in a line of ${method.name}" }
        code += "  ".repeat(depth) + text
    }

    private fun declare(name: String, type: Ty) {
        identifier(name); own(name)
        require(name !in locals && name !in parameters && name != END) { "$name is declared twice in ${method.name}" }
        locals[name] = type
    }

    /**
     * A variable is declared in front of everything that uses it. The declaration is moved to the top, so Viper would take the text
     * without this. But a variable would then have a value at the place of a declaration that says that it has none.
     */
    private fun reads(e: Ex) { for (name in e.free()) require(name in locals || name in parameters) { "$name is read in ${method.name}, but not declared before" } }
    private fun writes(name: String) = require(name in locals) { "$name is assigned in ${method.name}, but not declared before" }

    /** A variable of the printer's own: the next `prefix$n` that is no name in the method. */
    private fun fresh(prefix: String, type: Ty): String {
        var n = counters[prefix] ?: 0
        do n++ while ("$prefix\$$n" in used)
        counters[prefix] = n
        return "$prefix\$$n".also { used += it; declare(it, type) }
    }

    private fun claim(depth: Int, claim: Ex, at: Spot, what: String): Int {
        // A check is one row in the table of the checks, with its words as they are. `spot` takes no label with a line break either.
        require("$at $what".none { it in LINE_BREAKS }) { "the words of a check in ${method.name} have a line break in them" }
        found += Triple(code.size, at, what)
        line(depth, "assert ${claim.text()}   // ${plain("$at $what")}")
        return found.size - 1
    }

    /** What decides the order of the report in a list of statements: its checks, and where the ways part and end. */
    private sealed class Step
    /** A check, with its number among the checks of the method in the order of the text, from 0. */
    private class Claim(val check: Int) : Step()
    /** The way ends here: at a place that must not be reached, which is a [check], or at an assumption that is false. */
    private class Stop(val check: Int?) : Step()
    /** A return: the way goes on behind the label. */
    private object Leave : Step()
    /** Two ways. For a branch that nobody knows, [otherwise] is empty. */
    private class Fork(val then: List<Step>, val otherwise: List<Step>) : Step()
    /** One round of a loop. */
    private class Round(val body: List<Step>) : Step()

    /** What is still to walk on one way: the [steps] from the index [from] on, and behind them [then]. */
    private class Rest(val steps: List<Step>, val from: Int, val then: Rest?) { var walked = false }

    /**
     * The place of each of the [checks] checks of a method in the report, from 1, see [Method.print]. Each stretch of code is walked once:
     * whoever gets to it later finds its checks numbered.
     */
    private fun places(front: List<Step>, body: List<Step>, after: List<Step>, checks: Int): IntArray {
        val place = IntArray(checks)
        var next = 0
        fun number(check: Int) { if (place[check] == 0) place[check] = ++next }
        val end = Rest(after, 0, null)
        // What waits for its turn: the other sides of branches and the rounds of loops. The last one that was put here comes first.
        val waiting = ArrayList<Rest>()
        waiting += Rest(front, 0, Rest(body, 0, end))
        while (waiting.isNotEmpty()) {
            var rest: Rest? = waiting.removeAt(waiting.lastIndex)
            way@ while (true) {
                val now = rest ?: break
                if (now.walked) break
                now.walked = true
                for (i in now.from until now.steps.size) {
                    when (val step = now.steps[i]) {
                        is Claim -> number(step.check)
                        is Stop -> { step.check?.let { number(it) }; rest = null; continue@way }
                        Leave -> { rest = end; continue@way }
                        is Fork -> {
                            val behind = Rest(now.steps, i + 1, now.then)
                            waiting += Rest(step.otherwise, 0, behind)
                            rest = Rest(step.then, 0, behind)
                            continue@way
                        }
                        // The code behind the loop comes first: the walk goes on, and the round waits.
                        is Round -> waiting += Rest(step.body, 0, null)
                    }
                }
                rest = now.then
            }
        }
        for (i in place.indices) number(i)
        return place
    }

    /** Writes the lines of [statements], and gives what decides the order of their checks. */
    private fun emit(statements: List<St>, depth: Int): List<Step> {
        val steps = ArrayList<Step>()
        for (s in statements) when (s) {
            is Local -> { s.value?.let { reads(it) }; declare(s.name, s.type); if (s.value != null) line(depth, "${s.name} := ${s.value.text()}") }
            is Assign -> { reads(s.value); writes(s.name); line(depth, "${s.name} := ${s.value.text()}") }
            is Havoc -> {
                writes(s.name)
                require(locals[s.name] == s.type) { "${s.name} is forgotten in ${method.name} with the type ${s.type}, but its type is ${locals[s.name]}" }
                line(depth, "${s.name} := ${fresh("h", s.type)}")
            }
            is Check -> {
                reads(s.claim)
                if (s.kept) steps += Claim(claim(depth, s.claim, s.at, s.what)) else {
                    line(depth, "if (${fresh("c", Ty.BOOL)}) {")
                    steps += Claim(claim(depth + 1, s.claim, s.at, s.what))
                    line(depth + 1, "inhale false")
                    line(depth, "}")
                }
            }
            is Assume -> {
                reads(s.fact)
                // Without such a line the proof knows less. The end of a way is nothing that a proof can do without.
                if (s.optional) { require(s.fact != FALSE) { "the end of a way in ${method.name} is said to be optional" }; optional += code.size }
                line(depth, "inhale ${s.fact.text()}")
                if (s.fact == FALSE) steps += Stop(null)
            }
            is CallCore -> {
                val targets = listOfNotNull(s.target) + s.outs.map { it.second }
                require(targets.size == targets.toSet().size) { "the call of ${s.function} in ${method.name} writes a variable twice" }
                require(s.args.none { a -> a.free().any { it in targets } }) { "the call of ${s.function} in ${method.name} writes a variable of its own arguments" }
                s.args.forEach { reads(it) }; targets.forEach { writes(it) }
                if (s.target != null) line(depth, "${s.target} := ${Core(s.function, Part.Val, Level.TOP, s.args).text()}")
                for ((parameter, variable) in s.outs) line(depth, "$variable := ${Core(s.function, Part.Out(parameter), Level.TOP, s.args).text()}")
                line(depth, "inhale ${Core(s.function, Part.Ok, Level.TOP, s.args).text()}")
            }
            is Branch -> {
                reads(s.test)
                line(depth, "if (${s.test.text()}) {")
                val then = emit(s.then, depth + 1)
                val otherwise = if (s.otherwise.isEmpty()) emptyList() else { line(depth, "} else {"); emit(s.otherwise, depth + 1) }
                line(depth, "}")
                steps += Fork(then, otherwise)
            }
            is Choice -> {
                line(depth, "if (${fresh(if (s.round) "round" else "c", Ty.BOOL)}) {")
                val body = emit(s.body, depth + 1)
                if (s.round) line(depth + 1, "inhale false")
                line(depth, "}")
                steps += if (s.round) Round(body) else Fork(body, emptyList())
            }
            Return -> { line(depth, "goto $END"); steps += Leave }
            is Unreachable -> { val check = claim(depth, FALSE, s.at, s.what); line(depth, "inhale false"); steps += Stop(check) }
            is Comment -> line(depth, "// ${plain(s.text)}")
        }
        return steps
    }
}

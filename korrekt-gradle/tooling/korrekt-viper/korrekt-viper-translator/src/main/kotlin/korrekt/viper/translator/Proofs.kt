package korrekt.viper.translator

import korrekt.frontend.*
import korrekt.pipeline.Run
import org.jetbrains.kotlin.ir.declarations.IrConstructor
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.path
import org.jetbrains.kotlin.ir.util.kotlinFqName
import org.jetbrains.kotlin.ir.util.parentAsClass
import org.jetbrains.kotlin.ir.util.render

/*
 * What a problem has besides the types: every core function as Viper functions, the facts about functions that proofs may use, and
 * one method for each proof. All of it is made from the contracts and the statement trees of the function translators; nothing here
 * reads Kotlin code.
 */

/**
 * The settings of the translator.
 * - `viper.chain` (true): a function that the contract of `g` mentions is written at the top level in the fact about that contract,
 *   unless `g` can be reached from it. With false it is always written at the bottom level: no fact then continues another one.
 * - `viper.def.limit` (10000): a function whose definition has more parts than this has none for the proofs.
 * - `viper.smoke` (false), for tests: every proof ends with the claim `false`, which must fail.
 * - `viper.selfcheck` (false), for tests: every function with a definition claims at its end that the definition says what its code did:
 *   that it returns exactly if the code got there without a failed claim that a run needs, and with the same value. A failed one is a
 *   mistake of this translator.
 */
internal class Options(val chain: Boolean, val limit: Int, val smoke: Boolean, val selfcheck: Boolean) {
    companion object {
        /** Null, and an error, for a value that is none. */
        fun of(build: Run): Options? {
            fun flag(name: String, default: Boolean): Boolean? = when (val given = build.settings[name]?.trim()) {
                null -> default; "true" -> true; "false" -> false
                else -> null.also { build.error("the setting $name is true or false, not '$given'") }
            }
            val limit = build.settings["viper.def.limit"].let { given ->
                if (given == null) 10000 else given.trim().toIntOrNull()?.takeIf { it >= 0 } ?: null.also { build.error("the setting viper.def.limit is a number that is not negative, not '$given'") }
            }
            val chain = flag("viper.chain", true); val smoke = flag("viper.smoke", false); val selfcheck = flag("viper.selfcheck", false)
            return if (limit == null || chain == null || smoke == null || selfcheck == null) null else Options(chain, limit, smoke, selfcheck)
        }
    }
}

internal class Proofs(
    private val model: ViperModel, private val program: Program, private val translators: Map<IrFunction, FunctionTranslator>,
    private val contracts: Map<IrFunction, Contract>, private val codes: Map<IrFunction, List<St>>, private val options: Options,
) {
    private val core = model.core
    private val functions: Set<IrFunction> = core.functions.toSet()
    private val byName: Map<String, IrFunction> = core.functions.associateBy { model.name(it) } + core.lambdas.keys.associateBy { model.callName(it) }

    // ---------------------------------------------------------------- a function as Viper functions

    /**
     * The domain of the core function [f]: whether a call returns (`ok`) and what it returns (`val`), each at three levels, and the
     * axioms that a level is the same as the one below. Code is written at the top level; a fact about a function speaks of a lower
     * one than the functions that it mentions, so it cannot feed itself. A function without a result has a `val` like every other
     * one, which nothing reads.
     */
    fun parts(f: IrSimpleFunction): String {
        val c = contracts.getValue(f)
        val scope = Names(); val vs = c.parameters.mapIndexed { i, p -> scope.bound(p.name) to c.types[i] }; val args = vs.map { Var(it.first) }
        val declared = vs.joinToString(", ") { (n, t) -> "$n: $t" }
        val lines = ArrayList<String>()
        lines += "// ${plain("fun " + readable(f))}"
        if (f in tooLarge) lines += "// no definition for the proofs: its code has more parts than viper.def.limit allows (${options.limit})"
        lines += "domain ${model.claim("${c.name}\$\$parts", f, "the domain of the parts")} {"
        for (level in listOf(Level.TOP, Level.MIDDLE, Level.BOTTOM)) {
            lines += "  function ${model.claim(coreName(c.name, Part.Ok, level), f, "whether a call returns, at level $level")}($declared): Bool"
            lines += "  function ${model.claim(coreName(c.name, Part.Val, level), f, "the value at level $level")}($declared): ${c.result}"
            for (l in c.lent) lines += "  function ${model.claim(coreName(c.name, Part.Out(l.parameter), level), f, "the changed parameter ${l.parameter} at level $level")}($declared): ${l.type}"
        }
        for ((upper, lower) in listOf(Level.TOP to Level.MIDDLE, Level.MIDDLE to Level.BOTTOM)) {
            fun at(part: Part, level: Int): Ex = Core(c.name, part, level, args)
            // One more equation and one more trigger for every object that the function changes.
            val outs = c.lent.map { Part.Out(it.parameter) }
            val same = outs.fold(Op(Bin.AND, at(Part.Ok, upper) eq at(Part.Ok, lower), at(Part.Val, upper) eq at(Part.Val, lower)) as Ex) { all, o -> Op(Bin.AND, all, at(o, upper) eq at(o, lower)) }
            val axiom = if (vs.isEmpty()) same else Forall(vs, listOf(listOf(at(Part.Ok, upper)), listOf(at(Part.Val, upper))) + outs.map { listOf(at(it, upper)) }, same)
            lines += "  axiom ${model.claim("${c.name}\$\$level$upper", f, "the axiom that level $upper is level $lower")} { ${axiom.text()} }"
        }
        lines += "}"
        c.creation?.let { lines += creator(it, f) }
        return lines.joinToString("\n", postfix = "\n")
    }

    /**
     * The domain of the function that creates the value of the lambda [f]: `<lambda>$$fn`, a function of what the lambda uses from
     * around it. It has the same parts as every core function, because the code that creates the value is written as a call of it
     * ([c] is its contract, see `FunctionTranslator.creation`), and nothing is known about it but the fact about that contract.
     */
    private fun creator(c: Contract, f: IrSimpleFunction): List<String> {
        val scope = Names(); val vs = c.parameters.mapIndexed { i, p -> scope.bound(p.name) to c.types[i] }; val args = vs.map { Var(it.first) }
        val declared = vs.joinToString(", ") { (n, t) -> "$n: $t" }
        val lines = ArrayList<String>()
        lines += "// ${plain("creates the function value of " + readable(f))}"
        lines += "domain ${model.claim("${c.name}\$\$parts", f, "the domain of the parts of creating its value")} {"
        for (level in listOf(Level.TOP, Level.MIDDLE, Level.BOTTOM)) {
            lines += "  function ${model.claim(coreName(c.name, Part.Ok, level), f, "whether creating its value returns, at level $level")}($declared): Bool"
            lines += "  function ${model.claim(coreName(c.name, Part.Val, level), f, "its value at level $level")}($declared): ${c.result}"
        }
        for ((upper, lower) in listOf(Level.TOP to Level.MIDDLE, Level.MIDDLE to Level.BOTTOM)) {
            fun at(part: Part, level: Int): Ex = Core(c.name, part, level, args)
            val same = Op(Bin.AND, at(Part.Ok, upper) eq at(Part.Ok, lower), at(Part.Val, upper) eq at(Part.Val, lower))
            val axiom = if (vs.isEmpty()) same else Forall(vs, listOf(listOf(at(Part.Ok, upper)), listOf(at(Part.Val, upper))), same)
            lines += "  axiom ${model.claim("${c.name}\$\$level$upper", f, "the axiom that level $upper of creating its value is level $lower")} { ${axiom.text()} }"
        }
        lines += "}"
        return lines
    }

    // ---------------------------------------------------------------- facts

    /** The functions that occur anywhere in [f]: in its code and its clauses, and in the invariants of the types that it mentions. */
    private val occurring = HashMap<IrFunction, Set<IrFunction>>()
    private fun occurring(f: IrFunction): Set<IrFunction> = occurring.getOrPut(f) {
        (core.callsIn(f).map { it.symbol.owner }.filter { it in functions } + core.lateTypes(f).flatMap { core.invariantCalls(it) }).toSet()
    }
    /** Everything that can be reached from a function through the functions that occur in it, the function itself included. */
    private val reached = HashMap<IrFunction, Set<IrFunction>>()
    private fun reached(from: IrFunction): Set<IrFunction> = reached.getOrPut(from) {
        val seen = LinkedHashSet<IrFunction>(); val todo = ArrayDeque(listOf(from))
        while (todo.isNotEmpty()) { val g = todo.removeFirst(); if (seen.add(g)) todo += occurring(g) }
        seen
    }

    private val contractFacts = LinkedHashMap<IrFunction, Fact>()
    private val definitionFacts = LinkedHashMap<IrFunction, Fact?>()
    /** The functions whose definition a proof asked for and did not get because of the limit of its size. [parts] says so in the file, to be written after the proofs. */
    private val tooLarge = LinkedHashSet<IrFunction>()
    /** Every fact that a proof turns on, each one once: the contracts, then the definitions, in the order in which the proofs asked for them. */
    fun facts(): List<Fact> = contractFacts.values + definitionFacts.values.filterNotNull()

    /**
     * K(g), the contract of [g] as a fact: for all arguments that satisfy what `g` demands, the call returns and its value satisfies
     * what `g` promises. It is about the middle level of `g`. A function `h` that the clauses of `g` mention is written at the top
     * level if `g` cannot be reached from `h`, so that the contract or the definition of `h` can go on from there, and at the bottom
     * level otherwise: then no chain of facts gets back to this one.
     */
    private fun contractFact(g: IrFunction): Fact = contractFacts.getOrPut(g) {
        // A lambda is known by the contract of creating its value: nothing calls the lambda as a function. (Lean: `callName`, the hypothesis `g.fn.Contract`.)
        val c = contracts.getValue(g).let { it.creation ?: it }
        val scope = Names(); val vs = c.parameters.mapIndexed { i, p -> scope.bound(p.name) to c.types[i] }; val args = vs.map { Var(it.first) }
        fun leveled(e: Ex): Ex = e.atLevel { call -> val h = byName[call.function]; if (options.chain && h != null && g !in reached(h)) Level.TOP else Level.BOTTOM }
        val ok = Core(c.name, Part.Ok, Level.MIDDLE, args); val value = Core(c.name, Part.Val, Level.MIDDLE, args)
        // The objects that g changes, as they are afterwards: parts of g like its value, each with a trigger of its own.
        val outs = c.lent.map { Core(c.name, Part.Out(it.parameter), Level.MIDDLE, args) }
        // The levels first: the head of the fact, which comes in with the values, keeps its own.
        val guard = all((c.given + c.requires).map { leveled(it.claim).subst(c.values(args)) })
        val then = all(listOf<Ex>(ok) + c.ensures.map { leveled(it.claim).subst(c.values(args, value, outs)) })
        val body = (guard implies then).unmarked()
        Fact("K\$${c.name}", if (vs.isEmpty()) body else Forall(vs, listOf(listOf(ok), listOf(value)) + outs.map { listOf(it) }, body)).also { fact -> fact.declares.forEach { model.claim(it, g, "the fact about the contract") } }
    }

    /**
     * DEF(h), what the code of [h] does, as a fact: the call returns exactly if the code does, and then its value is that of the code.
     * The value is said behind `ok` only, so the fact is true for every function, also for one that never returns. Null if the code
     * has no definition (see `definition`).
     */
    private fun definitionFact(h: IrFunction): Fact? {
        if (h in definitionFacts) return definitionFacts[h]
        val c = contracts.getValue(h)
        val scope = Names(); val vs = c.parameters.mapIndexed { i, p -> scope.bound(p.name) to c.types[i] }; val args = vs.map { Var(it.first) }
        fun defined(limit: Int) = definition(c.name, c.parameters.map { it.viper }, codes.getValue(h), if (c.hasResult) RESULT else null, c.lent.map { it.parameter to it.variable }, { scope.bound("v") }, limit)
        val d = defined(options.limit)
        if (d == null && defined(Int.MAX_VALUE) != null) tooLarge += h
        val fact = d?.let {
            val ok = Core(c.name, Part.Ok, Level.TOP, args); val value = Core(c.name, Part.Val, Level.TOP, args)
            val same = ok eq d.ok.subst(c.values(args))
            val body = equations(c, d, Level.TOP, args)?.let { Op(Bin.AND, same, ok implies it) } ?: same
            Fact("DEF\$${c.name}", all(listOf(if (vs.isEmpty()) body else Forall(vs, listOf(listOf(ok), listOf(value)) + c.lent.map { listOf(Core(c.name, Part.Out(it.parameter), Level.TOP, args)) }, body)) + atBuiltValues(c, d, vs))).also { fact -> fact.declares.forEach { model.claim(it, h, "the fact about the code") } }
        }
        definitionFacts[h] = fact
        return fact
    }

    /**
     * What the definition [d] of the function of [c] says about a call that returns, at one level: its value, and every object that
     * the function changes as it is afterwards. Null if it has neither.
     */
    private fun equations(c: Contract, d: Definition, level: Int, args: List<Ex>): Ex? {
        val outs = d.outs.toMap()
        val value = d.value?.let { v -> Core(c.name, Part.Val, level, args) eq v.subst(c.values(args)) }
        // Code that never returns has a definition without them: nothing is said behind an `ok` that is false.
        val changed = if (d.outs.isEmpty()) emptyList() else c.lent.map { l -> Core(c.name, Part.Out(l.parameter), level, args) eq (outs[l.parameter] ?: throw IllegalStateException("the definition of ${c.name} does not say what ${l.parameter} is afterwards")).subst(c.values(args)) }
        return (listOfNotNull(value) + changed).reduceOrNull { a, b -> Op(Bin.AND, a, b) }
    }

    /**
     * DEF(h) once more, for a function that is recursive over the size of an object (`decreases { p }`, where an object of the type
     * of `p` can contain another one): the same equations about the middle level of `h`, which the prover finds at a call of that
     * level whose argument for `p` carries the mark of a value that code has built. DEF itself takes one step, from the top level
     * to the middle one. This takes a step for every object that was built, and stops at a value that nobody built, so it ends
     * with the value. With it a proof computes `len(Node(1, Node(2, null)))`. The values of the type that are written without a
     * part get their mark here, since no code builds them. Nothing if `h` is no such function.
     */
    private fun atBuiltValues(c: Contract, d: Definition, vs: List<Pair<String, Ty>>): List<Ex> {
        val measure = c.measure?.takeIf { c.recursive } ?: return emptyList()
        val i = c.parameters.indexOfFirst { p -> model.containing(p.type) != null && model.size(p.type, Var(p.viper)) == measure }
        if (i < 0) return emptyList()
        val args = vs.map { Var(it.first) }; val built = args.mapIndexed { j, a -> if (j == i) Mark(a) else a }
        val ok = Core(c.name, Part.Ok, Level.MIDDLE, args); val value = Core(c.name, Part.Val, Level.MIDDLE, args)
        val same = ok eq d.ok.subst(c.values(args))
        val body = equations(c, d, Level.MIDDLE, args)?.let { Op(Bin.AND, same, ok implies it) } ?: same
        val unfolded = Forall(vs, listOf(listOf(Core(c.name, Part.Ok, Level.MIDDLE, built)), listOf(Core(c.name, Part.Val, Level.MIDDLE, built))) + c.lent.map { listOf(Core(c.name, Part.Out(it.parameter), Level.MIDDLE, built)) }, body)
        return listOf<Ex>(unfolded) + model.constants(c.parameters[i].type, c.fn).map { Mark(it) eq it }
    }

    /** The functions that every proof knows by their code: those that clauses mention and that have no `ensures`. (Lean: `kt_transparent`.) */
    private val transparent: List<IrFunction> by lazy {
        val plan = program.plan
        val inClauses = (core.functions.flatMap { plan.mentionedInClauses(it) } + program.checks.flatMap { core.checkCalls(it.parentAsClass) }).toSet()
        core.functions.filter { f -> f in inClauses && f !in core.lambdas && !plan.hasEnsures(f) && f.calls().none { it.fq() == DSL + "invariant" } }
    }

    /** A definition with a product of two terms that are not literals, a division or a remainder: a prover often gets lost in it. */
    private fun hard(e: Ex): Boolean {
        var found = false
        e.each { if (it is Op && it.op == Bin.MUL && it.left !is Num && it.right !is Num || it is App && (it.function == "tdiv" || it.function == "tmod")) found = true }
        return found
    }

    // ---------------------------------------------------------------- proofs

    /**
     * The induction hypothesis of a recursive function that mentions itself in its own clauses: its contract, like K, for all
     * arguments whose measure is smaller than that of the parameters. The measure, the invariants and what the function demands stay
     * in the guard. Everything in it is written at the bottom level. Null if the function needs none.
     */
    private fun hypothesis(c: Contract, t: FunctionTranslator): Ex? {
        if (!c.recursive || c.parameters.isEmpty()) return null
        fun mentionsItself(e: Ex): Boolean { var found = false; e.each { if (it is Core && it.function == c.name) found = true }; return found }
        if ((c.given + c.requires + c.ensures).none { mentionsItself(it.claim) }) return null
        val vs = c.parameters.mapIndexed { i, p -> t.fresh.bound(p.name) to c.types[i] }; val args = vs.map { Var(it.first) }
        fun low(e: Ex): Ex = e.atLevel { Level.BOTTOM }
        val ok = Core(c.name, Part.Ok, Level.MIDDLE, args); val value = Core(c.name, Part.Val, Level.MIDDLE, args)
        val outs = c.lent.map { Core(c.name, Part.Out(it.parameter), Level.MIDDLE, args) }
        val smaller = Op(Bin.LT, toNat(c.measure!!.subst(c.values(args))), toNat(Var(t.measureName)))
        val guard = all(listOf<Ex>(smaller) + (c.given + c.requires).map { low(it.claim).subst(c.values(args)) })
        val then = all(listOf<Ex>(ok) + c.ensures.map { low(it.claim).subst(c.values(args, value, outs)) })
        return Forall(vs, listOf(listOf(ok), listOf(value)) + outs.map { listOf(it) }, (guard implies then).unmarked())
    }

    /**
     * The method that proves [f]: the facts that the proof may use, what `f` demands, the code, and behind its end every claim that
     * `f` promises as a check of its own, in the order of the Lean translator.
     */
    fun proof(f: IrFunction): Proof {
        val c = contracts.getValue(f); val t = translators.getValue(f); val known = program.known.getValue(f)
        val front = ArrayList<St>()
        known.mentioned.map { contractFact(it).switch }.let { if (it.isNotEmpty()) front += Assume(all(it)) }
        val definitions = (known.computed + transparent).distinct().mapNotNull { definitionFact(it) }
        if (definitions.isNotEmpty()) front += Assume(all(definitions.map { it.switch }), optional = true)
        for (clause in c.given + c.requires) front += Assume(clause.claim)
        // The measure of the parameters as the function received them, fixed before the hypothesis that speaks about it and before the code.
        if (c.recursive) front += Local(t.measureName, Ty.INT, c.measure!!)
        hypothesis(c, t)?.let { front += Assume(it) }

        var code = codes.getValue(f)
        val after = ArrayList<St>()
        for (clause in c.ensures) after += check(clause.claim, t.legible(clause.loc), kept = false, runtime = false)
        // Not for a lambda: no proof ever gets the definition of one (a function value is known by the contract of creating it), so
        // there is none to check, and asking for it here would write a fact into the problem that only this setting has.
        if (options.selfcheck && f in functions && f !in core.lambdas) definitionFact(f)?.let { own ->
            // The definition says that a call returns exactly if no claim fails that a run of the program needs. A claim that is a check
            // of its own (a division) does not end its way through the method, so a variable keeps whether all of them held so far.
            val alive = t.fresh.local("alive"); front += Local(alive, Ty.BOOL, TRUE); code = tracked(code, alive)
            val args = c.parameters.map { Var(it.viper) }
            val returns = Core(c.name, Part.Ok, Level.TOP, args) eq Var(alive)
            // The objects that the function changes are part of what its definition says, like its value.
            val values = listOfNotNull(if (c.hasResult) Var(RESULT) eq Core(c.name, Part.Val, Level.TOP, args) else null) + c.lent.map { Var(it.variable) eq Core(c.name, Part.Out(it.parameter), Level.TOP, args) }
            val claim = values.reduceOrNull { a, b -> Op(Bin.AND, a, b) }?.let { Op(Bin.AND, returns, Var(alive) implies it) } ?: returns
            after += Choice(listOf(Assume(own.switch), Check(claim, t.place, plain("definition of ${f.name} agrees with its code"), kept = true, runtime = false), Assume(FALSE)))
        }
        if (options.smoke) after += Check(FALSE, t.place, "smoke", kept = false, runtime = false)

        val method = Method(model.claim(c.name + "\$\$proof", f, "the method of the proof"), c.parameters.mapIndexed { i, p -> p.viper to c.types[i] }, front, code, after)
        return Proof(readable(f), c.file.path, c.file.fileEntry.getLineNumber(f.startOffset) + 1, method, definitions.any { hard(it.body) })
    }

    /** [code] with the variable [alive] set to false behind every claim of its own that a run of the program needs and that fails. */
    private fun tracked(code: List<St>, alive: String): List<St> = code.flatMap { s ->
        when (s) {
            is Check -> if (!s.kept && s.runtime) listOf(s, Assign(alive, Op(Bin.AND, Var(alive), s.claim))) else listOf(s)
            is Branch -> listOf(Branch(s.test, tracked(s.then, alive), tracked(s.otherwise, alive)))
            is Choice -> listOf(Choice(tracked(s.body, alive), s.round))
            else -> listOf(s)
        }
    }

    /** The name of a function for people, as the Lean translator writes it. */
    fun readable(f: IrFunction): String {
        core.lambdas[f]?.let { l -> return readableName(l.owner) + ", lambda in line ${core.fileOf(f).fileEntry.getLineNumber(l.source.startOffset) + 1}" }
        return readableName(f)
    }
    private fun readableName(f: IrFunction): String {
        val name = if (f is IrConstructor) f.parentAsClass.kotlinFqName.asString() + " (init)"
        else ((f as IrSimpleFunction).correspondingPropertySymbol?.owner?.name ?: f.name).asString().let { f.kotlinFqName.parent().asString().removeSuffix(".$it") + "." + it }
        val sameName = contracts.values.count { it.fn is IrSimpleFunction && it.fn.kotlinFqName == f.kotlinFqName } > 1
        return if (sameName) "$name(${f.parameters.joinToString { p -> p.type.render().substringAfterLast('.') }})" else name
    }
}

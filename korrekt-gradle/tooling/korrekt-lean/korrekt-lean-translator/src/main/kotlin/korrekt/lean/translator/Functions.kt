package korrekt.lean.translator

import korrekt.frontend.*
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.IrStatement
import org.jetbrains.kotlin.ir.declarations.*
import org.jetbrains.kotlin.ir.expressions.*
import org.jetbrains.kotlin.ir.expressions.impl.IrBranchImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrWhenImpl
import org.jetbrains.kotlin.ir.symbols.IrValueSymbol
import org.jetbrains.kotlin.ir.types.*
import org.jetbrains.kotlin.ir.util.isNullable
import org.jetbrains.kotlin.ir.util.*
import org.jetbrains.kotlin.ir.visitors.IrVisitorVoid
import org.jetbrains.kotlin.ir.visitors.acceptChildrenVoid
import org.jetbrains.kotlin.ir.visitors.acceptVoid

class Out(val indent: String = "", private val around: Out? = null) {
    val lines = mutableListOf<String>()
    fun line(s: String) { lines += indent + s }
    fun child() = Out("$indent  ", this)
    /** Another attempt at the same place. Nothing of it counts until it is [add]ed. */
    fun scratch() = Out(indent, this)
    fun add(o: Out) { lines += o.lines; if (o.indent == indent) checked += o.checked }

    /** Values that are known not to be null here, and what they hold. Only for names that are never assigned again. */
    val checked = LinkedHashMap<String, String>()
    fun held(v: String): String? = checked[v] ?: around?.held(v)
}

/** What earlier `when`/`if` branches established about immutable values. */
data class Env(val views: Map<IrValueSymbol, Pair<IrClass, Map<String, String>>> = emptyMap(), val some: Map<IrValueSymbol, String> = emptyMap())

private val arith = mapOf("plus" to "+", "minus" to "-", "times" to "*")
private val compare = mapOf("less" to "<", "lessOrEqual" to "≤", "greater" to ">", "greaterOrEqual" to "≥")
private val negated = mapOf("<" to "≥", "≤" to ">", ">" to "≤", "≥" to "<", "=" to "≠", "≠" to "=")
private const val IR = "kotlin.internal.ir."

/** Translates one function, or the `init` checks of a class if [fn] is its constructor. */
class FunctionTranslator(val model: LeanModel, val file: IrFile, val fn: IrFunction, private val flow: Flow, private val effects: Effects?) {
    val core = model.core
    private val names = HashMap<IrValueSymbol, String>()
    private val alias = HashMap<IrValueSymbol, IrValueSymbol>()
    private val used = HashSet<String>()
    /** Names bound by patterns: never reassigned, so a `val` that only renames one can share it. */
    private val stable = HashSet<String>()
    /** Class invariants of the `var`s in scope. */
    private val mutable = mutableListOf<String>()
    private var lastTemp = ""
    /** Inside a loop that contains `return`: the variable that carries the result out of it. */
    private var loopResult: String? = null
    val fname = model.name(fn)

    private fun fresh(base: String): String {
        val b = lid(base.trim('<', '>')); if (!isReserved(b, core) && used.add(b)) return b
        val stem = b.trim('«', '»'); var i = 1
        while (!used.add("${stem}_$i")) i++
        return "${stem}_$i"
    }
    private fun loc(e: IrElement, what: String) = "\"" + core.loc(e, file, what) + "\""
    private fun canon(s: IrValueSymbol): IrValueSymbol = alias[s]?.let { canon(it) } ?: s
    private fun nameOf(s: IrValueSymbol, at: IrElement) = names[canon(s)] ?: fail(at, if (fn is IrConstructor && s.owner in fn.parameters) "an init check has to hold for the object as long as it exists, but ${s.owner.name} is only an argument of the constructor; use a property, for example with 'this.'" else "reference to ${s.owner.name} outside its scope")
    private fun immutable(s: IrValueSymbol) = (s.owner as? IrVariable)?.isVar != true
    private fun ty(t: IrType, at: IrElement) = model.type(t, at)

    /** A binder of the generated definition: a parameter, or for the `init` checks of a class a property. */
    class Param(val name: String, val lean: String, val type: IrType, val at: IrDeclaration, val mode: Mode)

    val params: List<Param> = if (fn is IrConstructor && core.isPlain(fn.parentAsClass)) core.properties(fn.parentAsClass).map { p ->
        val from = (p.backingField!!.initializer?.expression as? IrGetValue)?.takeIf { it.origin == IrStatementOrigin.INITIALIZE_PROPERTY_FROM_PARAMETER }
        Param(p.name.asString(), fresh(p.name.asString()), p.backingField!!.type, p, Mode.VALUE).also { x -> from?.let { names[it.symbol] = x.lean } }
    } else fn.parameters.map {
        if (it.defaultValue != null && fn is IrSimpleFunction) default(it)
        val self = it.kind == IrParameterKind.ExtensionReceiver || it.kind == IrParameterKind.DispatchReceiver
        Param(if (self) "this" else it.name.asString(), fresh(if (self) "self" else it.name.asString()), it.type, it, if (fn is IrConstructor) Mode.VALUE else core.mode(fn, it)).also { x -> names[it.symbol] = x.lean }
    }
    val binders = params.joinToString("") { " (${it.lean} : ${ty(it.type, it.at)})" }
    val args = params.joinToString("") { " ${it.lean}" }
    private val value = if (fn is IrConstructor) "Bool" else ty(fn.returnType, fn)

    /** Objects lent for changing. In Lean, the function returns their new state together with its result. */
    val changed = params.filter { it.mode == Mode.CHANGE }
    val result = if (changed.isEmpty()) value else "$fname.Out"
    private val unit = fn !is IrConstructor && fn.returnType.isUnit()
    private fun outName(p: Param) = model.outName(p.at as IrValueParameter)
    private val statements = if (fn is IrConstructor) emptyList() else (fn.body as? IrBlockBody)?.statements ?: fail(fn, "no body")
    val clauses = statements.takeWhile { it.specCall() != null }.map { it.specCall()!! }
    init { fn.calls().firstOrNull { it.symbol.owner.parent !is IrClass && it.fq().startsWith(DSL) && it.fq() !in clauseNames && it.fq() != OLD && it.fq() != PARALLEL }?.let { fail(it, "unknown contract clause ${it.fq()}") } }
    val recursive = core.callsIn(fn).any { it.symbol == fn.symbol }

    // ---------------------------------------------------------------- code

    fun definition(): String {
        if (fn.typeParameters.isNotEmpty()) fail(fn, "generic functions are not supported yet")
        if (fn is IrSimpleFunction && fn.isSuspend) fail(fn, "suspend functions are outside the core subset")
        val out = Out("  ")
        var env = Env()
        if (fn is IrConstructor) for (p in fn.parameters) names[p.symbol]?.let { own(Root(p.symbol), it, p.type) }
        else for (p in params) (p.at as IrValueParameter).takeIf { core.isMutable(p.type) }?.let {
            if (p.mode == Mode.READ) own(Root(it.symbol), p.lean, p.type)
            else { val n = fresh(p.lean.trim('«', '»')); own(Root(it.symbol), n, p.type); mayBreak(n, p.type, p.at, p.name); out.line("let mut ${mut(n)} : ${ty(p.type, p.at)} := ${p.lean}") }
        }
        if (fn is IrConstructor) {
            for (c in core.requirements(fn.parentAsClass)) out.line("if ¬ (${cond(c, out, env)}) then return false")
            out.line("return true")
        }
        for (s in statements.drop(clauses.size)) env = stmt(s, out, env)
        if (changed.isNotEmpty() && flow.endReachable) out.line("return ${outcome("")}")
        if (out.lines.isEmpty()) out.line("pure ()")
        val type = if (changed.isEmpty()) "" else "structure $fname.Out where\n" + (if (unit) "" else "  result : $value\n") + changed.joinToString("") { "  ${outName(it)} : ${ty(it.type, it.at)}\n" } + (if (changed.any { core.hasFunctions(it.type) } || core.hasFunctions(fn.returnType)) "" else "deriving Repr\n") + "\n"
        return type + "def $fname$binders : Kt.K $result := do\n" + out.lines.joinToString("\n") + (if (recursive) "\npartial_fixpoint" else "") + "\n" +
            (lifted?.let { "/-- Creates the function value. -/\ndef $fname.fn${binders(captured)} : Kt.K ${ty(it.source.type.nonNull(), fn)} := pure ($fname${args(captured)})\n" } ?: "")
    }

    // ---------------------------------------------------------------- function values

    /** If [fn] was a lambda, what it uses from around it, and its own parameters. */
    private val lifted = core.lambdas[fn]
    private val label = if (lifted == null) fn.name.asString() else "the lambda"
    private val captured = params.take(lifted?.captured ?: 0)
    private val own = params.drop(captured.size)
    private fun binders(ps: List<Param>) = ps.joinToString("") { " (${it.lean} : ${ty(it.type, it.at)})" }
    private fun args(ps: List<Param>) = ps.joinToString("") { " ${it.lean}" }
    private fun conditions(ps: List<Param>) = ps.mapNotNull { p -> model.invariant(p.type)?.let { p to "$it ${p.lean}" } }

    /** What the code that creates the function value learns about it: for all arguments that passed their `init` checks, it does what the contract of the lambda says. */
    private fun creation(requires: List<String>): String {
        return "abbrev $fname.fn.Contract : Prop := ${if (captured.isEmpty()) "" else "∀${binders(captured)}, "}⦃ ${(conditions(captured).map { "Kt.At ${loc(lifted!!.source, "value that this lambda uses")} (${it.second})" } + requires).joinToString(" ∧ ").ifEmpty { "True" }} ⦄ $fname.fn${args(captured)} " +
            "⦃ fun fn' => Kt.Fn${own.size}${own.joinToString("") { p -> " (${model.invariant(p.type) ?: "fun (_ : ${ty(p.type, p.at)}) => True"})" }} (fun${binders(own)} (r' : ${ty(fn.returnType, fn)}) => $fname.Ens$args r') fn' ∧ $fname.fn${args(captured)} = pure fn' ⦄\n"
    }
    private fun created(requires: Int): String {
        val given = conditions(captured).size; val all = given + requires
        fun part(i: Int) = if (all == 1) "h" else "h" + ".2".repeat(i) + if (i == all - 1) "" else ".1"
        val hs = conditions(own).indices.map { "h$it" }; val names = conditions(own).map { it.first }
        val req = ((0 until given).map { part(it) } + hs + (given until all).map { part(it) }).let { if (it.isEmpty()) "trivial" else if (it.size == 1) it[0] else "⟨${it.joinToString()}⟩" }
        val intro = (own.map { it.lean } + own.map { p -> names.indexOf(p).let { if (it < 0) "_" else "h$it" } }).let { if (it.isEmpty()) "" else "intro ${it.joinToString(" ")}; " }
        return "\ntheorem $fname.fn.verified : $fname.fn.Contract := by\n  ${if (captured.isEmpty()) "" else "intro${args(captured)}; "}refine (Kt.triple_iff _ _ _).mpr fun h => (Kt.Returns_iff _ _).mpr ⟨_, rfl, ?_, rfl⟩\n  " +
            "${intro}exact Kt.Returns.weaken ((Kt.triple_iff _ _ _).mp ($fname.verified$args) $req) (fun r hr => hr.1)"
    }

    /** `f(..)` for a function value. */
    private fun invoke(e: IrCall, out: Out, env: Env): String {
        val ts = core.functionParts(e.arguments[0]!!.type, e)
        val vs = e.arguments.mapIndexed { i, a -> expr(a!!, out, env, if (i == 0) a.type.nonNull() else ts[i - 1]) }
        return effect(out, "Kt.call ${loc(e, "call of ${(e.arguments[0] as? IrGetValue)?.symbol?.owner?.name ?: "a function value"}")} ${apply(vs)}")
    }
    private fun apply(vs: List<String>) = if (vs.size == 1) vs[0] else "(Kt.app${vs.size - 1} ${vs.joinToString(" ")})"

    /** What the function returns in Lean: [v] and the current state of the lent objects. */
    private fun outcome(v: String) = "($fname.Out.mk${if (unit) "" else " $v"}${changed.joinToString("") { " ${rootNames.getValue(Root((it.at as IrValueParameter).symbol))}" }})"

    /** The `init` checks as a proposition over the fields. The proof of `valid'` shows that it is exactly what the compiled check computes. */
    fun ownInvariant(): String {
        val c = model.conName(fn.parentAsClass)
        val claims = core.requirements(fn.parentAsClass).flatMap { conjuncts(it) }.map { prop(it, true) }
        return "@[simp, kt_unfold, grind =] def $c.Own'$binders : Prop := ${claims.joinToString(" ∧ ")}\ninstance$binders : Decidable ($c.Own'$args) := by unfold $c.Own'; infer_instance\n"
    }

    /** Emits the check that constructing [c] from [values] performs. */
    private fun construct(c: IrClass, values: List<String>, at: IrElement, out: Out) {
        if (core.requirements(c).isNotEmpty()) out.line("Kt.req ${loc(at, "init check of ${c.name}")} (${model.conName(c)}.Own'${values.joinToString("") { " $it" }})")
    }
    private fun constructed(c: IrClass, values: List<String>) = if (values.isEmpty()) model.con(c) else "(${model.con(c)} ${values.joinToString(" ")})"

    /** Default arguments are supported if they are constants; anything else may depend on other parameters. */
    private fun default(p: IrValueParameter): IrExpression = p.defaultValue!!.expression.takeIf { it is IrConst || it is IrGetEnumValue || it is IrGetObjectValue || literal(it) != null }
        ?: fail(p, "the default value of ${p.name} is not a constant")
    private fun argument(e: IrFunctionAccessExpression, i: Int): IrExpression {
        val p = e.symbol.owner.parameters[i]
        return e.arguments[i] ?: if (p.defaultValue != null) default(p) else fail(e, "missing argument ${p.name}")
    }

    private fun diverges(e: IrElement): Boolean = when (e) {
        is IrReturn, is IrThrow, is IrBreakContinue -> true
        is IrContainerExpression -> e.statements.lastOrNull()?.let { diverges(it) } ?: false
        is IrExpression -> e.type.isNothing()
        else -> false
    }

    // ---------------------------------------------------------------- mutable objects: every use of one is translated to its place

    /** In the order in which the objects appear. A loop writes lines for them in this order, and the same code has to give the same Lean every time. */
    private val rootNames = LinkedHashMap<Root, String>()
    private val rootTypes = LinkedHashMap<Root, IrType>()
    private fun own(r: Root, name: String, type: IrType) { rootNames[r] = name; rootTypes[r] = type }
    /** Loops have to keep the class invariant of the objects they change. */
    private fun mayBreak(n: String, type: IrType, at: IrElement, name: String) { model.invariant(type)?.let { mutable += "Kt.At ${loc(at, "init check of $name")} ($it $n)" } }

    /** A parameter that is only read. It never changes during the function, so facts about it can be kept like those about immutable values. */
    private fun constant(v: IrGetValue): IrValueSymbol? =
        if (!core.isMutable(v.type)) v.symbol.takeIf { immutable(it) } else flow.place[v]?.takeIf { it.path.isEmpty() }?.root?.key?.let { k -> params.firstOrNull { it.mode == Mode.READ && (it.at as? IrValueParameter)?.symbol == k } }?.let { (it.at as IrValueParameter).symbol }

    private fun placeOf(e: IrExpression): Place = when (e) {
        is IrGetValue -> flow.place[e] ?: Place(Root(e.symbol))
        is IrTypeOperatorCall -> placeOf(e.argument)
        is IrCall -> if (e.fq() == NOT_NULL) placeOf(e.arguments[0]!!) else placeOf(e.arguments[0]!!) + core.property(e)!!.name.asString()
        is IrContainerExpression -> placeOf(e.statements.last() as IrExpression)
        is IrWhen -> placeOf(e.live()!!)
        else -> fail(e, "internal error: not a place")
    }

    /** What evaluating the way to an object does besides finding it: null checks, and an early `return` as in `x ?: return`. */
    private fun refer(e: IrExpression, out: Out, env: Env) {
        when (e) {
            is IrTypeOperatorCall -> refer(e.argument, out, env)
            is IrCall -> { refer(e.arguments[0]!!, out, env); if (e.fq() == NOT_NULL) { val (v, t) = read(placeOf(e), e, out, env); if (t.isNullable()) nonNull(v, e, out) } }
            is IrContainerExpression -> { var en = env; for (x in e.statements.dropLast(1)) en = stmt(x, out, en); refer(e.statements.last() as IrExpression, out, en) }
            is IrWhen -> { val live = e.live()!!; branches(e.branches, out, out, env) { x, o, en -> if (x === live) o.line("pure ()") else stmt(x, o, en) }; refer(live, out, env) }
            else -> {}
        }
        lastTemp = ""
    }

    private fun fieldType(t: IrType, f: String) = core.fields(t.nonNull().classOrNull!!.owner).first { it.first == f }.second

    /** The object that [v] holds, if it may be null. */
    private fun present(v: String, at: IrElement, out: Out): String = remembered(v, out) ?: fresh("o").also { x -> out.line("let $x ← Kt.nn ${loc(at, "null check")} $v"); if (isFixed(v)) out.checked[v] = x }
    /** The same for a value that may get a name of its own. */
    private fun nonNull(v: String, at: IrElement, out: Out): String = remembered(v, out) ?: effect(out, "Kt.nn ${loc(at, "null check")} $v").also { if (isFixed(v)) out.checked[v] = it }
    /** Other lines use this name already, so it is not a new one that [rename] may change. */
    private fun remembered(v: String, out: Out): String? = out.held(v)?.also { lastTemp = "" }
    /** Is [v] a name, or a property of one, that means the same in the rest of the function? */
    private fun isFixed(v: String) = fixedName.matches(v) && v.substringBefore('.') !in assigned
    private val fixedName = Regex("(«[^»]+»|[\\w']+)(\\.(«[^»]+»|[\\w']+))*")
    /** The names behind `let mut`. */
    private val assigned = HashSet<String>()
    private fun mut(n: String): String { assigned += n; return n }

    /** The current object at [p], and its type there. */
    private fun read(p: Place, at: IrElement, out: Out, env: Env): Pair<String, IrType> {
        val own = ownClass(p.root)
        if (own != null) { // `this.f` while the object is being created: the value that `f` was just given
            val f = p.path.firstOrNull() ?: fail(at, "'this' cannot be used before the object is complete")
            return read(ownField(f), fieldType(own.defaultType, f), p.path.drop(1), at, out)
        }
        val v = rootNames[p.root] ?: fail(at, "nothing is known about this object here, probably because this code can never be reached; if so, remove it"); val t = rootTypes.getValue(p.root)
        val known = env.some[p.root.key].takeIf { t.isNullable() && p.path.isNotEmpty() }
        return if (known != null) read(known, t.nonNull(), p.path, at, out) else read(v, t, p.path, at, out)
    }
    private fun read(object_: String, type: IrType, path: List<String>, at: IrElement, out: Out): Pair<String, IrType> {
        var v = object_; var t = type
        for (f in path) {
            if (t.isNullable()) v = present(v, at, out)
            t = fieldType(t, f); v = "$v.${lid(f)}"
        }
        return v to t
    }
    private fun fit(v: String, from: IrType, to: IrType, at: IrElement, out: Out) = if (from.isNullable() && !to.isNullable()) present(v, at, out) else if (!from.isNullable() && to.isNullable()) "(some $v)" else v

    private fun write(p: Place, value: String, at: IrElement, out: Out) {
        var v = rootNames.getValue(p.root); var t = rootTypes.getValue(p.root)
        val outer = p.path.map { f -> if (t.isNullable()) { v = present(v, at, out) }; val o = v; val nullable = t.isNullable(); t = fieldType(t, f); v = "$v.${lid(f)}"; o to nullable }
        val new = p.path.indices.reversed().fold(value) { x, i -> val (o, nullable) = outer[i]; "{ $o with ${lid(p.path[i])} := $x }".let { if (nullable) "(some $it)" else it } }
        out.line("${rootNames.getValue(p.root)} := $new")
    }

    /** Calls and assignments that change objects, apart from [e] itself. If there are any, what was read before has to be written down. */
    private fun changesInside(e: IrElement): Boolean = elements(e).any { c -> c !== e && (c is IrSetValue || c is IrCall && (core.isSetter(c) || c.symbol.owner in core.functions && c.symbol.owner.parameters.any { core.mode(c.symbol.owner, it) == Mode.CHANGE })) }
    private var snapshots = false
    private fun <T> snapshots(e: IrElement, body: () -> T): T { val old = snapshots; snapshots = old || changesInside(e); try { return body() } finally { snapshots = old } }
    private fun snapshot(v: String, out: Out): String { if (!snapshots) return v; val x = fresh("now"); out.line("let $x := $v"); return x }

    private fun <T> scope(body: () -> T): T { val n = mutable.size; try { return body() } finally { while (mutable.size > n) mutable.removeAt(mutable.lastIndex) } }

    private fun body(e: IrExpression, out: Out, env: Env) {
        val n = out.lines.size
        scope { stmt(e, out, env) }
        if (out.lines.size == n) out.line("pure ()")
    }

    private fun stmt(s: IrStatement, out: Out, env: Env): Env {
        when (s) {
            is IrVariable -> {
                val init = s.initializer ?: fail(s, "variables must be initialised at their declaration")
                if (s in flow.names) { refer(init, out, env); return env }
                if (init is IrGetValue && !s.isVar && !core.isMutable(s.type) && immutable(init.symbol) && init.type == s.type) { alias[s.symbol] = init.symbol; return env }
                val v = snapshots(init) { expr(init, out, env, s.type) }
                if (core.isMutable(s.type)) {
                    val n = fresh(s.name.asString().replace("tmp\\d+_".toRegex(), "").replace("<this>", "self")); own(Root(s.symbol), n, s.type); mayBreak(n, s.type, s, s.name.asString())
                    if (!rename(out, v, "let mut ${mut(n)} ←")) out.line("let mut $n : ${ty(s.type, s)} := $v")
                    return env
                }
                if (!s.isVar && v in stable) { names[s.symbol] = v; return env }
                val n = fresh(s.name.asString().replace("tmp\\d+_".toRegex(), "").replace("<this>", "self"))
                names[s.symbol] = n
                if (s.isVar) model.invariant(s.type)?.let { mutable += "Kt.At ${loc(s, "init check of ${s.name}")} ($it $n)" }
                if (s.isVar) out.line("let mut ${mut(n)} : ${ty(s.type, s)} := $v") else if (!rename(out, v, "let $n ←")) out.line("let $n : ${ty(s.type, s)} := $v")
            }
            is IrSetValue -> {
                val v = snapshots(s.value) { expr(s.value, out, env, s.symbol.owner.type) }
                if (core.isMutable(s.symbol.owner.type)) { lastTemp = ""; out.line("${rootNames.getValue(Root(s.symbol))} := $v") }
                else if (!rename(out, v, "${nameOf(s.symbol, s)} ←")) out.line("${nameOf(s.symbol, s)} := $v")
            }
            is IrReturn -> {
                if (s.returnTargetSymbol != fn.symbol) fail(s, "return from a lambda is outside the core subset")
                snapshots(s.value) { returning(s.value, out, env) }
            }
            is IrWhen -> {
                // `if (x == null) return ...` narrows x for the rest of the block.
                val b = s.branches.singleOrNull()
                // `if (x == null || y == null) return ...` is the same as two checks one after the other. Written like this, both are known afterwards.
                val alternatives = b?.takeIf { diverges(it.result) && elements(it.result).none { e -> e is IrVariable || e is IrLoop || e is IrFunctionExpression } }?.let { alternatives(it.condition) }
                if (alternatives != null && alternatives.size in 2..4 && alternatives.any { test(it)?.isNull == true || nullTest(it) != null }) {
                    var en = env
                    for (c in alternatives) en = stmt(IrWhenImpl(s.startOffset, s.endOffset, s.type, s.origin, listOf(IrBranchImpl(b.startOffset, b.endOffset, c, b.result))), out, en)
                    return en
                }
                val m = b?.let { test(it.condition) }
                if (b != null && m != null && diverges(b.result) && (m.isNull || m.notIs != null)) {
                    // All lines of the alternative start in the same column, behind the '|'. Lean takes a line further to the left for the other case, without an error.
                    val scratch = out.child().child(); stmt(b.result, scratch, env); val alternative = "  | " + scratch.lines.joinToString("\n").trimStart()
                    if (m.isNull) {
                        val n = fresh(nameOf(m.symbol, s).trim('«', '»') + "_v")
                        out.line("let some $n := ${nameOf(m.symbol, s)}"); out.line(alternative)
                        return env.copy(some = env.some + (canon(m.symbol) to n))
                    }
                    val (pat, view) = pattern(m.notIs!!, nameOf(m.symbol, s))
                    out.line("let $pat := ${nameOf(m.symbol, s)}"); out.line(alternative)
                    return env.copy(views = env.views + (canon(m.symbol) to (m.notIs to view)))
                }
                // The same for a part of a mutable object that is not changed any more.
                if (b != null && diverges(b.result)) nullTest(b.condition)?.let { x ->
                    val scratch = out.scratch(); val v = expr(x, scratch, env, x.type)
                    if (scratch.lines.isEmpty() && isFixed(v) && out.held(v) == null) {
                        val c = out.child(); stmt(b.result, c, env); val n = fresh("o")
                        // Not `let some`: that would become a `match`, where the prover does not see the condition.
                        out.line("if $v = none then"); out.add(c); out.line("let $n ← Kt.nn ${loc(b, "null check")} $v"); out.checked[v] = n
                        return env
                    }
                }
                // The conditions are evaluated before the branches, which are statements of their own.
                branches(s.branches, out, out, env) { e, o, en ->
                    // `if (x == null) x ?: return 1`: Kotlin knows that the branch with the value of x is never taken, and here it has to be proved.
                    if (s.type.isNothing() && !diverges(e)) { scope { stmt(e, o, en) }; o.line("Kt.unreachable ${loc(e, "a value that cannot exist")}") } else body(e, o, en)
                }
            }
            is IrWhileLoop -> loop(s, out, env)
            is IrDoWhileLoop -> fail(s, "do-while loops are not supported yet")
            is IrBreakContinue -> {
                // Lean's `break` always leaves the innermost loop.
                if (s.loop != loops.last().loop) fail(s, "leaving an outer loop is not supported yet; use a variable, or a function of its own with 'return'")
                if (s is IrBreak) out.line("break") else { loops.last().counter?.let { out.line(it) }; out.line("continue") }
            }
            is IrThrow -> out.line("Kt.unreachable ${loc(s, "throw")}")
            is IrTypeOperatorCall -> if (s.operator == IrTypeOperator.IMPLICIT_COERCION_TO_UNIT) return stmt(s.argument, out, env) else snapshots(s) { expr(s, out, env, s.type) }
            is IrContainerExpression -> {
                if (s.origin == IrStatementOrigin.FOR_LOOP) { forLoop(s, out, env); return env }
                var en = env
                for (x in s.statements) en = stmt(x, out, en)
                return if (s.origin == null) env else en
            }
            is IrCall -> {
                if (s.specCall() != null) fail(s, "contract clauses must come first in the function or loop body")
                snapshots(s) { when {
                    s.type.isNothing() && s.symbol.owner !in core.functions -> out.line(impossible(s, s.symbol.owner.name.asString(), out))
                    s.fq() == "kotlin.require" || s.fq() == "kotlin.check" -> out.line("Kt.req ${loc(s, s.symbol.owner.name.asString())} (${cond(s.arguments[0]!!, out, env)})")
                    else -> { val v = expr(s, out, env, s.type); if (v == lastTemp) rename(out, v, "let _ ←") }
                } }
            }
            is IrGetValue, is IrConst, is IrGetObjectValue -> {}
            is IrExpression -> snapshots(s) { expr(s, out, env, s.type) }
            else -> fail(s, "${s::class.simpleName} is outside the core subset")
        }
        return env
    }

    private fun rename(out: Out, v: String, head: String): Boolean {
        if (v != lastTemp || v.isEmpty()) return false
        val i = out.lines.indexOfLast { it.startsWith("${out.indent}let $v ←") }
        if (i < 0) return false
        if (head.endsWith("(←") && i != out.lines.lastIndex) return false
        // Another line may use the name already, and it can get a new meaning now.
        val mentioned = Regex("(?<![\\w'».])${Regex.escape(v)}(?![\\w'«])")
        if (out.lines.drop(i + 1).any { mentioned.containsMatchIn(it) }) return false
        out.lines[i] = out.lines[i].replaceFirst("let $v ←", head); used.remove(v); lastTemp = ""
        out.checked.entries.removeAll { it.value == v || it.key.substringBefore('.') == v }
        return true
    }

    private fun returning(e: IrExpression, out: Out, env: Env) {
        when {
            e is IrWhen && e.origin != IrStatementOrigin.ANDAND && e.origin != IrStatementOrigin.OROR -> branches(e.branches, out, out, env) { x, o, en -> returning(x, o, en) }
            e is IrContainerExpression && e.statements.isNotEmpty() -> {
                var en = env
                for (x in e.statements.dropLast(1)) en = stmt(x, out, en)
                val last = e.statements.last()
                if (last is IrExpression) returning(last, out, en) else stmt(last, out, en)
            }
            diverges(e) -> stmt(e, out, env)
            else -> {
                var v = expr(e, out, env, fn.returnType)
                if (changed.isNotEmpty()) { lastTemp = ""; v = outcome(v) }
                val head = loopResult?.let { "$it := some" } ?: "return"
                if (rename(out, v, "$head (←")) out.lines[out.lines.lastIndex] += ")" else out.line("$head ${if (loopResult != null) "($v)" else v}")
                if (loopResult != null) out.line("break")
            }
        }
    }

    // ---------------------------------------------------------------- branching, with `match` recovered from type and null tests

    private class Test(val symbol: IrValueSymbol, val isA: IrClass? = null, val notIs: IrClass? = null, val isNull: Boolean = false, val notNull: Boolean = false)

    private fun test(c: IrExpression): Test? {
        if (c is IrTypeOperatorCall && (c.operator == IrTypeOperator.INSTANCEOF || c.operator == IrTypeOperator.NOT_INSTANCEOF)) {
            val v = c.argument as? IrGetValue ?: return null
            val k = c.typeOperand.classOrNull?.owner ?: return null
            if (!immutable(v.symbol) || core.isMutable(v.type) || core.root(k) == null || v.type.isNullable()) return null
            return if (c.operator == IrTypeOperator.INSTANCEOF) Test(v.symbol, isA = k) else Test(v.symbol, notIs = k)
        }
        if (c is IrCall && c.fq() == IR + "EQEQ") {
            val (a, b) = c.arguments.map { it!! }
            val v = (if (b.isNull()) a else if (a.isNull()) b else null) as? IrGetValue
            if (v != null && v.type.isNullable()) constant(v)?.takeIf { it.owner.type.isNullable() }?.let { return Test(it, isNull = true) }
            if (a is IrGetValue && b is IrGetObjectValue && immutable(a.symbol) && !a.type.isNullable() && core.root(b.symbol.owner) != null) return Test(a.symbol, isA = b.symbol.owner)
        }
        if (c is IrCall && c.fq() == "kotlin.Boolean.not") return test(c.arguments[0]!!)?.let { Test(it.symbol, it.notIs, it.isA, it.notNull, it.isNull) }
        return null
    }

    private fun alternatives(c: IrExpression): List<IrExpression> =
        if (c is IrWhen && c.origin == IrStatementOrigin.OROR) alternatives(c.branches[0].condition) + alternatives(c.branches[1].result) else listOf(c)

    /** The value that [c] compares with null. */
    private fun nullTest(c: IrExpression): IrExpression? = (c as? IrCall)?.takeIf { it.fq() == IR + "EQEQ" }?.let { e ->
        val (a, b) = e.arguments.map { it!! }; (if (b.isNull()) a else if (a.isNull()) b else null)?.takeIf { it.type.isNullable() && !it.isNull() } }

    private fun pattern(k: IrClass, base: String): Pair<String, Map<String, String>> {
        val view = core.fields(k).associate { (f, _) -> f to fresh("${base.trim('«', '»')}_$f").also { stable += it } }
        return ".${lid(k.name.asString())}${view.values.joinToString("") { " $it" }}" to view
    }

    private fun branches(bs: List<IrBranch>, pre: Out, out: Out, env: Env, leaf: (IrExpression, Out, Env) -> Unit) {
        if (bs.isEmpty()) { out.line("pure ()"); return }
        val b = bs.first(); val rest = bs.drop(1)
        if (b.condition.isTrue()) { leaf(b.result, out, env); return }
        fun arm(head: String, en: Env, f: (Out, Env) -> Unit) { out.line(head); val c = out.child().child(); f(c, en); out.add(c) }
        val m = test(b.condition)
        if (m != null) {
            val v = nameOf(m.symbol, b.condition); val key = canon(m.symbol)
            out.line("match $v with")
            when {
                m.isA != null -> {
                    val root = core.root(m.isA)!!
                    val run = bs.takeWhile { x -> test(x.condition)?.let { it.isA != null && canon(it.symbol) == key } == true }
                    for (x in run) {
                        val k = test(x.condition)!!.isA!!
                        val (pat, view) = pattern(k, v)
                        arm("| $pat =>", env.copy(views = env.views + (key to (k to view)))) { o, en -> leaf(x.result, o, en) }
                    }
                    if (root.sealedSubclasses.any { s -> run.none { test(it.condition)!!.isA == s.owner } }) arm("| _ =>", env) { o, en -> branches(bs.drop(run.size), o, o, en, leaf) }
                }
                m.notIs != null -> {
                    val (pat, view) = pattern(m.notIs, v)
                    arm("| $pat =>", env.copy(views = env.views + (key to (m.notIs to view)))) { o, en -> branches(rest, o, o, en, leaf) }
                    if (core.root(m.notIs)!!.sealedSubclasses.size > 1) arm("| _ =>", env) { o, en -> leaf(b.result, o, en) }
                }
                else -> {
                    val n = fresh(v.trim('«', '»') + "_v"); val known = env.copy(some = env.some + (key to n))
                    arm("| none =>", env) { o, en -> if (m.isNull) leaf(b.result, o, en) else branches(rest, o, o, en, leaf) }
                    arm("| some $n =>", known) { o, en -> if (m.isNull) branches(rest, o, o, en, leaf) else leaf(b.result, o, en) }
                }
            }
            return
        }
        val c = snapshots(b.condition) { cond(b.condition, pre, env) }
        out.line("if $c then"); val t = out.child(); leaf(b.result, t, env); out.add(t)
        enumSubject = enumTest(b.condition)
        if (rest.isNotEmpty()) { out.line("else"); val e = out.child(); branches(rest, e, e, env, leaf); out.add(e) }
    }

    /** The enum value that the last condition compared: when all entries are excluded, the compiler's `else` is unreachable. */
    private var enumSubject: IrGetValue? = null
    private fun enumTest(c: IrExpression): IrGetValue? = c.calls().firstOrNull { it.fq() == IR + "EQEQ" && it.arguments[1] is IrGetEnumValue }?.arguments?.get(0) as? IrGetValue
    private fun impossible(at: IrExpression, what: String, out: Out): String {
        val s = enumSubject?.takeIf { it.type.classOrNull?.owner in core.classes && !it.type.isNullable() }
        if (what.contains("noWhenBranchMatched", ignoreCase = true) && s != null) out.line("Kt.known (${model.name(s.type.classOrNull!!.owner)}.all' ${nameOf(s, at)})")
        return "Kt.unreachable ${loc(at, what)}"
    }
    private fun nameOf(v: IrGetValue, at: IrElement) = nameOf(v.symbol, at)

    /** `let t ← if/match ...` */
    private fun valueOf(bs: List<IrBranch>, out: Out, env: Env, expected: IrType): String {
        val c = out.child()
        branches(bs, out, c, env) { e, o, en -> if (diverges(e)) stmt(e, o, en) else o.line("pure ${expr(e, o, en, expected)}") }
        val t = fresh("t"); out.line("let $t ←"); out.add(c); lastTemp = ""
        return t
    }

    private fun effect(out: Out, action: String): String { val t = fresh("t"); out.line("let $t ← $action"); lastTemp = t; return t }

    // ---------------------------------------------------------------- expressions

    /** A Lean `Prop` for a condition, or a Boolean test when it cannot be written without effects. */
    private fun cond(e: IrExpression, out: Out, env: Env): String {
        if (e is IrCall) {
            val fq = e.fq()
            if (fq == "kotlin.Boolean.not") return "¬ (${cond(e.arguments[0]!!, out, env)})"
            comparison(e)?.let { (op, a, b) -> val x = math(a, out, env); val y = math(b, out, env); return "$x $op $y" }
            range(e)?.let { val a = math(it.low, out, env); val b = math(it.high, out, env); val x = math(it.x, out, env); return "($a ≤ $x ∧ $x ${if (it.open) "<" else "≤"} $b)" }
            if (fq == IR + "EQEQ") return equality(e, out, env)
        }
        if (e is IrWhen && (e.origin == IrStatementOrigin.ANDAND || e.origin == IrStatementOrigin.OROR)) {
            val and = e.origin == IrStatementOrigin.ANDAND
            val rhs = if (and) e.branches[0].result else e.branches[1].result
            val scratch = out.scratch(); val keep = HashSet(used); val before = out.lines.size; val checked = LinkedHashMap(out.checked)
            val l = cond(e.branches[0].condition, out, env)
            val r = cond(rhs, scratch, env)
            if (scratch.lines.isEmpty()) return "($l ${if (and) "∧" else "∨"} $r)"
            // Start again, with the right side in a branch of its own. What the left side does must not be there twice.
            used.clear(); used += keep; while (out.lines.size > before) out.lines.removeAt(out.lines.lastIndex); out.checked.clear(); out.checked += checked
            return valueOf(e.branches, out, env, e.type) + " = true"
        }
        if (e is IrTypeOperatorCall && e.operator == IrTypeOperator.INSTANCEOF) return instance(e, expr(e.argument, out, env, e.argument.type)) + " = true"
        if (e is IrTypeOperatorCall && e.operator == IrTypeOperator.NOT_INSTANCEOF) return instance(e, expr(e.argument, out, env, e.argument.type)) + " = false"
        return expr(e, out, env, e.type) + " = true"
    }

    private fun instance(e: IrTypeOperatorCall, v: String): String {
        val k = e.typeOperand.classOrNull?.owner ?: fail(e, "type test against ${e.typeOperand.render()}")
        val r = core.root(k)
        if (r == null) { if (e.argument.type.nonNull() == e.typeOperand && e.argument.type.isNullable()) return "$v.isSome"; fail(e, "type test against ${k.name}") }
        if (e.argument.type.isNullable()) fail(e, "type test on a nullable sealed value is not supported yet; test for null first")
        return "(${model.name(r)}.is${lid(k.name.asString())} $v)"
    }

    private fun comparison(e: IrCall): Triple<String, IrExpression, IrExpression>? {
        val op = compare[e.fq().removePrefix(IR)] ?: return null
        val a = e.arguments[0]!!; val b = e.arguments[1]!!
        if (a is IrCall && a.fq().endsWith(".compareTo") && b is IrConst && b.value == 0) {
            a.arguments.firstOrNull { it != null && !it.type.isInt() && !it.type.isLong() }?.let { fail(e, "only Int and Long can be compared with $op") }
            return Triple(op, a.arguments[0]!!, a.arguments[1]!!)
        }
        return Triple(op, a, b)
    }

    /** `x in a..b`, `x in a until b`: the bounds, and whether the upper one is excluded. */
    private class Range(val x: IrExpression, val low: IrExpression, val high: IrExpression, val open: Boolean)
    private fun range(e: IrExpression): Range? {
        if (e !is IrCall || e.symbol.owner.name.asString() != "contains") return null
        val r = e.arguments[0] as? IrCall ?: return null; val x = e.arguments[1] ?: return null
        val open = when (r.fq()) { "kotlin.Int.rangeTo", "kotlin.Long.rangeTo" -> false; "kotlin.ranges.until", "kotlin.Int.rangeUntil", "kotlin.Long.rangeUntil" -> true; else -> return null }
        return Range(x, r.arguments[0]!!, r.arguments[1]!!, open).takeIf { listOf(it.x, it.low, it.high).all { n -> !n.type.isNullable() && numeric(n.type) } }
    }

    private fun numeric(t: IrType) = t.nonNull().let { it.isInt() || it.isLong() }

    private fun equality(e: IrCall, out: Out, env: Env): String {
        val a = e.arguments[0]!!; val b = e.arguments[1]!!
        if (a.isNull() || b.isNull()) {
            val x = if (a.isNull()) b else a; val v = expr(x, out, env, x.type)
            return if (x.type.isNullable()) "$v = none" else "False" // a smart cast has already excluded null
        }
        if (!a.type.isNullable() && !b.type.isNullable() && numeric(a.type) && numeric(b.type)) return "${math(a, out, env)} = ${math(b, out, env)}"
        val t = if (a.type.isNullable() || b.type.isNullable()) a.type.makeNullable() else a.type
        ty(a.type, a); ty(b.type, b)
        return "${expr(a, out, env, t)} = ${expr(b, out, env, t)}"
    }

    private fun math(e: IrExpression, out: Out, env: Env): String = literal(e) ?: "${expr(e, out, env, e.type.nonNull())}.toInt"

    private fun string(e: IrConst): String {
        val s = e.value as String
        if (s.any { it.isSurrogate() || it.isISOControl() }) fail(e, "string literals in the core may not contain control characters or surrogates")
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
    }

    private fun literal(e: IrExpression): String? = when {
        e is IrConst && (e.kind == IrConstKind.Int || e.kind == IrConstKind.Long) -> e.value.toString().let { if (it.startsWith("-")) "($it)" else it }
        e is IrCall && (e.fq() == "kotlin.Int.toLong" || e.fq() == "kotlin.Number.toLong") -> literal(e.arguments[0]!!)
        e is IrCall && e.origin == IrStatementOrigin.GET_PROPERTY && e.fq().contains("Companion") && e.fq().contains("_VALUE") -> {
            val long = e.fq().contains("Long"); val max = e.fq().contains("MAX")
            (if (long) (if (max) Long.MAX_VALUE else Long.MIN_VALUE) else (if (max) Int.MAX_VALUE else Int.MIN_VALUE)).toString().let { if (max) it else "($it)" }
        }
        else -> null
    }

    /** Kotlin accepts a function for `(Int?) -> Int` where one for `(Int) -> Int` is needed. In Lean, these are different types. */
    private fun sameFunction(from: IrType, to: IrType, e: IrElement) {
        if (from.isFunctionType() && to.isFunctionType() && ty(from.nonNull(), e) != ty(to.nonNull(), e)) fail(e, "this function has the type ${from.render()}, but ${to.render()} is needed here; write a lambda that calls it")
    }
    private fun coerce(v: String, from: IrType, to: IrType, e: IrExpression, out: Out, env: Env): String = sameFunction(from, to, e).let { when {
        from.isNullable() && !to.isNullable() && !from.isNullableNothing() ->
            (e as? IrGetValue)?.let { constant(it) }?.let { env.some[canon(it)] } ?: nonNull(v, e, out)
        !from.isNullable() && to.isNullable() && !from.isNothing() && !to.isAny() && !to.isNullableAny() -> "(some $v)"
        else -> v
    } }

    private fun expr(e: IrExpression, out: Out, env: Env, expected: IrType): String {
        return coerce(raw(e, out, env, expected), typeOf(e, expected), expected, e, out, env)
    }
    /** `when`/blocks already coerce their leaves to the expected type. */
    private fun typeOf(e: IrExpression, expected: IrType) = when (e) {
        is IrWhen -> if (e.origin == IrStatementOrigin.ANDAND || e.origin == IrStatementOrigin.OROR) e.type else expected
        is IrContainerExpression -> expected
        else -> e.type
    }

    private fun raw(e: IrExpression, out: Out, env: Env, expected: IrType): String {
        literal(e)?.let { return "(${it.trim('(', ')')} : ${ty(e.type, e)})" }
        return when (e) {
            is IrConst -> when (e.kind) { IrConstKind.Boolean -> e.value.toString(); IrConstKind.Null -> "none"; IrConstKind.String -> string(e); else -> fail(e, "${e.kind} literals are outside the core subset") }
            is IrGetValue -> if (core.isMutable(e.type)) read(placeOf(e), e, out, env).let { (v, t) -> fit(v, t, e.type, e, out) } else nameOf(e.symbol, e).let { if (immutable(e.symbol)) it else snapshot(it, out) }
            is IrGetObjectValue -> core.root(e.symbol.owner)?.let { "${model.name(it)}.${lid(e.symbol.owner.name.asString())}" } ?: if (e.type.isUnit()) "()" else fail(e, "object ${e.symbol.owner.name} is not a core value")
            is IrGetEnumValue -> { ty(e.type, e); "${model.name(e.symbol.owner.parentAsClass)}.${lid(e.symbol.owner.name.asString())}" }
            is IrConstructorCall -> {
                val k = e.symbol.owner.parentAsClass
                if (k !in core.classes) fail(e, "constructing ${k.kotlinFqName} is outside the core subset")
                val ps = e.symbol.owner.parameters
                val vs = ps.indices.map { i -> expr(argument(e, i), out, env, ps[i].type) }.let { if (core.isPlain(k)) initialise(k, ps, it, e, out, env) else it }
                construct(k, vs, e, out)
                constructed(k, vs)
            }
            is IrTypeOperatorCall -> when (e.operator) {
                IrTypeOperator.INSTANCEOF -> instance(e, expr(e.argument, out, env, e.argument.type))
                IrTypeOperator.NOT_INSTANCEOF -> "(!${instance(e, expr(e.argument, out, env, e.argument.type))})"
                IrTypeOperator.IMPLICIT_CAST -> { ty(e.typeOperand, e); expr(e.argument, out, env, if (e.typeOperand.isNullable()) e.argument.type else e.argument.type.nonNull()) }
                else -> fail(e, "'as' casts are outside the core subset; use 'is' and a smart cast")
            }
            is IrWhen -> if (e.origin == IrStatementOrigin.ANDAND || e.origin == IrStatementOrigin.OROR) {
                val scratch = out.scratch(); val keep = HashSet(used)
                val c = cond(e, scratch, env)
                if (scratch.lines.isEmpty()) "(decide $c)" else { used.clear(); used += keep; valueOf(e.branches, out, env, e.type) }
            } else valueOf(e.branches, out, env, expected)
            is IrContainerExpression -> {
                var en = env
                for (s in e.statements.dropLast(1)) en = stmt(s, out, en)
                expr(e.statements.last() as? IrExpression ?: fail(e, "block without a value"), out, en, expected)
            }
            is IrCall -> call(e, out, env)
            is IrThrow -> effect(out, "Kt.unreachable ${loc(e, "throw")}")
            is IrFunctionExpression, is IrFunctionReference -> fail(e, "function values are outside the core subset")
            is IrStringConcatenation -> fail(e, "strings are outside the core subset")
            else -> fail(e, "${e::class.simpleName} is outside the core subset")
        }
    }

    /** Classes whose constructor is being evaluated, with the properties that already have a value. */
    private val beginning = LinkedHashMap<IrClass, MutableMap<String, String>>()
    /** The first values of all properties of a class that may have more of them than its constructor has parameters. */
    private fun initialise(k: IrClass, ps: List<IrValueParameter>, arguments: List<String>, at: IrElement, out: Out, env: Env): List<String> {
        if (k in beginning) fail(at, "creating a ${k.name} creates another ${k.name}, without end")
        for ((p, v) in ps.zip(arguments)) { names[p.symbol] = v; own(Root(p.symbol), v, p.type) }
        val values = LinkedHashMap<String, String>(); beginning[k] = values
        for (p in core.properties(k)) values[p.name.asString()] = expr(p.backingField!!.initializer!!.expression, out, env, p.backingField!!.type)
        beginning.remove(k)
        return values.values.toList()
    }

    /** `x.f = value` */
    private fun assign(e: IrCall, p: IrProperty, out: Out, env: Env): String {
        val (target, value) = e.arguments.map { it!! }
        refer(target, out, env)
        val v = expr(value, out, env, p.backingField!!.type)
        write((flow.place[e] ?: fail(e, "this code cannot be reached")) + p.name.asString(), v, e, out)
        lastTemp = ""
        return "()"
    }

    private fun call(e: IrCall, out: Out, env: Env): String {
        val f = e.symbol.owner; val fq = e.fq(); val op = f.name.asString()
        val prim = fq.removePrefix("kotlin.Int.").removePrefix("kotlin.Long.") != fq
        fun a(i: Int) = e.arguments[i]!!
        if (prim) {
            val w = if (e.type.isLong()) "64" else if (e.type.isInt()) "32" else ""
            arith[op]?.let { o -> val x = math(a(0), out, env); val y = math(a(1), out, env); return effect(out, "Kt.chk$w ${loc(e, "overflow")} ($x $o $y)") }
            when (op) {
                "div", "rem" -> { val x = math(a(0), out, env); val y = math(a(1), out, env); return effect(out, "Kt.$op$w ${loc(e, "division")} ${paren(x)} ${paren(y)}") }
                "unaryMinus" -> return effect(out, "Kt.chk$w ${loc(e, "overflow")} (-${math(a(0), out, env)})")
                "inc" -> return effect(out, "Kt.chk$w ${loc(e, "overflow")} (${math(a(0), out, env)} + 1)")
                "dec" -> return effect(out, "Kt.chk$w ${loc(e, "overflow")} (${math(a(0), out, env)} - 1)")
                "unaryPlus" -> return expr(a(0), out, env, e.type)
                "toLong" -> return if (a(0).type.isLong()) expr(a(0), out, env, e.type) else "(Kt.i2l ${expr(a(0), out, env, a(0).type)})"
                "toInt" -> return if (a(0).type.isInt()) expr(a(0), out, env, e.type) else effect(out, "Kt.chk32 ${loc(e, "lossy toInt")} ${math(a(0), out, env)}")
            }
        }
        if (fq == "kotlin.Number.toLong") return "(Kt.i2l ${expr(a(0), out, env, a(0).type)})"
        if (comparison(e) != null || range(e) != null || fq == IR + "EQEQ" || fq == "kotlin.Boolean.not") return "(decide (${cond(e, out, env)}))"
        when (fq) {
            IR + "CHECK_NOT_NULL" -> return expr(a(0), out, env, a(0).type.nonNull())
            IR + "noWhenBranchMatchedException", "kotlin.internal.throwNoWhenBranchMatchedException", "kotlin.error" -> return effect(out, impossible(e, op, out))
        }
        val prop = f.correspondingPropertySymbol?.owner
        if (core.isSetter(e)) return assign(e, prop!!, out, env)
        if (prop != null && f == prop.getter && f !in core.functions) {
            val recv = a(0); val k = f.parentAsClass
            if (k !in core.classes) fail(e, "property ${prop.name} of ${k.kotlinFqName} is outside the core subset")
            if (core.isMutable(k) && !isOwnValue(recv)) {
                if (!core.isPlace(recv)) return "${expr(recv, out, env, recv.type.nonNull())}.${lid(prop.name.asString())}"
                refer(recv, out, env)
                return snapshot(read(placeOf(recv) + prop.name.asString(), e, out, env).first, out)
            }
            if (core.fields(k).none { it.first == prop.name.asString() }) fail(e, "property ${prop.name} is not a primary-constructor property")
            return fieldsOf(recv, k, e, out, env)(prop.name.asString())
        }
        if (op == "copy" && f.parent in core.classes && f.origin == IrDeclarationOrigin.GENERATED_DATA_CLASS_MEMBER) {
            val k = f.parentAsClass
            val old = fieldsOf(a(0), k, e, out, env)
            val vs = core.fields(k).mapIndexed { i, (n, t) -> e.arguments[i + 1]?.let { expr(it, out, env, t) } ?: old(n) }
            construct(k, vs, e, out)
            return constructed(k, vs)
        }
        if (e.isInvoke()) return invoke(e, out, env)
        core.lambdas[f]?.let { l -> return effect(out, model.callName(f) + (0 until l.captured).joinToString("") { " " + expr(e.arguments[it]!!, out, env, f.parameters[it].type) }) }
        if (f in core.functions) {
            // Borrowed objects are read when the call starts. The flow check makes sure that later arguments leave them alone.
            val early = f.parameters.indices.map { i -> val x = argument(e, i); if (x in flow.place && core.isPlace(x) && core.mode(f, f.parameters[i]) != Mode.TAKE) { refer(x, out, env); null } else expr(x, out, env, f.parameters[i].type) }
            val vs = early.mapIndexed { i, v -> v ?: argument(e, i).let { x -> read(flow.place.getValue(x), x, out, env).let { (o, t) -> fit(o, t, f.parameters[i].type, x, out) } } }
            val action = model.name(f) + vs.joinToString("") { " $it" }
            val lent = f.parameters.filter { core.mode(f, it) == Mode.CHANGE }
            if (lent.isEmpty()) return effect(out, action)
            val t = effect(out, action); lastTemp = ""
            for (p in lent) flow.place[argument(e, f.parameters.indexOf(p))]?.let { place ->
                val now = model.outName(p); val type = place.path.fold(rootTypes.getValue(place.root)) { x, n -> fieldType(x, n) }
                write(place, fit("$t.$now", p.type, type, e, out), e, out)
            }
            return if (f.returnType.isUnit()) "()" else "$t.result"
        }
        fail(e, "call to $fq, which is not a core function")
    }
    /** In `init` blocks and initial values, a property of `this` is the value it was just given. */
    private fun isOwnValue(e: IrExpression) = e is IrGetValue && ownClass(Root(e.symbol)) != null
    private fun ownClass(r: Root): IrClass? = (beginning.keys + listOfNotNull((fn as? IrConstructor)?.parentAsClass)).firstOrNull { it.thisReceiver?.symbol == r.key }
    private fun ownField(name: String) = beginning.values.lastOrNull()?.let { it[name] } ?: params.first { it.name == name }.lean

    /** How to read the fields of [recv], which has the static type [k] here. */
    private fun fieldsOf(recv: IrExpression, k: IrClass, at: IrExpression, out: Out, env: Env): (String) -> String {
        if (isOwnValue(recv)) return { ownField(it) }
        val r = core.root(k) ?: return expr(recv, out, env, recv.type.nonNull()).let { x -> { "$x.${lid(it)}" } }
        val value = generateSequence(recv) { (it as? IrTypeOperatorCall)?.takeIf { t -> t.operator == IrTypeOperator.IMPLICIT_CAST }?.argument }.last()
        (value as? IrGetValue)?.let { env.views[canon(it.symbol)] }?.takeIf { it.first == k }?.let { view -> return { view.second.getValue(it) } }
        val v = effect(out, "${model.name(r)}.as${lid(k.name.asString())} ${loc(at, "smart cast")} ${expr(recv, out, env, recv.type.nonNull())}")
        lastTemp = ""
        return { "$v.${lid(it)}" }
    }
    private fun paren(s: String) = if (s.contains(' ') && !s.startsWith("(") || s.contains(".toInt") && !s.startsWith("(")) "($s)" else s

    // ---------------------------------------------------------------- loops

    /** The loops around the current statement, and what a `for` loop has to do before the next round. */
    private class Inside(val loop: IrLoop, val counter: String?)
    private val loops = mutableListOf<Inside>()
    private fun <T> inside(l: IrLoop, counter: String?, body: () -> T): T { loops += Inside(l, counter); try { return scope(body) } finally { loops.removeAt(loops.lastIndex) } }

    private fun loop(l: IrWhileLoop, out: Out, env: Env) = withReturns(l, out) {
        val stmts = (l.body as? IrContainerExpression)?.statements ?: listOfNotNull(l.body)
        val spec = stmts.takeWhile { it.specCall() != null }.map { it.specCall()!! }
        val pre = out.child(); val outer = rootNames.keys.toSet()
        val c = inside(l, null) { snapshots(l.condition) { cond(l.condition, pre, env) } }
        val b = out.child(); var en = env
        inside(l, null) { for (s in stmts.drop(spec.size)) en = stmt(s, b, en) }
        loopHeader(l, if (pre.lines.isEmpty()) "while $c" else "repeat", spec, !breaks(l), out, null, unchangedBy(l, outer, out))
        if (pre.lines.isEmpty()) out.line("do") else { out.add(pre); out.line("  if ¬ ($c) then break") }
        if (b.lines.isEmpty()) b.line("pure ()")
        out.add(b)
    }

    /** What a loop leaves alone in the objects that it changes does not have to be written down as an invariant. */
    private fun unchangedBy(l: IrLoop, outer: Set<Root>, out: Out): List<String> {
        val writes = flow.loopWrites[l] ?: return emptyList()
        return outer.mapNotNull { r ->
            val n = rootNames.getValue(r); val before = fresh(n.trim('«', '»') + "_before")
            unchanged(rootTypes.getValue(r), effects!!.of(r, writes).ifEmpty { return@mapNotNull null }, before, n)?.also { out.line("let $before := $n") }
        }
    }
    /** The claim that [now] differs from [before] only in the parts that [written] lists. */
    private fun unchanged(t: IrType, written: Set<List<String>>, before: String, now: String): String? {
        val same = effects!!.unchanged(t, written).map { it.joinToString(".") { f -> lid(f) } }
        if (t.isNullable()) return if (emptyList<String>() in written) null else "(Kt.Same (fun (x y : ${model.type(t.nonNull(), fn)}) => ${same.joinToString(" ∧ ") { "y.$it = x.$it" }.ifEmpty { "True" }}) $before $now)"
        return if (same.isEmpty()) null else "(${same.joinToString(" ∧ ") { "$now.$it = $before.$it" }})"
    }

    private fun contains(l: IrLoop, p: (IrElement) -> Boolean): Boolean { var j = false
        l.body?.acceptVoid(object : IrVisitorVoid() { override fun visitElement(element: IrElement) { if (p(element)) j = true; element.acceptChildrenVoid(this) } }); return j }
    private fun breaks(l: IrLoop) = contains(l) { it is IrBreak && it.loop == l }

    /** Runs [body] with `return` turned into "store the result and break", and hands the result on after the loop. */
    private fun withReturns(l: IrLoop, out: Out, body: () -> Unit) {
        val outer = loopResult
        if (!contains(l) { it is IrReturn && it.returnTargetSymbol == fn.symbol }) { loopResult = null; body(); loopResult = outer; return }
        val r = fresh("ret"); loopResult = r
        out.line("let mut ${mut(r)} : Option $result := none"); body(); loopResult = outer
        val v = fresh("ret_v"); out.line("if let some $v := $r then"); out.line(if (outer != null) "  $outer := some $v" else "  return $v"); if (outer != null) out.line("  break")
    }

    private fun loopHeader(l: IrLoop, head: String, spec: List<IrCall>, exitFact: Boolean, out: Out, extra: Pair<String, String>?, auto: List<String> = emptyList()) {
        val invs = spec.filter { it.fq() == DSL + "invariant" }.flatMap { conjuncts(it.lambda().single()) }
            .map { "Kt.At ${loc(it, "invariant")} (${atLoopHead { prop(it, true) }})" }
        val measure = spec.singleOrNull { it.fq() == DSL + "decreases" }?.let { atLoopHead { measure(it.lambda().single()) } }
            ?: extra?.first ?: fail(l, "every loop in the core needs a 'decreases { }' measure")
        val left = loopResult?.let { "done = true → $it = none" } ?: "done = true"
        val exit = if (exitFact) listOf("($left → ${extra?.second ?: atLoopHead { prop(l.condition, false) }})") else emptyList()
        val returned = loopResult?.let { r ->
            val v = fresh("r"); listOf("($r = none ∨ done = true)") + ensures(v).map { "(∀ $v, $r = some $v → $it)" }
        } ?: emptyList()
        out.line(head)
        // `return` leaves the loop at once: from then on, only the result counts.
        val kept = (auto + mutable + invs).map { c -> loopResult?.let { "($it = none → $c)" } ?: c }
        out.line("  invariant done => " + (kept + returned + exit).ifEmpty { listOf("True") }.joinToString("\n${out.indent}    ∧ "))
        out.line("  decreasing $measure")
    }

    /** `for (i in a until b)`: a counting loop; the variant and the bound on i are generated. */
    private fun forLoop(s: IrContainerExpression, out: Out, env: Env) {
        val range = ((s.statements[0] as IrVariable).initializer as? IrCall)?.arguments?.get(0) as? IrCall
        val l = s.statements[1] as IrWhileLoop
        if (range == null || range.fq() !in setOf("kotlin.ranges.until", "kotlin.Int.rangeUntil") || !range.arguments[0]!!.type.isInt()) fail(s, "for loops are supported over 'a until b' / 'a..<b' with Int bounds only")
        val body = (l.body as IrContainerExpression).statements
        val v = body[0] as IrVariable
        val inner = (body[1] as? IrContainerExpression)?.takeIf { it.origin != IrStatementOrigin.FOR_LOOP && body.size == 2 }?.statements ?: body.drop(1)
        val a = expr(range.arguments[0]!!, out, env, range.arguments[0]!!.type)
        val hi = fresh("${v.name}_end"); out.line("let $hi : Int32 := ${expr(range.arguments[1]!!, out, env, range.arguments[1]!!.type)}")
        val lo = fresh("${v.name}_start"); out.line("let $lo : Int32 := $a")
        val n = fresh(v.name.asString()); names[v.symbol] = n
        val from = literal(range.arguments[0]!!) ?: "$lo.toInt"; val to = literal(range.arguments[1]!!) ?: "$hi.toInt"
        val end = (from.toIntOrNull()?.let { a -> to.toIntOrNull()?.let { b -> maxOf(a, b).toString() } }) ?: "max $from $to"
        withReturns(l, out) {
        out.line("let mut ${mut(n)} : Int32 := $lo")
        val spec = inner.takeWhile { it.specCall() != null }.map { it.specCall()!! }
        val b = out.child(); var en = env; val outer = rootNames.keys.toSet()
        val next = "$n ← Kt.chk32 ${loc(l, "loop counter")} ($n.toInt + 1)"
        inside(l, next) { for (x in inner.drop(spec.size)) en = stmt(x, b, en) }
        b.line(next)
        loopHeader(l, "while $n.toInt < $to", spec, !breaks(l), out, "($to - $n.toInt).toNat" to "($n.toInt = $end)", unchangedBy(l, outer, out) + listOf("($from ≤ $n.toInt ∧ $n.toInt ≤ $end)"))
        out.line("do"); out.add(b)
        }
    }

    // ---------------------------------------------------------------- clauses: Kotlin Booleans read as Lean propositions over unbounded integers

    /** What a mutable object is called in a clause: at the start of the function, at its end, or in its code. */
    private var objectName: (Root) -> String = ::atStart
    private fun atStart(r: Root) = params.firstOrNull { (it.at as? IrValueParameter)?.symbol == r.key || names[r.key] == it.lean }?.lean ?: fail(fn, "internal error: this object is not a parameter")
    private fun <X> with(naming: (Root) -> String, body: () -> X): X { val old = objectName; objectName = naming; try { return body() } finally { objectName = old } }
    private fun <X> atLoopHead(body: () -> X): X { loopHead = true; try { return with({ rootNames.getValue(it) }, body) } finally { loopHead = false } }
    /** `while (x != null) { invariant { .. x .. } }`: Kotlin casts x to a type without null here, but an invariant also holds when the loop has ended. */
    private var loopHead = false
    /** Inside of `old()`. */
    private var before = false

    private fun objectTerm(e: IrGetValue, k: (T) -> String): String {
        val p = if (before) Place(Root(e.symbol)) else placeOf(e); val root = if (before) atStart(p.root) else objectName(p.root)
        fun go(v: String, t: IrType, path: List<String>): String = when {
            path.isEmpty() -> if (t.isNullable() && !e.type.isNullable()) bind("Kt.nn \"\" $v", e.type, k) else k(Raw(if (!t.isNullable() && e.type.isNullable()) "(some $v)" else v, e.type))
            t.isNullable() -> bind("Kt.nn \"\" $v", t.nonNull()) { go(it.s, t.nonNull(), path) }
            else -> go("$v.${lid(path[0])}", fieldType(t, path[0]), path.drop(1))
        }
        return go(root, if (before) e.symbol.owner.type else rootTypes[p.root] ?: e.symbol.owner.type, p.path)
    }

    private sealed interface T { val s: String }
    private class Raw(override val s: String, val type: IrType) : T
    private class Num(override val s: String) : T

    private fun num(t: T, at: IrElement): String = when (t) { is Num -> t.s; is Raw -> if (numeric(t.type)) "${t.s}.toInt" else fail(at, "not a number") }
    private fun numTerm(x: IrExpression, k: (String) -> String) = term(x) { t ->
        if (t is Raw && t.type.isNullable()) bind("Kt.nn \"\" ${t.s}", t.type.nonNull()) { k(num(it, x)) } else k(num(t, x)) }
    private fun present(t: T, k: (T) -> String) = if (t is Raw && t.type.isNullable()) bind("Kt.nn \"\" ${t.s}", t.type.nonNull(), k) else k(t)
    /** Back to a machine value, for arguments and constructor fields; claims that it fits. */
    private fun machine(t: T, type: IrType, k: (String) -> String): String = when (t) {
        is Raw -> if (type.isNullable() && !t.type.isNullable()) k("(some ${t.s})") else if (loopHead && !type.isNullable()) present(t) { k(it.s) } else k(t.s)
        is Num -> { val w = if (type.nonNull().isLong()) "64" else "32"; val v = "(Int$w.ofInt ${paren(t.s)})"; "(Kt.InI$w ${paren(t.s)} ∧ ${k(if (type.isNullable()) "(some $v)" else v)})" }
    }

    /** What a claim contains if one of its operations can fail: calls, null checks, limits of numbers, division, `init` checks, and a `when` without a match. */
    private val partial = listOf("Kt.Returns", "Kt.InI", "≠ 0", "Own'", "False")

    fun conjuncts(e: IrExpression): List<IrExpression> =
        if (e is IrWhen && e.origin == IrStatementOrigin.ANDAND) conjuncts(e.branches[0].condition) + conjuncts(e.branches[0].result) else listOf(e)

    /** `e` evaluates normally to [pos]. Partial operations inside are claimed to succeed, whatever the polarity. */
    private fun prop(e: IrExpression, pos: Boolean): String {
        if (e is IrConst && e.kind == IrConstKind.Boolean) return if (e.value == pos) "True" else "False"
        if (e is IrWhen) {
            val (c, a) = e.branches[0].condition to e.branches[0].result
            val b = e.branches.getOrNull(1)?.takeIf { it.condition.isTrue() }?.result
            if (e.origin == IrStatementOrigin.ANDAND) return if (pos) "(${prop(c, true)} ∧ ${prop(a, true)})" else "(${prop(c, false)} ∨ (${prop(c, true)} ∧ ${prop(a, false)}))"
            if (e.origin == IrStatementOrigin.OROR) return if (pos) "(${prop(c, true)} ∨ (${prop(c, false)} ∧ ${prop(b!!, true)}))" else "(${prop(c, false)} ∧ ${prop(b!!, false)})"
            return cases(e.branches, e) { prop(it, pos) }
        }
        if (e is IrContainerExpression) return block(e) { prop(it, pos) }
        if (e is IrTypeOperatorCall && (e.operator == IrTypeOperator.INSTANCEOF || e.operator == IrTypeOperator.NOT_INSTANCEOF)) {
            val yes = (e.operator == IrTypeOperator.INSTANCEOF) == pos
            return term(e.argument) { "${instance(e, it.s)} = $yes" }
        }
        if (e is IrCall) {
            if (e.fq() == "kotlin.Boolean.not") return prop(e.arguments[0]!!, !pos)
            if (e.fq() == OLD) { val outside = before; before = true; try { return prop(e.arguments[0]!!, pos) } finally { before = outside } }
            comparison(e)?.let { (op, a, b) -> return numTerm(a) { x -> numTerm(b) { y -> "$x ${if (pos) op else negated.getValue(op)} $y" } } }
            range(e)?.let { return numTerm(it.low) { a -> numTerm(it.high) { b -> numTerm(it.x) { x ->
                if (pos) "($a ≤ $x ∧ $x ${if (it.open) "<" else "≤"} $b)" else "($x < $a ∨ $x ${if (it.open) "≥" else ">"} $b)" } } } }
            if (e.fq() == IR + "EQEQ") {
                val a = e.arguments[0]!!; val b = e.arguments[1]!!; val eq = if (pos) "=" else "≠"
                if (a.isNull() || b.isNull()) return (if (a.isNull()) b else a).let { x -> term(x) { if (it is Raw && it.type.isNullable()) "${it.s} $eq none" else if (pos) "False" else "True" } }
                val nullable = a.type.isNullable() || b.type.isNullable()
                if (!nullable && a.type.isBoolean()) return "((${prop(a, true)} ∧ ${prop(b, pos)}) ∨ (${prop(a, false)} ∧ ${prop(b, !pos)}))"
                if (!nullable && numeric(a.type)) return numTerm(a) { x -> numTerm(b) { y -> "$x $eq $y" } }
                val t = if (nullable) a.type.makeNullable() else a.type
                return term(a) { x -> term(b) { y -> machine(x, t) { p -> machine(y, t) { q -> "$p $eq $q" } } } }
            }
        }
        return term(e) { "${it.s} = $pos" }
    }

    /** `when` and `if` in a clause: the first branch that applies decides. */
    private fun cases(branches: List<IrBranch>, at: IrElement, k: (IrExpression) -> String): String {
        val b = branches.firstOrNull() ?: fail(at, "a 'when' without a value in a contract clause")
        if (b.result.type.isNothing()) return "False" // no branch matched: the clause is undefined, so it counts as false
        if (b.condition.isTrue()) return k(b.result)
        return "((${prop(b.condition, true)} ∧ ${k(b.result)}) ∨ (${prop(b.condition, false)} ∧ ${cases(branches.drop(1), at, k)}))"
    }
    /** Values that `val`s inside a clause stand for, such as the subject of a `when`. */
    private val bound = HashMap<IrValueSymbol, T>()
    private fun block(e: IrContainerExpression, k: (IrExpression) -> String): String {
        fun go(rest: List<IrStatement>): String {
            val s = rest.first()
            if (rest.size == 1) return k(s as? IrExpression ?: fail(s, "a block without a value in a contract clause"))
            if (s !is IrVariable || s.isVar) fail(s, "only 'val' is allowed inside a contract clause")
            return term(s.initializer!!) { bound[s.symbol] = it; go(rest.drop(1)) }
        }
        return go(e.statements)
    }

    private fun bind(call: String, type: IrType, k: (T) -> String): String { val v = fresh("v"); return "Kt.Returns ($call) (fun $v => ${k(Raw(v, type))})" }

    /** A new object in a clause; the clause claims that its `init` check succeeds. */
    private fun made(c: IrClass, vs: List<String>, type: IrType, k: (T) -> String): String {
        val rest = k(Raw(constructed(c, vs), type))
        return if (core.requirements(c).isEmpty()) rest else "(${model.conName(c)}.Own'${vs.joinToString("") { " $it" }} ∧ $rest)"
    }

    private fun terms(es: List<IrExpression>, types: List<IrType>, k: (List<String>) -> String): String {
        fun go(i: Int, acc: List<String>): String = if (i == es.size) k(acc) else term(es[i]) { t -> machine(t, types[i]) { go(i + 1, acc + it) } }
        return go(0, emptyList())
    }

    private fun term(e: IrExpression, k: (T) -> String): String {
        literal(e)?.let { return k(Num(it)) }
        when (e) {
            is IrConst -> return k(Raw(raw(e, Out(), Env(), e.type), e.type))
            is IrGetValue -> return bound[e.symbol]?.let(k) ?: if (core.isMutable(e.type)) objectTerm(e, k) else k(Raw(nameOf(e.symbol, e), e.type))
            is IrWhen -> if (e.origin != IrStatementOrigin.ANDAND && e.origin != IrStatementOrigin.OROR) return cases(e.branches, e) { term(it, k) }
            is IrContainerExpression -> return block(e) { term(it, k) }
            is IrGetObjectValue, is IrGetEnumValue -> return k(Raw(raw(e, Out(), Env(), e.type), e.type))
            is IrTypeOperatorCall -> if (e.operator == IrTypeOperator.IMPLICIT_CAST) return term(e.argument) { t ->
                if (e.argument.type.isNullable() && !e.typeOperand.isNullable() && !loopHead) bind("Kt.nn \"\" ${t.s}", e.argument.type.nonNull(), k) else k(t) }
            is IrConstructorCall -> {
                val c = e.symbol.owner.parentAsClass; if (c !in core.classes) fail(e, "constructing ${c.kotlinFqName} in a clause")
                val ps = e.symbol.owner.parameters
                return terms(ps.indices.map { argument(e, it) }, ps.map { it.type }) { vs ->
                    if (!core.isPlain(c)) made(c, vs, e.type, k) else {
                        if (c in beginning) fail(e, "creating a ${c.name} creates another ${c.name}, without end")
                        for ((p, v) in ps.zip(vs)) bound[p.symbol] = Raw(v, p.type)
                        fun go(i: Int, values: Map<String, String>): String {
                            if (i == core.properties(c).size) { beginning.remove(c); return made(c, values.values.toList(), e.type, k) }
                            val p = core.properties(c)[i]; val t = p.backingField!!.type; beginning[c] = LinkedHashMap(values)
                            return term(p.backingField!!.initializer!!.expression) { v -> machine(v, t) { go(i + 1, values + (p.name.asString() to it)) } }
                        }
                        go(0, emptyMap())
                    }
                }
            }
            is IrCall -> {
                val f = e.symbol.owner; val op = f.name.asString(); val fq = e.fq()
                if (fq == OLD) { // only the argument is old, not what is done with it
                    val outside = before; before = true
                    return term(e.arguments[0]!!) { t -> before = outside; k(t).also { before = true } }.also { before = outside }
                }
                if (fq == NOT_NULL) return term(e.arguments[0]!!) { t -> bind("Kt.nn \"\" ${t.s}", e.type, k) }
                if (fq.startsWith("kotlin.Int.") || fq.startsWith("kotlin.Long.") || fq == "kotlin.Number.toLong") {
                    arith[op]?.let { o -> return numTerm(e.arguments[0]!!) { x -> numTerm(e.arguments[1]!!) { y -> k(Num("($x $o $y)")) } } }
                    when (op) {
                        "div", "rem" -> return numTerm(e.arguments[0]!!) { x -> numTerm(e.arguments[1]!!) { y -> "($y ≠ 0 ∧ ${k(Num("(Int.t${if (op == "div") "div" else "mod"} ${paren(x)} ${paren(y)})"))})" } }
                        "unaryMinus" -> return numTerm(e.arguments[0]!!) { k(Num("(-$it)")) }
                        "toLong" -> return numTerm(e.arguments[0]!!) { k(Num(it)) }
                        "toInt" -> return numTerm(e.arguments[0]!!) { "(Kt.InI32 ${paren(it)} ∧ ${k(Num(it))})" }
                    }
                }
                val prop = f.correspondingPropertySymbol?.owner
                if (prop != null && f !in core.functions && f.parent in core.classes) {
                    val c = f.parentAsClass; val r = core.root(c); val fld = lid(prop.name.asString())
                    if (isOwnValue(e.arguments[0]!!)) return k(Raw(ownField(prop.name.asString()), prop.getter!!.returnType))
                    return term(e.arguments[0]!!) { o -> present(o) { x ->
                        if (r == null) k(Raw("${x.s}.$fld", prop.getter!!.returnType))
                        else bind("${model.name(r)}.as${lid(c.name.asString())} \"\" ${x.s}", e.type) { v -> k(Raw("${v.s}.$fld", prop.getter!!.returnType)) }
                    } }
                }
                if (op == "copy" && f.parent in core.classes && f.origin == IrDeclarationOrigin.GENERATED_DATA_CLASS_MEMBER) {
                    val c = f.parentAsClass; val fields = core.fields(c)
                    return term(e.arguments[0]!!) { x ->
                        fun go(old: String, i: Int, acc: List<String>): String = if (i == fields.size) made(c, acc, e.type, k) else {
                            val (n, t) = fields[i]; val new = e.arguments[i + 1]
                            if (new == null) go(old, i + 1, acc + "$old.${lid(n)}") else term(new) { v -> machine(v, t) { go(old, i + 1, acc + it) } }
                        }
                        val r = core.root(c)
                        if (r == null) go(x.s, 0, emptyList()) else bind("${model.name(r)}.as${lid(c.name.asString())} \"\" ${x.s}", e.type) { go(it.s, 0, emptyList()) }
                    }
                }
                if (e.isInvoke()) {
                    val ts = core.functionParts(e.arguments[0]!!.type, e)
                    return term(e.arguments[0]!!) { g -> present(g) { h -> terms(e.arguments.drop(1).map { it!! }, ts.dropLast(1)) { vs -> bind(apply(listOf(h.s) + vs), ts.last(), k) } } }
                }
                core.lambdas[f]?.let { l -> return terms((0 until l.captured).map { e.arguments[it]!! }, f.parameters.take(l.captured).map { it.type }) { vs -> bind(model.callName(f) + vs.joinToString("") { " $it" }, e.type, k) } }
                if (f in core.functions) return terms(f.parameters.indices.map { argument(e, it) }, f.parameters.map { it.type }) { vs -> bind(model.name(f) + vs.joinToString("") { " $it" }, f.returnType, k) }
            }
            else -> {}
        }
        if (e is IrCall && e.fq() == "kotlin.Boolean.not") return term(e.arguments[0]!!) { t -> present(t) { k(Raw("(!${it.s})", e.type)) } }
        // A condition as a value, for example as an argument: one case for each answer.
        if (e is IrWhen || e is IrTypeOperatorCall && (e.operator == IrTypeOperator.INSTANCEOF || e.operator == IrTypeOperator.NOT_INSTANCEOF) ||
            range(e) != null || e is IrCall && (e.fq() == IR + "EQEQ" || comparison(e) != null)) {
            val yes = prop(e, true)
            // Nothing in it can fail, so it is either true or false, and the claim does not have to be written twice.
            if (partial.none { it in yes }) return k(Raw("(decide $yes)".let { if (yes.startsWith("(")) it else "(decide ($yes))" }, e.type))
            return "(($yes ∧ ${k(Raw("true", e.type))}) ∨ (${prop(e, false)} ∧ ${k(Raw("false", e.type))}))"
        }
        fail(e, "this expression is not supported in a contract clause")
    }

    private fun measure(e: IrExpression): String {
        if (e is IrTypeOperatorCall && e.operator == IrTypeOperator.IMPLICIT_CAST) return measure(e.argument)
        if (numeric(e.type)) {
            var r = ""; val claim = term(e) { r = "${paren(num(it, e))}.toNat"; "" }
            // A measure is a number, and what a call returns is only known inside of a claim. That a divisor is not 0 doesn't matter here: nobody calculates the measure.
            if ("Returns" in claim) fail(e, "a decreases measure cannot call functions or use '!!'; keep the number in a variable, and say in an invariant or 'requires' what it stands for")
            return r
        }
        if (e is IrGetValue && e.type.nonNull().classOrNull?.owner in core.classes) return if (!core.isMutable(e.type)) "(sizeOf ${nameOf(e.symbol, e)})" else {
            if (placeOf(e).path.isNotEmpty()) fail(e, "this object is a part of another one; use the whole object as measure")
            "(sizeOf ${objectName(placeOf(e).root)})"
        }
        fail(e, "a decreases measure is an Int, a Long, or a value of a core type")
    }

    // ---------------------------------------------------------------- contract and obligation

    class Contract(val name: String, val text: String, val recursive: Boolean, val callees: List<String>, val check: String, val auto: String, val args: String, val fn: IrFunction, val file: IrFile, val cex: String, val renamed: Map<String, String>)

    /** Facts that hold for every value of the parameter types, because their constructors check them. */
    private fun givenByTypes() = params.mapNotNull { p -> model.invariant(p.type)?.let { "Kt.At ${loc(p.at, "value of type ${p.type.render()}")} ($it ${p.lean})" } }

    /** Claims that follow from which assignments there are. They are proved, but a search for counterexamples would only waste time on them, and cannot compare every type. */
    private val structural = HashSet<String>()

    private fun ensures(outcome: String): List<String> {
        val resultName = if (changed.isEmpty()) outcome else "$outcome.result"
        val ofResult = model.invariant(fn.returnType)?.takeIf { fn !is IrConstructor }?.let { "Kt.At ${loc(fn, "init check of the result")} ($it $resultName)" }
        // Objects come back with their class invariant, and nothing has changed in them that the code never touches.
        val lent = changed.flatMap { p ->
            val now = "$outcome.${outName(p)}"; val i = fn.parameters.indexOf(p.at)
            listOfNotNull(model.invariant(p.type)?.let { "Kt.At ${loc(p.at, "init check of ${p.name} at the end")} ($it $now)" }, unchanged(p.type, effects!!.of(fn, i), p.lean, now)?.let { "Kt.At ${loc(p.at, "unchanged parts of ${p.name}")} $it" }?.also { structural += it })
        }
        val atEnd = { r: Root -> changed.firstOrNull { (it.at as IrValueParameter).symbol == r.key }?.let { "$outcome.${outName(it)}" } ?: atStart(r) }
        return listOfNotNull(ofResult) + lent + clauses.filter { it.fq() == DSL + "ensures" }.flatMap { c ->
            val l = c.lambda()
            l.parameters.singleOrNull()?.let { p ->
                if (p.type != fn.returnType) fail(c, "ensures talks about ${p.type.render()}, but $label returns ${fn.returnType.render()}")
                if (core.isMutable(p.type)) bound[p.symbol] = Raw(resultName, p.type) else names[p.symbol] = if (unit) "()" else resultName
            }
            conjuncts(l.single()).map { "Kt.At ${loc(it, "ensures of $label")} (${with(atEnd) { prop(it, true) }})" }
        }
    }

    fun contract(known: Known): Contract {
        if (fn is IrConstructor) return finish(givenByTypes(), listOf("Kt.At ${loc(core.requirements(fn.parentAsClass).first(), "init check of ${fn.parentAsClass.name}")} (result = true ↔ ${model.conName(fn.parentAsClass)}.Own'$args)"), null, known)
        val req = clauses.filter { it.fq() == DSL + "requires" }.flatMap { conjuncts(it.lambda().single()) }.map { "Kt.At ${loc(it, "requires of $label")} (${prop(it, true)})" }
        val ens = ensures("result") + transparent()
        val m = clauses.singleOrNull { it.fq() == DSL + "decreases" }?.let { measure(it.lambda().single()) }
        if (recursive && m == null) fail(fn, "recursive core function ${fn.name} needs a 'decreases { }' measure")
        return finish(givenByTypes() + req, ens, m, known, req.size)
    }

    /** A function that is one expression and has no `ensures` tells its callers what it computes. This is proved like any other contract. */
    private fun transparent(): List<String> {
        if (recursive || changed.isNotEmpty() || clauses.any { it.fq() == DSL + "ensures" }) return emptyList()
        val body = (statements.drop(clauses.size).singleOrNull() as? IrReturn)?.value ?: return emptyList()
        val claim = try {
            val t = fn.returnType
            when {
                t.isUnit() -> return emptyList()
                t.isBoolean() -> "((result = true ∧ ${prop(body, true)}) ∨ (result = false ∧ ${prop(body, false)}))"
                numeric(t) && !t.isNullable() -> numTerm(body) { "result.toInt = $it" }
                else -> term(body) { v -> machine(v, t) { "result = $it" } }
            }
        } catch (_: Unsupported) { return emptyList() }
        return listOf("Kt.At ${loc(body, "value of $label")} ($claim)").takeIf { claim.length < 4000 } ?: emptyList()
    }

    private fun finish(req: List<String>, ens: List<String>, m: String?, known: Known, requires: Int = 0): Contract {
        val vs = params.map { it.lean }
        val callees = known.all.map { model.callName(it) }
        val facts = known.mentioned.map { g -> known.all.indexOf(g).let { i -> val ps = (0 until (core.lambdas[g]?.captured ?: g.parameters.size)).map { "a$it" }
            "  have k$i := ${if (ps.isEmpty()) "" else "fun ${ps.joinToString(" ")} => "}(Kt.triple_iff _ _ _).mp (c$i${ps.joinToString("") { " $it" }})\n" } }
        val all = if (params.isEmpty()) "" else "∀$binders, "
        val primed = vs.map { it.trim('«', '»') + "'" }
        fun prime(s: String) = vs.zip(primed).fold(s) { acc, (v, p) -> acc.replace(Regex("(?<![A-Za-z0-9_.«])${Regex.escape(v)}(?![A-Za-z0-9_'»])")) { p } }
        val ih = if (recursive) "\n  (∀${params.zip(primed).joinToString("") { (p, n) -> " ($n : ${ty(p.type, p.at)})" }}, ${prime(m!!)} < $m →\n    ⦃ $fname.Req ${primed.joinToString(" ")} ⦄ $fname ${primed.joinToString(" ")} ⦃ fun r => $fname.Ens ${primed.joinToString(" ")} r ∧ $fname ${primed.joinToString(" ")} = pure r ⦄) →" else ""
        val text = buildString {
            appendLine("abbrev $fname.Req$binders : Prop := ${req.ifEmpty { listOf("True") }.joinToString("\n  ∧ ")}")
            appendLine("abbrev $fname.Ens$binders (result : $result) : Prop := ${ens.ifEmpty { listOf("True") }.joinToString("\n  ∧ ")}")
            appendLine("/-- What callers may assume. -/")
            appendLine("abbrev $fname.Contract : Prop := $all⦃ $fname.Req$args ⦄ $fname$args ⦃ fun r => $fname.Ens$args r ∧ $fname$args = pure r ⦄")
            appendLine("/-- What has to be proved: callees by contract, recursive calls by the induction hypothesis. -/")
            appendLine("abbrev $fname.Obligation : Prop := ${callees.joinToString("") { "$it.Contract → " }}$all$ih")
            appendLine("  ⦃ $fname.Req$args ⦄ $fname$args ⦃ $fname.Ens$args ⦄")
            if (lifted != null) append(creation(req.takeLast(requires)))
        }
        val cs = callees.indices.joinToString("") { " c$it" }
        val proofArgs = callees.joinToString("") { " $it.verified" }
        val check = if (!recursive) "theorem $fname.verified : $fname.Contract := ${if (vs.isEmpty()) "" else "fun${args} => "}Kt.strengthen ($fname.proof$proofArgs$args)"
        else {
            val tuple = params.joinToString(" × ") { ty(it.type, it.at) }
            fun proj(i: Int) = if (vs.size == 1) "p" else if (i == vs.lastIndex) "p" + ".2".repeat(i) else "p" + ".2".repeat(i) + ".1"
            val ps = vs.indices.joinToString("") { " ${proj(it)}" }
            val mOf = vs.foldIndexed(m!!) { i, acc, v -> acc.replace(Regex("(?<![A-Za-z0-9_.«])${Regex.escape(v)}(?![A-Za-z0-9_'»])")) { proj(i) } }
            "theorem $fname.verified : $fname.Contract := fun$args =>\n  (measure (fun p : $tuple => $mOf)).wf.induction\n    (C := fun p => ⦃ $fname.Req$ps ⦄ $fname$ps ⦃ fun r => $fname.Ens$ps r ∧ $fname$ps = pure r ⦄)\n    (${vs.joinToString(", ")}) fun p ih => Kt.strengthen ($fname.proof$proofArgs$ps fun ${primed.joinToString(" ")} h => ih (${primed.joinToString(", ")}) h)"
        }
        // `grind` unfolds recursive functions without end. What `kt_compute` cannot prove about them is mostly wrong, so there is only a short second attempt.
        val endless = known.computed.any { g -> core.callsIn(g).any { it.symbol == g.symbol } }
        fun short(budget: Int) = if (endless) "$budget " else ""
        val auto = "theorem $fname.proof : $fname.Obligation := by\n" + (cs + args).let { if (it.isEmpty()) "  unfold $fname.Obligation\n" else "  intro$it${if (recursive) " ih" else ""}\n" } +
            callees.indices.joinToString("") { "  unfold ${callees[it]}.Contract at c$it\n" } +
            "  unfold $fname\n" + listOf(known.all.indices.map { "c$it" } + if (recursive) listOf("ih") else emptyList()).first().joinToString(", ").let { specs ->
                // The general contracts have done their work after the first step, and slow down the search a lot.
                "  vcgen [$specs]\n" + (if (recursive && (req + ens).none { fname in it }) "  all_goals clear ih\n" else "") + "  all_goals kt_enums\n  kt_goals (simp only [Kt.not_some] at *)\n" + (if (known.computed.isEmpty()) "" else "  kt_goals (\n${facts.joinToString("") { "  $it" }}${if (cs.isEmpty()) "" else "    clear$cs\n"}" +
                    "    kt_compute [${known.computed.joinToString(", ") { model.name(it) }}] [${known.mentioned.joinToString(", ") { g -> "k${known.all.indexOf(g)}" }}] [${model.lateInvariantNames(fn).joinToString(", ")}])\n") + (if (callees.isEmpty()) "" else "  kt_goals ${short(20)}(\n    clear$cs\n    grind)\n") + "  kt_goals ${short(20)}grind\n  kt_goals ${short(20)}kt_nonlinear\n"
            } +
            (if (facts.isEmpty()) "" else "  kt_goals ${short(20)}(\n${facts.joinToString("") { "  $it" }}    kt_try grind\n    kt_nonlinear)\n") +
            "  kt_report\n"
        // Nothing can invent a function, so there is no search for a counterexample.
        val cex = if (params.any { core.hasFunctions(it.type) } || fn !is IrConstructor && core.hasFunctions(fn.returnType)) "" else {
            val tuple = params.joinToString(" × ") { ty(it.type, it.at) }.ifEmpty { "Unit" }; val pat = vs.joinToString(", ").ifEmpty { "_" }
            val after = if (changed.isEmpty()) "" else " fun r => s!\"${listOfNotNull("returns {repr r.result}".takeIf { !unit }, "afterwards " + changed.joinToString(", ") { "${it.name} = {repr r.${outName(it)}}" }).joinToString(", ")}\""
            val claim = if (structural.isEmpty()) "$fname.Ens$args r" else ens.filter { it !in structural }.ifEmpty { listOf("True") }.joinToString(" ∧ ")
            """
            |#eval Kt.search "$fname" constants fun (($pat) : $tuple) =>
            |  if decide ($fname.Req$args) && !decide (Kt.Returns ($fname$args) (fun ${if (structural.isEmpty()) "r" else "(result : $result)"} => $claim)) then
            |    some s!"${vs.zip(params).joinToString(", ") { (v, p) -> "${p.name} = {repr $v}" }}⟧⟦{Kt.outcome ($fname$args)$after}"
            |  else none
            """.trimMargin()
        }
        val renamed = names.entries.filter { (s, n) -> n != s.owner.name.asString() && ((s.owner as? IrValueParameter)?.parent as? IrConstructor).let { it == null || it == fn } && !s.owner.name.isSpecial && "tmp" !in s.owner.name.asString() }.associate { (s, n) -> n to s.owner.name.asString() }
        return Contract(fname, text, recursive, callees, if (lifted == null) check else check + created(requires), auto, args, fn, file, cex, renamed)
    }
}

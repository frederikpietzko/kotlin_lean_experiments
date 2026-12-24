package korrekt.plugin

import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.IrStatement
import org.jetbrains.kotlin.ir.declarations.*
import org.jetbrains.kotlin.ir.expressions.*
import org.jetbrains.kotlin.ir.symbols.IrValueSymbol
import org.jetbrains.kotlin.ir.types.*
import org.jetbrains.kotlin.ir.util.isNullable
import org.jetbrains.kotlin.ir.util.*
import org.jetbrains.kotlin.ir.visitors.IrVisitorVoid
import org.jetbrains.kotlin.ir.visitors.acceptChildrenVoid
import org.jetbrains.kotlin.ir.visitors.acceptVoid

class Out(val indent: String = "") {
    val lines = mutableListOf<String>()
    fun line(s: String) { lines += indent + s }
    fun child() = Out("$indent  ")
    fun add(o: Out) { lines += o.lines }
}

/** What earlier `when`/`if` branches established about immutable values. */
data class Env(val views: Map<IrValueSymbol, Pair<IrClass, Map<String, String>>> = emptyMap(), val some: Map<IrValueSymbol, String> = emptyMap())

private val arith = mapOf("plus" to "+", "minus" to "-", "times" to "*")
private val compare = mapOf("less" to "<", "lessOrEqual" to "≤", "greater" to ">", "greaterOrEqual" to "≥")
private val negated = mapOf("<" to "≥", "≤" to ">", ">" to "≤", "≥" to "<", "=" to "≠", "≠" to "=")
private const val IR = "kotlin.internal.ir."

/** Translates one function, or the `init` checks of a class if [fn] is its constructor. */
class FunctionTranslator(val core: Core, val file: IrFile, val fn: IrFunction) {
    private val names = HashMap<IrValueSymbol, String>()
    private val alias = HashMap<IrValueSymbol, IrValueSymbol>()
    private val used = HashSet<String>()
    /** Names bound by patterns: never reassigned, so a `val` that only renames one can share it. */
    private val stable = HashSet<String>()
    /** Class invariants of the `var`s in scope. */
    private val mutable = mutableListOf<String>()
    private var lastTemp = ""
    private var exprDepth = 0
    /** Inside a loop that contains `return`: the variable that carries the result out of it. */
    private var loopResult: String? = null
    val fname = core.name(fn)

    private fun fresh(base: String): String {
        val b = lid(base.trim('<', '>')); if (!isReserved(b, core) && used.add(b)) return b
        val stem = b.trim('«', '»'); var i = 1
        while (!used.add("${stem}_$i")) i++
        return "${stem}_$i"
    }
    private fun loc(e: IrElement, what: String) = "\"" + core.loc(e, file, what) + "\""
    private fun canon(s: IrValueSymbol): IrValueSymbol = alias[s]?.let { canon(it) } ?: s
    private fun nameOf(s: IrValueSymbol, at: IrElement) = names[canon(s)] ?: fail(at, "reference to ${s.owner.name} outside its scope")
    private fun immutable(s: IrValueSymbol) = (s.owner as? IrVariable)?.isVar != true
    private fun ty(t: IrType, at: IrElement) = core.type(t, at)

    val params: List<IrValueParameter> = fn.parameters.onEach {
        if (it.defaultValue != null && fn is IrSimpleFunction) default(it)
        names[it.symbol] = fresh(if (it.kind == IrParameterKind.ExtensionReceiver || it.kind == IrParameterKind.DispatchReceiver) "self" else it.name.asString())
    }
    val binders = params.joinToString("") { " (${names[it.symbol]} : ${ty(it.type, it)})" }
    val args = params.joinToString("") { " ${names[it.symbol]}" }
    val result = if (fn is IrConstructor) "Bool" else ty(fn.returnType, fn)
    private val statements = if (fn is IrConstructor) emptyList() else (fn.body as? IrBlockBody)?.statements ?: fail(fn, "no body")
    val clauses = statements.takeWhile { it.specCall() != null }.map { it.specCall()!! }
    init { fn.calls().firstOrNull { it.fq().startsWith(DSL) && it.fq() !in clauseNames }?.let { fail(it, "unknown contract clause ${it.fq()}") } }
    val recursive = fn.calls().any { it.symbol == fn.symbol }

    // ---------------------------------------------------------------- code

    fun definition(): String {
        if (fn.typeParameters.isNotEmpty()) fail(fn, "generic functions are not supported yet")
        if (fn is IrSimpleFunction && fn.isSuspend) fail(fn, "suspend functions are outside the core subset")
        val out = Out("  ")
        var env = Env()
        if (fn is IrConstructor) {
            for (c in core.requirements(fn.parentAsClass)) out.line("if ¬ (${cond(c, out, env)}) then return false")
            out.line("return true")
        }
        for (s in statements.drop(clauses.size)) env = stmt(s, out, env)
        if (out.lines.isEmpty()) out.line("pure ()")
        return "def $fname$binders : Kt.K $result := do\n" + out.lines.joinToString("\n") + (if (recursive) "\npartial_fixpoint" else "") + "\n"
    }

    /** The `init` checks as a proposition over the fields. The proof of `valid'` shows that it is exactly what the compiled check computes. */
    fun ownInvariant(): String {
        val c = core.conName(fn.parentAsClass)
        val claims = core.requirements(fn.parentAsClass).flatMap { conjuncts(it) }.map { prop(it, true) }
        return "@[simp, kt_unfold, grind =] def $c.Own'$binders : Prop := ${claims.joinToString(" ∧ ")}\ninstance$binders : Decidable ($c.Own'$args) := by unfold $c.Own'; infer_instance\n"
    }

    /** Emits the check that constructing [c] from [values] performs. */
    private fun construct(c: IrClass, values: List<String>, at: IrElement, out: Out) {
        if (core.requirements(c).isNotEmpty()) out.line("Kt.req ${loc(at, "init check of ${c.name}")} (${core.conName(c)}.Own'${values.joinToString("") { " $it" }})")
    }
    private fun constructed(c: IrClass, values: List<String>) = if (values.isEmpty()) core.con(c) else "(${core.con(c)} ${values.joinToString(" ")})"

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
                if (init is IrGetValue && !s.isVar && immutable(init.symbol) && init.type == s.type) { alias[s.symbol] = init.symbol; return env }
                val v = expr(init, out, env, s.type)
                if (!s.isVar && v in stable) { names[s.symbol] = v; return env }
                val n = fresh(s.name.asString().replace("tmp\\d+_".toRegex(), ""))
                names[s.symbol] = n
                if (s.isVar) core.invariant(s.type)?.let { mutable += "Kt.At ${loc(s, "init check of ${s.name}")} ($it $n)" }
                if (s.isVar) out.line("let mut $n : ${ty(s.type, s)} := $v") else if (!rename(out, v, "let $n ←")) out.line("let $n : ${ty(s.type, s)} := $v")
            }
            is IrSetValue -> {
                if (exprDepth > 0) fail(s, "assignment inside an expression is outside the core subset")
                val v = expr(s.value, out, env, s.symbol.owner.type)
                if (!rename(out, v, "${nameOf(s.symbol, s)} ←")) out.line("${nameOf(s.symbol, s)} := $v")
            }
            is IrReturn -> {
                if (s.returnTargetSymbol != fn.symbol) fail(s, "return from a lambda is outside the core subset")
                returning(s.value, out, env)
            }
            is IrWhen -> {
                // `if (x == null) return ...` narrows x for the rest of the block.
                val b = s.branches.singleOrNull()
                val m = b?.let { test(it.condition) }
                if (b != null && m != null && diverges(b.result) && (m.isNull || m.notIs != null)) {
                    val scratch = out.child(); stmt(b.result, scratch, env)
                    if (m.isNull) {
                        val n = fresh(nameOf(m.symbol, s).trim('«', '»') + "_v")
                        out.line("let some $n := ${nameOf(m.symbol, s)}"); out.line("  |" + scratch.lines.joinToString("\n").trimStart().prependIndent(" ").let { " " + it.trimStart() })
                        return env.copy(some = env.some + (canon(m.symbol) to n))
                    }
                    val (pat, view) = pattern(m.notIs!!, nameOf(m.symbol, s))
                    out.line("let $pat := ${nameOf(m.symbol, s)}"); out.line("  | " + scratch.lines.joinToString("\n").trimStart())
                    return env.copy(views = env.views + (canon(m.symbol) to (m.notIs to view)))
                }
                branches(s.branches, out, out, env) { e, o, en -> body(e, o, en) }
            }
            is IrWhileLoop -> loop(s, out, env)
            is IrDoWhileLoop -> fail(s, "do-while loops are not supported yet")
            is IrBreak -> out.line("break")
            is IrContinue -> out.line("continue")
            is IrThrow -> out.line("Kt.unreachable ${loc(s, "throw")}")
            is IrTypeOperatorCall -> if (s.operator == IrTypeOperator.IMPLICIT_COERCION_TO_UNIT) return stmt(s.argument, out, env) else expr(s, out, env, s.type)
            is IrContainerExpression -> {
                if (s.origin == IrStatementOrigin.FOR_LOOP) { forLoop(s, out, env); return env }
                var en = env
                for (x in s.statements) en = stmt(x, out, en)
                return if (s.origin == null) env else en
            }
            is IrCall -> {
                if (s.specCall() != null) fail(s, "contract clauses must come first in the function or loop body")
                when {
                    s.type.isNothing() && s.symbol.owner !in core.functions -> out.line(impossible(s, s.symbol.owner.name.asString(), out))
                    s.fq() == "kotlin.require" || s.fq() == "kotlin.check" -> out.line("Kt.req ${loc(s, s.symbol.owner.name.asString())} (${cond(s.arguments[0]!!, out, env)})")
                    else -> { val v = expr(s, out, env, s.type); if (v == lastTemp) rename(out, v, "let _ ←") }
                }
            }
            is IrGetValue, is IrConst, is IrGetObjectValue -> {}
            is IrExpression -> expr(s, out, env, s.type)
            else -> fail(s, "${s::class.simpleName} is outside the core subset")
        }
        return env
    }

    private fun rename(out: Out, v: String, head: String): Boolean {
        if (v != lastTemp || v.isEmpty()) return false
        val i = out.lines.indexOfLast { it.startsWith("${out.indent}let $v ←") }
        if (i < 0) return false
        if (head.endsWith("(←") && i != out.lines.lastIndex) return false
        out.lines[i] = out.lines[i].replaceFirst("let $v ←", head); used.remove(v); lastTemp = ""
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
                val v = expr(e, out, env, fn.returnType)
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
            if (!immutable(v.symbol) || core.root(k) == null || v.type.isNullable()) return null
            return if (c.operator == IrTypeOperator.INSTANCEOF) Test(v.symbol, isA = k) else Test(v.symbol, notIs = k)
        }
        if (c is IrCall && c.fq() == IR + "EQEQ") {
            val (a, b) = c.arguments.map { it!! }
            val v = (if (b.isNull()) a else if (a.isNull()) b else null) as? IrGetValue
            if (v != null && immutable(v.symbol) && v.type.isNullable()) return Test(v.symbol, isNull = true)
            if (a is IrGetValue && b is IrGetObjectValue && immutable(a.symbol) && !a.type.isNullable() && core.root(b.symbol.owner) != null) return Test(a.symbol, isA = b.symbol.owner)
        }
        if (c is IrCall && c.fq() == "kotlin.Boolean.not") return test(c.arguments[0]!!)?.let { Test(it.symbol, it.notIs, it.isA, it.notNull, it.isNull) }
        return null
    }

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
        val c = cond(b.condition, pre, env)
        out.line("if $c then"); val t = out.child(); leaf(b.result, t, env); out.add(t)
        enumSubject = enumTest(b.condition)
        if (rest.isNotEmpty()) { out.line("else"); val e = out.child(); branches(rest, e, e, env, leaf); out.add(e) }
    }

    /** The enum value that the last condition compared: when all entries are excluded, the compiler's `else` is unreachable. */
    private var enumSubject: IrGetValue? = null
    private fun enumTest(c: IrExpression): IrGetValue? = c.calls().firstOrNull { it.fq() == IR + "EQEQ" && it.arguments[1] is IrGetEnumValue }?.arguments?.get(0) as? IrGetValue
    private fun impossible(at: IrExpression, what: String, out: Out): String {
        val s = enumSubject?.takeIf { it.type.classOrNull?.owner in core.classes && !it.type.isNullable() }
        if (what.contains("noWhenBranchMatched", ignoreCase = true) && s != null) out.line("Kt.known (${core.name(s.type.classOrNull!!.owner)}.all' ${nameOf(s, at)})")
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
            val scratch = Out(out.indent); val keep = HashSet(used)
            val l = cond(e.branches[0].condition, out, env)
            val r = cond(rhs, scratch, env)
            if (scratch.lines.isEmpty()) return "($l ${if (and) "∧" else "∨"} $r)"
            used.clear(); used += keep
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
        return "(${core.name(r)}.is${lid(k.name.asString())} $v)"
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
        if (a.isNull() || b.isNull()) return "${expr(if (a.isNull()) b else a, out, env, (if (a.isNull()) b else a).type)} = none"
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

    private fun coerce(v: String, from: IrType, to: IrType, e: IrExpression, out: Out, env: Env): String = when {
        from.isNullable() && !to.isNullable() && !from.isNullableNothing() ->
            (e as? IrGetValue)?.let { env.some[canon(it.symbol)] } ?: effect(out, "Kt.nn ${loc(e, "null check")} $v")
        !from.isNullable() && to.isNullable() && !from.isNothing() && !to.isAny() && !to.isNullableAny() -> "(some $v)"
        else -> v
    }

    private fun expr(e: IrExpression, out: Out, env: Env, expected: IrType): String {
        exprDepth++
        try { return coerce(raw(e, out, env, expected), typeOf(e, expected), expected, e, out, env) } finally { exprDepth-- }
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
            is IrGetValue -> nameOf(e.symbol, e)
            is IrGetObjectValue -> core.root(e.symbol.owner)?.let { "${core.name(it)}.${lid(e.symbol.owner.name.asString())}" } ?: if (e.type.isUnit()) "()" else fail(e, "object ${e.symbol.owner.name} is not a core value")
            is IrGetEnumValue -> { ty(e.type, e); "${core.name(e.symbol.owner.parentAsClass)}.${lid(e.symbol.owner.name.asString())}" }
            is IrConstructorCall -> {
                val k = e.symbol.owner.parentAsClass
                if (k !in core.classes) fail(e, "constructing ${k.kotlinFqName} is outside the core subset")
                val ps = e.symbol.owner.parameters
                val vs = ps.indices.map { i -> expr(argument(e, i), out, env, ps[i].type) }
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
                val scratch = Out(out.indent); val keep = HashSet(used)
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
        if (prop != null && f == prop.getter && f !in core.functions) {
            val recv = a(0); val k = f.parentAsClass
            if (k !in core.classes) fail(e, "property ${prop.name} of ${k.kotlinFqName} is outside the core subset")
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
        if (f in core.functions) {
            val vs = f.parameters.indices.map { i -> expr(argument(e, i), out, env, f.parameters[i].type) }
            return effect(out, core.name(f) + vs.joinToString("") { " $it" })
        }
        fail(e, "call to $fq, which is not a core function")
    }
    /** In `init` blocks a property of `this` is the constructor parameter it was just set from. */
    private fun isOwnValue(e: IrExpression) = fn is IrConstructor && e is IrGetValue && e.symbol == fn.parentAsClass.thisReceiver?.symbol
    private fun ownField(name: String) = names.getValue(params.first { it.name.asString() == name }.symbol)

    /** How to read the fields of [recv], which has the static type [k] here. */
    private fun fieldsOf(recv: IrExpression, k: IrClass, at: IrExpression, out: Out, env: Env): (String) -> String {
        if (isOwnValue(recv)) return { ownField(it) }
        val r = core.root(k) ?: return expr(recv, out, env, recv.type.nonNull()).let { x -> { "$x.${lid(it)}" } }
        val value = generateSequence(recv) { (it as? IrTypeOperatorCall)?.takeIf { t -> t.operator == IrTypeOperator.IMPLICIT_CAST }?.argument }.last()
        (value as? IrGetValue)?.let { env.views[canon(it.symbol)] }?.takeIf { it.first == k }?.let { view -> return { view.second.getValue(it) } }
        val v = effect(out, "${core.name(r)}.as${lid(k.name.asString())} ${loc(at, "smart cast")} ${expr(recv, out, env, recv.type.nonNull())}")
        lastTemp = ""
        return { "$v.${lid(it)}" }
    }
    private fun paren(s: String) = if (s.contains(' ') && !s.startsWith("(") || s.contains(".toInt") && !s.startsWith("(")) "($s)" else s

    // ---------------------------------------------------------------- loops

    private fun loop(l: IrWhileLoop, out: Out, env: Env) = withReturns(l, out) {
        val stmts = (l.body as? IrContainerExpression)?.statements ?: listOfNotNull(l.body)
        val spec = stmts.takeWhile { it.specCall() != null }.map { it.specCall()!! }
        val pre = out.child()
        val c = cond(l.condition, pre, env)
        val b = out.child(); var en = env
        scope { for (s in stmts.drop(spec.size)) en = stmt(s, b, en) }
        loopHeader(l, if (pre.lines.isEmpty()) "while $c" else "repeat", spec, !breaks(l), out, null)
        if (pre.lines.isEmpty()) out.line("do") else { out.add(pre); out.line("  if ¬ ($c) then break") }
        if (b.lines.isEmpty()) b.line("pure ()")
        out.add(b)
    }

    private fun contains(l: IrLoop, p: (IrElement) -> Boolean): Boolean { var j = false
        l.body?.acceptVoid(object : IrVisitorVoid() { override fun visitElement(element: IrElement) { if (p(element)) j = true; element.acceptChildrenVoid(this) } }); return j }
    private fun breaks(l: IrLoop) = contains(l) { it is IrBreak && it.loop == l }

    /** Runs [body] with `return` turned into "store the result and break", and hands the result on after the loop. */
    private fun withReturns(l: IrLoop, out: Out, body: () -> Unit) {
        val outer = loopResult
        if (!contains(l) { it is IrReturn && it.returnTargetSymbol == fn.symbol }) { loopResult = null; body(); loopResult = outer; return }
        val r = fresh("ret"); loopResult = r
        out.line("let mut $r : Option $result := none"); body(); loopResult = outer
        val v = fresh("ret_v"); out.line("if let some $v := $r then"); out.line(if (outer != null) "  $outer := some $v" else "  return $v"); if (outer != null) out.line("  break")
    }

    private fun loopHeader(l: IrLoop, head: String, spec: List<IrCall>, exitFact: Boolean, out: Out, extra: Pair<String, String>?, auto: List<String> = emptyList()) {
        val invs = spec.filter { it.fq() == DSL + "invariant" }.flatMap { conjuncts(it.lambda().single()) }
            .map { "Kt.At ${loc(it, "invariant")} (${prop(it, true)})" }
        val measure = spec.singleOrNull { it.fq() == DSL + "decreases" }?.let { measure(it.lambda().single()) }
            ?: extra?.first ?: fail(l, "every loop in the core needs a 'decreases { }' measure")
        val left = loopResult?.let { "done = true → $it = none" } ?: "done = true"
        val exit = if (exitFact) listOf("($left → ${extra?.second ?: prop(l.condition, false)})") else emptyList()
        val returned = loopResult?.let { r ->
            val v = fresh("r"); listOf("($r = none ∨ done = true)") + ensures(v).map { "(∀ $v, $r = some $v → $it)" }
        } ?: emptyList()
        out.line(head)
        out.line("  invariant done => " + (auto + mutable + invs + returned + exit).ifEmpty { listOf("True") }.joinToString("\n${out.indent}    ∧ "))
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
        if (l.body!!.let { b -> var c = false; b.acceptVoid(object : IrVisitorVoid() { override fun visitElement(element: IrElement) { if (element is IrContinue) c = true; element.acceptChildrenVoid(this) } }); c }) fail(l, "continue inside a for loop is not supported yet")
        val a = expr(range.arguments[0]!!, out, env, range.arguments[0]!!.type)
        val hi = fresh("${v.name}_end"); out.line("let $hi : Int32 := ${expr(range.arguments[1]!!, out, env, range.arguments[1]!!.type)}")
        val lo = fresh("${v.name}_start"); out.line("let $lo : Int32 := $a")
        val n = fresh(v.name.asString()); names[v.symbol] = n
        withReturns(l, out) {
        out.line("let mut $n : Int32 := $lo")
        val spec = inner.takeWhile { it.specCall() != null }.map { it.specCall()!! }
        val b = out.child(); var en = env
        scope { for (x in inner.drop(spec.size)) en = stmt(x, b, en) }
        b.line("$n ← Kt.chk32 ${loc(l, "loop counter")} ($n.toInt + 1)")
        loopHeader(l, "while $n.toInt < $hi.toInt", spec, !breaks(l), out, "($hi.toInt - $n.toInt).toNat" to "($n.toInt = max $lo.toInt $hi.toInt)", listOf("($lo.toInt ≤ $n.toInt ∧ $n.toInt ≤ max $lo.toInt $hi.toInt)"))
        out.line("do"); out.add(b)
        }
    }

    // ---------------------------------------------------------------- clauses: Kotlin Booleans read as Lean propositions over unbounded integers

    private sealed interface T { val s: String }
    private class Raw(override val s: String, val type: IrType) : T
    private class Num(override val s: String) : T

    private fun num(t: T, at: IrElement): String = when (t) { is Num -> t.s; is Raw -> if (numeric(t.type)) "${t.s}.toInt" else fail(at, "not a number") }
    private fun numTerm(x: IrExpression, k: (String) -> String) = term(x) { t ->
        if (t is Raw && t.type.isNullable()) bind("Kt.nn \"\" ${t.s}", t.type.nonNull()) { k(num(it, x)) } else k(num(t, x)) }
    /** Back to a machine value, for arguments and constructor fields; claims that it fits. */
    private fun machine(t: T, type: IrType, k: (String) -> String): String = when (t) {
        is Raw -> if (type.isNullable() && !t.type.isNullable()) k("(some ${t.s})") else k(t.s)
        is Num -> { val w = if (type.nonNull().isLong()) "64" else "32"; val v = "(Int$w.ofInt ${paren(t.s)})"; "(Kt.InI$w ${paren(t.s)} ∧ ${k(if (type.isNullable()) "(some $v)" else v)})" }
    }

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
            comparison(e)?.let { (op, a, b) -> return numTerm(a) { x -> numTerm(b) { y -> "$x ${if (pos) op else negated.getValue(op)} $y" } } }
            range(e)?.let { return numTerm(it.low) { a -> numTerm(it.high) { b -> numTerm(it.x) { x ->
                if (pos) "($a ≤ $x ∧ $x ${if (it.open) "<" else "≤"} $b)" else "($x < $a ∨ $x ${if (it.open) "≥" else ">"} $b)" } } } }
            if (e.fq() == IR + "EQEQ") {
                val a = e.arguments[0]!!; val b = e.arguments[1]!!; val eq = if (pos) "=" else "≠"
                if (a.isNull() || b.isNull()) return term(if (a.isNull()) b else a) { "${it.s} $eq none" }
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
        return if (core.requirements(c).isEmpty()) rest else "(${core.conName(c)}.Own'${vs.joinToString("") { " $it" }} ∧ $rest)"
    }

    private fun terms(es: List<IrExpression>, types: List<IrType>, k: (List<String>) -> String): String {
        fun go(i: Int, acc: List<String>): String = if (i == es.size) k(acc) else term(es[i]) { t -> machine(t, types[i]) { go(i + 1, acc + it) } }
        return go(0, emptyList())
    }

    private fun term(e: IrExpression, k: (T) -> String): String {
        literal(e)?.let { return k(Num(it)) }
        when (e) {
            is IrConst -> return k(Raw(raw(e, Out(), Env(), e.type), e.type))
            is IrGetValue -> return k(bound[e.symbol] ?: Raw(nameOf(e.symbol, e), e.type))
            is IrWhen -> if (e.origin != IrStatementOrigin.ANDAND && e.origin != IrStatementOrigin.OROR) return cases(e.branches, e) { term(it, k) }
            is IrContainerExpression -> return block(e) { term(it, k) }
            is IrGetObjectValue, is IrGetEnumValue -> return k(Raw(raw(e, Out(), Env(), e.type), e.type))
            is IrTypeOperatorCall -> if (e.operator == IrTypeOperator.IMPLICIT_CAST) return term(e.argument) { t ->
                if (e.argument.type.isNullable() && !e.typeOperand.isNullable()) bind("Kt.nn \"\" ${t.s}", e.argument.type.nonNull(), k) else k(t) }
            is IrConstructorCall -> {
                val c = e.symbol.owner.parentAsClass; if (c !in core.classes) fail(e, "constructing ${c.kotlinFqName} in a clause")
                return terms(c.primaryConstructor!!.parameters.indices.map { argument(e, it) }, e.symbol.owner.parameters.map { it.type }) { vs -> made(c, vs, e.type, k) }
            }
            is IrCall -> {
                val f = e.symbol.owner; val op = f.name.asString(); val fq = e.fq()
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
                    return term(e.arguments[0]!!) { x ->
                        if (r == null) k(Raw("${x.s}.$fld", prop.getter!!.returnType))
                        else bind("${core.name(r)}.as${lid(c.name.asString())} \"\" ${x.s}", e.type) { v -> k(Raw("${v.s}.$fld", prop.getter!!.returnType)) }
                    }
                }
                if (op == "copy" && f.parent in core.classes && f.origin == IrDeclarationOrigin.GENERATED_DATA_CLASS_MEMBER) {
                    val c = f.parentAsClass; val fields = core.fields(c)
                    return term(e.arguments[0]!!) { x ->
                        fun go(old: String, i: Int, acc: List<String>): String = if (i == fields.size) made(c, acc, e.type, k) else {
                            val (n, t) = fields[i]; val new = e.arguments[i + 1]
                            if (new == null) go(old, i + 1, acc + "$old.${lid(n)}") else term(new) { v -> machine(v, t) { go(old, i + 1, acc + it) } }
                        }
                        val r = core.root(c)
                        if (r == null) go(x.s, 0, emptyList()) else bind("${core.name(r)}.as${lid(c.name.asString())} \"\" ${x.s}", e.type) { go(it.s, 0, emptyList()) }
                    }
                }
                if (f in core.functions) return terms(f.parameters.indices.map { argument(e, it) }, f.parameters.map { it.type }) { vs -> bind(core.name(f) + vs.joinToString("") { " $it" }, f.returnType, k) }
            }
            else -> {}
        }
        fail(e, "this expression is not supported in a contract clause")
    }

    private fun measure(e: IrExpression): String {
        if (numeric(e.type)) { var r = ""; term(e) { r = "${paren(num(it, e))}.toNat"; "" }; return r }
        if (e is IrGetValue && e.type.classOrNull?.owner in core.classes) return "(sizeOf ${nameOf(e.symbol, e)})"
        fail(e, "a decreases measure is an Int, a Long, or a value of a core type")
    }

    // ---------------------------------------------------------------- contract and obligation

    class Contract(val name: String, val text: String, val recursive: Boolean, val callees: List<String>, val check: String, val auto: String, val args: String, val fn: IrFunction, val file: IrFile, val cex: String, val renamed: Map<String, String>)

    /** Facts that hold for every value of the parameter types, because their constructors check them. */
    private fun givenByTypes() = if (fn is IrConstructor) emptyList() else params.mapNotNull { p -> core.invariant(p.type)?.let { "Kt.At ${loc(p, "value of type ${p.type.render()}")} ($it ${names[p.symbol]})" } }

    private fun ensures(resultName: String): List<String> = listOfNotNull(core.invariant(fn.returnType)?.takeIf { fn !is IrConstructor }?.let { "Kt.At ${loc(fn, "init check of the result")} ($it $resultName)" }) + clauses.filter { it.fq() == DSL + "ensures" }.flatMap { c ->
        val l = c.lambda(); val p = l.parameters.single()
        if (p.type != fn.returnType) fail(c, "ensures talks about ${p.type.render()}, but ${fn.name} returns ${fn.returnType.render()}")
        names[p.symbol] = resultName
        conjuncts(l.single()).map { "Kt.At ${loc(it, "ensures of ${fn.name}")} (${prop(it, true)})" }
    }

    fun contract(known: Known): Contract {
        if (fn is IrConstructor) return finish(emptyList(), listOf("Kt.At ${loc(core.requirements(fn.parentAsClass).first(), "init check of ${fn.parentAsClass.name}")} (result = true ↔ ${core.conName(fn.parentAsClass)}.Own'$args)"), null, known)
        val req = givenByTypes() + clauses.filter { it.fq() == DSL + "requires" }.flatMap { conjuncts(it.lambda().single()) }.map { "Kt.At ${loc(it, "requires of ${fn.name}")} (${prop(it, true)})" }
        val ens = ensures("result") + transparent()
        val m = clauses.singleOrNull { it.fq() == DSL + "decreases" }?.let { measure(it.lambda().single()) }
        if (recursive && m == null) fail(fn, "recursive core function ${fn.name} needs a 'decreases { }' measure")
        return finish(req, ens, m, known)
    }

    /** A function that is one expression and has no `ensures` tells its callers what it computes. This is proved like any other contract. */
    private fun transparent(): List<String> {
        if (recursive || clauses.any { it.fq() == DSL + "ensures" }) return emptyList()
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
        return listOf("Kt.At ${loc(body, "value of ${fn.name}")} ($claim)").takeIf { claim.length < 4000 } ?: emptyList()
    }

    private fun finish(req: List<String>, ens: List<String>, m: String?, known: Known): Contract {
        val vs = params.map { names[it.symbol]!! }
        val callees = known.all.map { core.name(it) }
        val facts = known.mentioned.map { g -> known.all.indexOf(g).let { i -> "  have k$i := ${if (g.parameters.isEmpty()) "" else "fun ${g.parameters.indices.joinToString(" ") { "a$it" }} => "}(Kt.triple_iff _ _ _).mp (c$i${g.parameters.indices.joinToString("") { " a$it" }})\n" } }
        val all = if (params.isEmpty()) "" else "∀$binders, "
        val primed = vs.map { it.trim('«', '»') + "'" }
        fun prime(s: String) = vs.zip(primed).fold(s) { acc, (v, p) -> acc.replace(Regex("(?<![A-Za-z0-9_.«])${Regex.escape(v)}(?![A-Za-z0-9_'»])")) { p } }
        val ih = if (recursive) "\n  (∀${params.zip(primed).joinToString("") { (p, n) -> " ($n : ${ty(p.type, p)})" }}, ${prime(m!!)} < $m →\n    ⦃ $fname.Req ${primed.joinToString(" ")} ⦄ $fname ${primed.joinToString(" ")} ⦃ fun r => $fname.Ens ${primed.joinToString(" ")} r ∧ $fname ${primed.joinToString(" ")} = pure r ⦄) →" else ""
        val text = buildString {
            appendLine("abbrev $fname.Req$binders : Prop := ${req.ifEmpty { listOf("True") }.joinToString("\n  ∧ ")}")
            appendLine("abbrev $fname.Ens$binders (result : $result) : Prop := ${ens.ifEmpty { listOf("True") }.joinToString("\n  ∧ ")}")
            appendLine("/-- What callers may assume. -/")
            appendLine("abbrev $fname.Contract : Prop := $all⦃ $fname.Req$args ⦄ $fname$args ⦃ fun r => $fname.Ens$args r ∧ $fname$args = pure r ⦄")
            appendLine("/-- What has to be proved: callees by contract, recursive calls by the induction hypothesis. -/")
            appendLine("abbrev $fname.Obligation : Prop := ${callees.joinToString("") { "$it.Contract → " }}$all$ih")
            appendLine("  ⦃ $fname.Req$args ⦄ $fname$args ⦃ $fname.Ens$args ⦄")
        }
        val cs = callees.indices.joinToString("") { " c$it" }
        val proofArgs = callees.joinToString("") { " $it.verified" }
        val check = if (!recursive) "theorem $fname.verified : $fname.Contract := ${if (vs.isEmpty()) "" else "fun${args} => "}Kt.strengthen ($fname.proof$proofArgs$args)"
        else {
            val tuple = params.joinToString(" × ") { ty(it.type, it) }
            fun proj(i: Int) = if (vs.size == 1) "p" else if (i == vs.lastIndex) "p" + ".2".repeat(i) else "p" + ".2".repeat(i) + ".1"
            val ps = vs.indices.joinToString("") { " ${proj(it)}" }
            val mOf = vs.foldIndexed(m!!) { i, acc, v -> acc.replace(Regex("(?<![A-Za-z0-9_.«])${Regex.escape(v)}(?![A-Za-z0-9_'»])")) { proj(i) } }
            "theorem $fname.verified : $fname.Contract := fun$args =>\n  (measure (fun p : $tuple => $mOf)).wf.induction\n    (C := fun p => ⦃ $fname.Req$ps ⦄ $fname$ps ⦃ fun r => $fname.Ens$ps r ∧ $fname$ps = pure r ⦄)\n    (${vs.joinToString(", ")}) fun p ih => Kt.strengthen ($fname.proof$proofArgs$ps fun ${primed.joinToString(" ")} h => ih (${primed.joinToString(", ")}) h)"
        }
        val auto = "theorem $fname.proof : $fname.Obligation := by\n" + (cs + args).let { if (it.isEmpty()) "  unfold $fname.Obligation\n" else "  intro$it${if (recursive) " ih" else ""}\n" } +
            callees.indices.joinToString("") { "  unfold ${callees[it]}.Contract at c$it\n" } +
            "  unfold $fname\n" + listOf(known.all.indices.map { "c$it" } + if (recursive) listOf("ih") else emptyList()).first().joinToString(", ").let { specs ->
                // The general contracts have done their work after the first step, and slow down the search a lot.
                "  vcgen [$specs]\n" + (if (callees.isEmpty()) "" else "  kt_goals (\n    clear$cs\n    grind)\n") + "  kt_goals grind\n"
            } + "  kt_goals kt_nonlinear\n" +
            (if (facts.isEmpty()) "" else "  kt_goals (\n${facts.joinToString("") { "  $it" }}    kt_try grind\n    kt_nonlinear)\n") + "  kt_report\n"
        val cex = if (vs.isEmpty()) "" else {
            val tuple = params.joinToString(" × ") { ty(it.type, it) }; val pat = vs.joinToString(", ")
            """
            |#eval Kt.search "$fname" constants fun (($pat) : $tuple) =>
            |  if decide ($fname.Req$args) && !decide (Kt.Returns ($fname$args) (fun r => $fname.Ens$args r)) then
            |    some s!"${vs.zip(params).joinToString(", ") { (v, p) -> "${if (p.kind == IrParameterKind.Regular) p.name.asString() else "this"} = {repr $v}" }}⟧⟦{Kt.outcome ($fname$args)}"
            |  else none
            """.trimMargin()
        }
        val renamed = names.entries.filter { (s, n) -> n != s.owner.name.asString() && !s.owner.name.isSpecial && "tmp" !in s.owner.name.asString() }.associate { (s, n) -> n to s.owner.name.asString() }
        return Contract(fname, text, recursive, callees, check, auto, args, fn, file, cex, renamed)
    }
}

/** Calls in executable code only: contract clauses and loop annotations are skipped. */
fun codeCalls(s: IrElement): List<IrCall> {
    val out = mutableListOf<IrCall>()
    s.acceptVoid(object : IrVisitorVoid() {
        override fun visitElement(element: IrElement) {
            if (element is IrCall) { if (element.specCall() != null) return; out += element }
            element.acceptChildrenVoid(this)
        }
    })
    return out
}

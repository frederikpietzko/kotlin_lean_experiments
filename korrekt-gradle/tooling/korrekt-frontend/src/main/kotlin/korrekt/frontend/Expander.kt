package korrekt.frontend

import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.IrStatement
import org.jetbrains.kotlin.ir.builders.declarations.buildValueParameter
import org.jetbrains.kotlin.ir.declarations.*
import org.jetbrains.kotlin.ir.declarations.impl.IrVariableImpl
import org.jetbrains.kotlin.ir.expressions.*
import org.jetbrains.kotlin.ir.expressions.impl.*
import org.jetbrains.kotlin.ir.symbols.IrSymbol
import org.jetbrains.kotlin.ir.symbols.IrValueSymbol
import org.jetbrains.kotlin.ir.symbols.impl.IrVariableSymbolImpl
import org.jetbrains.kotlin.ir.types.*
import org.jetbrains.kotlin.ir.util.*
import org.jetbrains.kotlin.ir.visitors.*
import org.jetbrains.kotlin.name.CallableId
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.name.Name

/*
 * A lambda that runs where it is written is nothing but code in that place. This is how it is verified: `x.let { f(it) }` becomes
 * `{ val it = x; f(it) }`, and a call of an own inline function becomes the code of that function, with the lambda in it. Ownership,
 * changes to variables outside of the lambda, and `return` then need no rules of their own.
 *
 * This happens in a copy. The compiler goes on with the original code, and inlines it by itself.
 */

/** Functions of the standard library that run their lambda exactly once, or `repeat`, in place. */
val scopeFunctions = listOf("let", "run", "with", "also", "apply", "takeIf", "takeUnless", "repeat").map { "kotlin.$it" }.toSet()

fun IrType.isFunctionType() = isFunctionOrKFunction() || isSuspendFunction()

/** `{ .. }`, `fun(..) { .. }` or `::f`: the code, and what stands in front of the `::`. */
class Literal(val function: IrSimpleFunction, val bound: List<IrExpression>)
fun literalFunction(e: IrExpression?): Literal? = when (e) {
    is IrFunctionExpression -> Literal(e.function, emptyList())
    is IrRichFunctionReference -> Literal(e.invokeFunction, e.boundValues)
    else -> null
}

/** An inline function whose lambdas run in place. Its code is verified where it is used, because only there it is known what the lambdas do. */
fun IrSimpleFunction.isTemplate() = isInline && (typeParameters.isNotEmpty() || parameters.any { it.type.isFunctionType() && !it.isNoinline })

/** `f(..)` for a value f of a function type. */
fun IrCall.isInvoke() = symbol.owner.name.asString() == "invoke" && arguments.firstOrNull()?.type?.isFunctionType() == true

fun elements(e: IrElement): List<IrElement> {
    val all = mutableListOf<IrElement>()
    e.acceptVoid(object : IrVisitorVoid() { override fun visitElement(element: IrElement) { all += element; element.acceptChildrenVoid(this) } })
    return all
}

class Expander(private val core: Core, private val context: IrPluginContext) {
    private val undo = mutableListOf<() -> Unit>()
    /** Inline functions whose code has been verified somewhere. */
    val expanded = HashSet<IrSimpleFunction>()

    fun expand(f: IrFunction) {
        val old = f.body as? IrBlockBody ?: return
        undo += { f.body = old }; f.body = work(old, f)
    }
    fun expand(c: IrClass) {
        for (d in c.declarations) when {
            d is IrAnonymousInitializer -> { val old = d.body; undo += { d.body = old }; d.body = work(old, c.primaryConstructor!!) }
            d is IrProperty -> d.backingField?.let { f -> f.initializer?.let { old -> undo += { f.initializer = old }; f.initializer = work(old, c.primaryConstructor ?: return@let) } }
        }
    }
    /** Puts the original code back. */
    fun restore() { undo.asReversed().forEach { it() }; undo.clear() }

    private lateinit var owner: IrFunction
    private inline fun <reified T : IrElement> work(e: T, owner: IrFunction): T {
        val c = copy(e); loop = null; copied = 0; this.owner = owner
        named(c); c.transformChildrenVoid(Work())
        return c.patchDeclarationParents(owner)
    }

    private inline fun <reified T : IrElement> copy(e: T): T {
        val c = e.deepCopyWithoutPatchingParents()
        if (core.origin.isNotEmpty()) elements(e).zip(elements(c)) { a, b -> core.origin[a]?.let { core.origin[b] = it } }
        return c
    }

    // ---------------------------------------------------------------- building blocks

    private fun <T : IrElement> from(at: IrElement, e: T): T { core.origin[at]?.let { core.origin[e] = it }; return e }
    private fun get(v: IrVariable, at: IrElement, type: IrType = v.type) = from(at, IrGetValueImpl(at.startOffset, at.endOffset, type, v.symbol, null))
    private fun unit(at: IrElement) = from(at, IrGetObjectValueImpl(at.startOffset, at.endOffset, context.irBuiltIns.unitType, context.irBuiltIns.unitClass))
    private fun nothing(at: IrElement) = from(at, IrConstImpl.constNull(at.startOffset, at.endOffset, context.irBuiltIns.nothingNType))
    private fun yes(at: IrElement) = from(at, IrConstImpl.constTrue(at.startOffset, at.endOffset, context.irBuiltIns.booleanType))
    private fun block(statements: List<IrStatement>, type: IrType, at: IrElement) = from(at, IrBlockImpl(at.startOffset, at.endOffset, type, null, statements))
    private fun choice(type: IrType, at: IrElement, vararg cases: Pair<IrExpression, IrExpression>) =
        from(at, IrWhenImpl(at.startOffset, at.endOffset, type, IrStatementOrigin.WHEN, cases.map { (c, r) -> from(at, IrBranchImpl(at.startOffset, at.endOffset, c, r)) }))
    /** A name for a value that the source does not mention. If the value is a mutable object, this is no borrow, but another way to write the object. */
    private fun name(name: Name, value: IrExpression, type: IrType = value.type) =
        from(value, IrVariableImpl(value.startOffset, value.endOffset, IrDeclarationOrigin.IR_TEMPORARY_VARIABLE, IrVariableSymbolImpl(), readable(name), type, false, false, false).apply { initializer = value })
    private fun readable(n: Name) = if (n.asString().endsWith("this>") || n.asString().startsWith("\$this$")) Name.special("<this>") else n

    private fun invoke(f: IrExpression, args: List<IrExpression>, type: IrType, at: IrElement): IrExpression {
        val symbol = f.type.classOrNull!!.owner.functions.single { it.name.asString() == "invoke" }.symbol
        return from(at, IrCallImpl(at.startOffset, at.endOffset, type, symbol, 0, IrStatementOrigin.INVOKE).apply { (listOf(f) + args).forEachIndexed { i, a -> arguments[i] = a } })
    }

    /** Replaces the use of [names] in [statements]. */
    private fun replace(statements: List<IrStatement>, names: Map<IrValueSymbol, (IrGetValue) -> IrExpression>, at: IrElement): List<IrStatement> {
        val b = block(statements, context.irBuiltIns.unitType, at)
        b.transformChildrenVoid(object : IrElementTransformerVoid() { override fun visitGetValue(expression: IrGetValue) = names[expression.symbol]?.invoke(expression) ?: expression })
        return b.statements
    }

    // ---------------------------------------------------------------- `return` out of a lambda

    private fun returns(e: IrElement, target: IrSymbol) = elements(e).any { it is IrReturn && it.returnTargetSymbol == target }
    /** How much code has been copied for the current function. Every early return copies what comes after it, and too much of that is hopeless to prove. */
    private var copied = 0
    private fun again(rest: List<IrStatement>, at: IrElement): List<IrStatement> {
        copied += rest.sumOf { elements(it).size }
        if (copied > 20_000) fail(at, "too many ways through this lambda; use a function of its own")
        return copy(block(rest, context.irBuiltIns.unitType, at)).statements
    }

    /** The code [body] as one expression. Where it returns to [target], the rest of it moves into the other branch: `if (c) return@let a; b` becomes `if (c) a else b`. */
    private fun value(body: List<IrStatement>, target: IrSymbol, type: IrType, at: IrElement): IrExpression {
        val done = mutableListOf<IrStatement>()
        for ((i, s) in body.withIndex()) {
            val rest = body.drop(i + 1)
            if (!returns(s, target)) { done += s; continue }
            val e = if (s is IrTypeOperatorCall && s.operator == IrTypeOperator.IMPLICIT_COERCION_TO_UNIT) s.argument else s
            /** The branches of a `when`, each followed by what comes after it. [next] gets what the branch does, or its value. */
            fun split(w: IrWhen, next: (IrExpression) -> List<IrStatement>): IrExpression {
                w.branches.firstOrNull { returns(it.condition, target) }?.let { fail(it.condition, "a 'return' out of a lambda inside of a condition is not supported; use a variable") }
                val cases = w.branches.map { b -> b.condition to value(listOf(b.result).let { r -> if (ends(b.result)) r else next(b.result) }, target, type, b.result) }
                val other = if (w.branches.last().condition.isTrue()) emptyList() else listOf(yes(w) to value(next(unit(w)), target, type, w))
                return choice(type, w, *(cases + other).toTypedArray())
            }
            return when (e) {
                is IrReturn -> if (e.returnTargetSymbol == target) value(done + e.value, target, type, e) else fail(e, "a 'return' inside of another one is not supported")
                is IrWhen -> block(done + split(e) { r -> listOf(r) + if (rest.isEmpty()) emptyList() else again(rest, e) }, type, at)
                is IrContainerExpression -> value(done + e.statements + rest, target, type, at)
                is IrVariable -> when (val x = e.initializer!!) {
                    is IrContainerExpression -> { e.initializer = x.statements.last() as IrExpression; value(done + x.statements.dropLast(1) + e + rest, target, type, at) }
                    is IrWhen -> block(done + split(x) { r -> e.initializer = r; again(listOf(e) + rest, e) }, type, at)
                    else -> null
                }
                is IrLoop -> fail(elements(e).first { it is IrReturn && it.returnTargetSymbol == target }, "this 'return' leaves a loop inside of a lambda or inline function, which is not supported; use a variable for the result and leave the loop with 'break'")
                else -> null
            } ?: fail(elements(e).first { it is IrReturn && it.returnTargetSymbol == target }, "this 'return' in the middle of an expression is not supported in a lambda or inline function; use 'if' and 'else'")
        }
        if (type.isUnit() && done.lastOrNull().let { it !is IrExpression || !it.type.isUnit() && !it.type.isNothing() }) done += unit(at)
        return (done.singleOrNull() as? IrExpression) ?: block(done, type, at)
    }
    /** Nothing comes after [e]. */
    private fun ends(e: IrElement): Boolean = when (e) {
        is IrReturn, is IrThrow, is IrBreakContinue -> true
        is IrContainerExpression -> e.statements.lastOrNull()?.let { ends(it) } ?: false
        is IrExpression -> e.type.isNothing()
        else -> false
    }

    // ---------------------------------------------------------------- running a lambda

    /** The innermost loop, and the `invariant`s that lambdas in it contribute. */
    private class Around(val clauses: MutableList<IrStatement> = mutableListOf())
    private var loop: Around? = null
    private fun <T> inLoop(l: Around?, body: () -> T): T { val old = loop; loop = l; try { return body() } finally { loop = old } }

    /** The code of [f], run with [args]. An `invariant` at its start goes to [clauses], with the arguments in place of the parameters. */
    private fun run(f: IrExpression, args: List<IrExpression>, type: IrType, at: IrElement, clauses: MutableList<IrStatement>?): IrExpression {
        val l = literalFunction(f) ?: return invoke(f, args, type, at)
        if (l.function.isSuspend) fail(f, "suspend functions are outside the core subset")
        val fn = copy(l.function); val values = l.bound.map { copy(it) } + args
        val body = (fn.body as IrBlockBody).statements
        val spec = body.takeWhile { it.specCall() != null }
        spec.firstOrNull { s -> s.specCall()!!.fq().let { it != DSL + "invariant" && it != DSL + "decreases" } }?.let { fail(it, "this lambda is verified where it runs, so it needs no contract of its own") }
        if (spec.isNotEmpty()) {
            if (clauses == null) fail(spec[0], "an invariant belongs to a loop, but this lambda does not run in one")
            val byValue = fn.parameters.zip(values).associate { (p, v) -> p.symbol as IrValueSymbol to { _: IrGetValue -> copy(v) } }
            val b = block(replace(spec.map { copy(it) }, byValue, at), context.irBuiltIns.unitType, at)
            b.transformChildrenVoid(Work()); clauses += b.statements
        }
        return inLoop(null) { bind(fn.parameters, values, body.drop(spec.size), fn.symbol, type, at) { p, v -> listOf(name(p.name, v, p.type)) } }
    }

    /** [body] with names for the values of its parameters. */
    private fun bind(ps: List<IrValueParameter>, values: List<IrExpression>, body: List<IrStatement>, target: IrSymbol, type: IrType, at: IrElement, declare: (IrValueParameter, IrExpression) -> List<IrVariable>): IrExpression {
        val first = mutableListOf<IrStatement>(); val names = HashMap<IrValueSymbol, (IrGetValue) -> IrExpression>()
        for ((p, v) in ps.zip(values)) {
            val l = literalFunction(v)
            if (l == null) { val vs = declare(p, v); first += vs; names[p.symbol] = { get(vs.last(), it, it.type) }; continue }
            // `x::f` finds x now, not each time f runs.
            if (v is IrRichFunctionReference) v.boundValues.forEachIndexed { i, b -> val x = name(Name.identifier("receiver"), b); first += x; v.boundValues[i] = get(x, b) }
            names[p.symbol] = { copy(v) }
        }
        val b = block(replace(body, names, at), context.irBuiltIns.unitType, at)
        named(b); b.transformChildrenVoid(Work())
        return value(first + b.statements, target, type, at)
    }

    private fun scope(e: IrCall, name: String): IrExpression {
        val f = e.arguments.last()!!; val x = e.arguments[0]!!
        fun call(vararg args: IrExpression, type: IrType) = run(f, args.toList(), type, e, null)
        val it = literalFunction(f)?.function?.parameters?.lastOrNull()?.name ?: Name.identifier("it")
        return when (name) {
            "let", "with" -> call(x, type = e.type)
            "run" -> if (e.arguments.size == 1) call(type = e.type) else call(x, type = e.type)
            "also", "apply" -> name(it, x).let { v -> block(listOf(v, call(get(v, x), type = context.irBuiltIns.unitType), get(v, x)), e.type, e) }
            "takeIf" -> name(it, x).let { v -> block(listOf(v, choice(e.type, e, call(get(v, x), type = context.irBuiltIns.booleanType) to get(v, x), yes(e) to nothing(e))), e.type, e) }
            "takeUnless" -> name(it, x).let { v -> block(listOf(v, choice(e.type, e, call(get(v, x), type = context.irBuiltIns.booleanType) to nothing(e), yes(e) to get(v, x))), e.type, e) }
            else -> repeat(e, x, f)
        }
    }

    /** `repeat(n) { .. }` is `for (i in 0 until n) { .. }`. */
    private fun repeat(e: IrCall, n: IrExpression, f: IrExpression): IrExpression {
        val ints = context.irBuiltIns; val finder = context.finderForBuiltins()
        fun call(symbol: org.jetbrains.kotlin.ir.symbols.IrSimpleFunctionSymbol, vararg args: IrExpression) =
            from(e, IrCallImpl(e.startOffset, e.endOffset, symbol.owner.returnType, symbol, 0, null).apply { args.forEachIndexed { i, a -> arguments[i] = a } })
        val until = finder.findFunctions(CallableId(FqName("kotlin.ranges"), Name.identifier("until"))).single { u -> u.owner.parameters.all { it.type.isInt() } }
        val iterator = finder.findClass(ClassId.topLevel(FqName("kotlin.ranges.IntProgression")))!!.owner.functions.single { it.name.asString() == "iterator" }.symbol
        val zero = from(e, IrConstImpl.int(e.startOffset, e.endOffset, ints.intType, 0))
        val steps = name(Name.identifier("iterator"), call(iterator, call(until, zero, n)))
        val param = literalFunction(f)?.function?.parameters?.lastOrNull()?.name ?: Name.identifier("it")
        val i = name(param, copy(zero)); val clauses = mutableListOf<IrStatement>()
        val body = run(f, listOf(get(i, e)), ints.unitType, e, clauses)
        val l = from(e, IrWhileLoopImpl(e.startOffset, e.endOffset, ints.unitType, IrStatementOrigin.FOR_LOOP_INNER_WHILE))
        l.condition = yes(e); l.body = block(listOf(i, block(clauses + body, ints.unitType, e)), ints.unitType, e)
        return from(e, IrBlockImpl(e.startOffset, e.endOffset, ints.unitType, IrStatementOrigin.FOR_LOOP, listOf(steps, l)))
    }

    /** Two halves that cannot influence each other do the same one after the other. That they cannot is up to the [FlowChecker]. */
    private fun parallel(e: IrCall): IrExpression {
        val unit = context.irBuiltIns.unitType
        val halves = e.arguments.take(2).map { a ->
            val f = if (literalFunction(a) == null) a!!.transform(Work(), null) else a!!
            val type = literalFunction(f)?.function?.returnType ?: core.functionParts(f.type, f).last()
            run(f, emptyList(), if (e.arguments.size == 2) unit else type, e, null)
        }
        val both = Halves(e)
        if (e.arguments.size == 2) { val b = halves.map { block(listOf(it), unit, it) }; b.forEachIndexed { i, x -> core.halves[x] = both to i }; return block(b, unit, e) }
        val results = halves.mapIndexed { i, x -> name(Name.identifier(if (i == 0) "first" else "second"), x).also { core.halves[it] = both to i } }
        return block(results + run(e.arguments[2]!!, results.map { get(it, e) }, e.type, e, null), e.type, e)
    }

    /** The code of the inline function [f] in place of the call [e]. */
    private fun template(e: IrCall, f: IrSimpleFunction): IrExpression {
        expanded += f
        val original = f.body as? IrBlockBody ?: fail(e, "${f.name} has no body")
        original.statements.firstOrNull { it.specCall() != null }?.let { fail(it, "${f.name} is verified where it is used, so it cannot have a contract; only its loops have one") }
        val body = original.deepCopyWithoutPatchingParents(); elements(body).forEach { core.origin[it] = core.fileOf(f) }
        val types = IrTypeSubstitutor(f.typeParameters.map { it.symbol }.zip(e.typeArguments.map { it as IrTypeArgument? ?: fail(e, "unknown type argument") }).toMap(), true)
        if (f.typeParameters.isNotEmpty()) body.remapTypes(object : AbstractTypeRemapper() { override fun remapTypeOrNull(type: IrType): IrType? = types.substitute(type).takeIf { it != type } })
        val values = f.parameters.indices.map { i -> e.arguments[i] ?: f.parameters[i].defaultValue?.expression?.let { d -> copy(d).also { c -> elements(c).forEach { core.origin[it] = core.fileOf(f) } } } ?: fail(e, "missing argument ${f.parameters[i].name}") }
        val stored = values.mapIndexed { i, v -> if (f.parameters[i].isNoinline && literalFunction(v) != null) v.transform(Work(), null) else v }
        return inLoop(null) {
            bind(f.parameters, stored, body.statements, f.symbol, e.type, e) { p, v ->
                val type = types.substitute(p.type)
                val mode = if (core.isMutable(type)) core.mode(f, p) else Mode.VALUE
                // A new object is lent by nobody, so it gets a name first.
                val new = if ((mode == Mode.READ || mode == Mode.CHANGE) && !core.isPlace(v)) name(Name.identifier("new"), v) else null
                val value = new?.let { get(it, v) } ?: v
                val x = from(v, IrVariableImpl(v.startOffset, v.endOffset, IrDeclarationOrigin.DEFINED, IrVariableSymbolImpl(), readable(p.name), type, false, false, false)).apply { initializer = value }
                core.passed[x] = Passed(f, p, mode, v)
                listOfNotNull(new, x)
            }
        }
    }

    private inner class Work : IrElementTransformerVoid() {
        override fun visitCall(expression: IrCall): IrExpression {
            val e = expression; val f = e.symbol.owner; val fq = e.fq()
            if (e.specCall() != null) { inLoop(null) { e.lambda().transformChildrenVoid(this) }; return e }
            // The message of a check that always succeeds.
            if ((fq == "kotlin.require" || fq == "kotlin.check") && e.arguments.size == 2) e.arguments[1] = null
            val invoked = e.isInvoke()
            if (fq == PARALLEL) return parallel(e)
            if (fq !in scopeFunctions && f !in core.templates && !invoked) { e.transformChildrenVoid(this); return e }
            for ((i, a) in e.arguments.withIndex()) if (a != null && literalFunction(a) == null) e.arguments[i] = a.transform(this, null)
            return when {
                fq in scopeFunctions -> scope(e, f.name.asString())
                f in core.templates -> template(e, f)
                literalFunction(e.arguments[0]) == null -> { e.arguments.forEachIndexed { i, a -> if (a != null && literalFunction(a) != null) e.arguments[i] = a.transform(this, null) }; e }
                else -> run(e.arguments[0]!!, e.arguments.drop(1).map { it!! }, e.type, e, loop?.clauses)
            }
        }
        override fun visitWhileLoop(loop: IrWhileLoop): IrExpression {
            val around = Around()
            inLoop(around) { loop.transformChildrenVoid(this) }
            if (around.clauses.isNotEmpty()) {
                val body = loop.body as IrContainerExpression
                if (loop.origin == IrStatementOrigin.FOR_LOOP_INNER_WHILE) (body.statements.getOrNull(1) as? IrContainerExpression)?.takeIf { it.origin != IrStatementOrigin.FOR_LOOP && body.statements.size == 2 }?.statements?.addAll(0, around.clauses) ?: body.statements.addAll(1, around.clauses)
                else body.statements.addAll(0, around.clauses)
            }
            return loop
        }
        override fun visitFunctionExpression(expression: IrFunctionExpression): IrExpression = lift(expression, literalFunction(expression)!!)
        override fun visitRichFunctionReference(expression: IrRichFunctionReference): IrExpression {
            for ((i, b) in expression.boundValues.withIndex()) expression.boundValues[i] = b.transform(this, null)
            return lift(expression, literalFunction(expression)!!)
        }
    }

    // ---------------------------------------------------------------- function values

    /**
     * Every other lambda is a value: it is stored, returned, or passed to a function that is not `inline`. Such a lambda becomes a function
     * of its own, with everything that it uses from around it as additional parameters, and the expression becomes a call with only these.
     * Nobody knows when it runs, and in which thread. So it can only use what never changes, and is itself a value like any other.
     */
    private fun lift(e: IrExpression, l: Literal): IrExpression {
        val fn = l.function; val file = core.origin[e] ?: core.fileOf(owner)
        if (fn.isSuspend) fail(e, "suspend functions are outside the core subset")
        for (c in elements(fn)) if (c is IrCall && c.fq() == DSL + "requires") elements(c).firstOrNull { it is IrGetValue && it.symbol in fn.parameters.map { p -> p.symbol } }?.let {
            fail(it, "a function value has to work for all arguments, because its callers only know its type; use a parameter type with an init check instead. 'requires' can only talk about what the lambda uses from around it")
        }
        inLoop(null) { fn.transformChildrenVoid(Work()) }
        l.bound.firstOrNull { core.isMutable(it.type) }?.let { fail(it, "a function value can run at any time, so it cannot keep the mutable object in front of '::'. Use a lambda that runs in place, in an 'inline' function") }
        val own = elements(fn).filterIsInstance<IrValueDeclaration>().map { it.symbol }.toSet()
        val captured = LinkedHashMap<List<Any>, Pair<IrValueParameter, IrExpression>>()
        fun capture(key: List<Any>, name: Name, x: IrExpression): IrExpression {
            val p = captured.getOrPut(key) { buildValueParameter(fn) { this.name = if (name.isSpecial) Name.identifier("self") else name; type = x.type; startOffset = x.startOffset; endOffset = x.endOffset } to copy(x) }.first
            return from(x, IrGetValueImpl(x.startOffset, x.endOffset, x.type, p.symbol, null))
        }
        val can = "a function value can run at any time and in any thread, so "
        fun name(v: IrValueSymbol) = v.owner.name.asString().let { if (it == "<this>" || it.startsWith("\$this")) "this" else it }
        fn.body!!.transformChildrenVoid(object : IrElementTransformerVoid() {
            /** `a.b.c` for an object a from outside, as long as all of these are `val`s. */
            private fun path(x: IrExpression?): List<Any>? = when {
                x is IrGetValue && x.symbol !in own && core.isMutable(x.type) -> listOf(x.symbol)
                x is IrCall -> core.property(x)?.takeIf { !core.isSetter(x) }?.let { p -> path(x.arguments[0])?.let { before ->
                    if (p.isVar) fail(x, can + "of '${name(before[0] as IrValueSymbol)}' it can only use what never changes, and '${p.name}' is a 'var'; read it into a 'val' first")
                    before + p } }
                else -> null
            }
            override fun visitCall(expression: IrCall): IrExpression {
                if (!core.isMutable(expression.type)) path(expression)?.let { return capture(it, core.property(expression)!!.name, expression) }
                return super.visitCall(expression)
            }
            override fun visitGetValue(expression: IrGetValue): IrExpression {
                val v = expression.symbol; if (v in own) return expression
                if (core.isMutable(expression.type)) fail(expression, can + "of the mutable object '${name(v)}' it can only use what never changes, its 'val's with immutable values; or make the function that gets this lambda 'inline'")
                if ((v.owner as? IrVariable)?.isVar == true) fail(expression, can + "it cannot use '${name(v)}', which is a 'var'; copy it into a 'val' first")
                return capture(listOf(v), v.owner.name, IrGetValueImpl(expression.startOffset, expression.endOffset, v.owner.type, v, null).let { from(expression, it) }).let { c -> from(expression, IrGetValueImpl(expression.startOffset, expression.endOffset, expression.type, (c as IrGetValue).symbol, null)) }
            }
            override fun visitSetValue(expression: IrSetValue): IrExpression {
                if (expression.symbol !in own) fail(expression, can + "it cannot change '${name(expression.symbol)}'; make the function that gets this lambda 'inline', or return the new value")
                return super.visitSetValue(expression)
            }
        })
        val bound = fn.parameters.take(l.bound.size)
        fn.parameters = (captured.values.map { it.first } + fn.parameters).onEach { p -> p.kind = IrParameterKind.Regular; if (p.name.isSpecial || p.name.asString().startsWith("\$this")) p.name = Name.identifier("self") }
        fn.patchDeclarationParents(file)
        core.addLambda(fn, Lifted(owner, e, captured.size + bound.size))
        val symbol = fn.symbol
        return from(e, IrCallImpl(e.startOffset, e.endOffset, e.type, symbol, 0, null).apply { (captured.values.map { it.second } + l.bound).forEachIndexed { i, a -> arguments[i] = a } })
    }

    // ---------------------------------------------------------------- lambdas with a name

    /** `val add = { n: Int -> sum += n }`, if it is only ever called: then every call is the code of the lambda. */
    private fun named(e: IrElement) {
        while (true) {
            val all = elements(e); val uses = all.filterIsInstance<IrGetValue>().groupBy { it.symbol }
            val called = HashSet<IrElement>()
            for (c in all) if (c is IrCall) {
                if (c.isInvoke()) c.arguments[0]?.let { called += it }
                if (c.fq() in scopeFunctions) c.arguments.lastOrNull()?.let { called += it }
                if (c.symbol.owner in core.templates) c.symbol.owner.parameters.forEachIndexed { i, p -> if (!p.isNoinline) c.arguments[i]?.let { called += it } }
            }
            val v = all.filterIsInstance<IrVariable>().firstOrNull { v ->
                !v.isVar && v.type.annotations.isEmpty() && literalFunction(v.initializer)?.let { l -> l.bound.isEmpty() && elements(l.function).none { s -> (s as? IrCall)?.specCall()?.fq().let { it == DSL + "ensures" || it == DSL + "requires" } } } == true &&
                    uses[v.symbol]?.all { it in called } == true
            } ?: return
            val f = v.initializer!!
            for (c in all) { (c as? IrBlockBody)?.statements?.remove(v); (c as? IrContainerExpression)?.statements?.remove(v) }
            e.transformChildrenVoid(object : IrElementTransformerVoid() { override fun visitGetValue(expression: IrGetValue): IrExpression = if (expression.symbol == v.symbol) copy(f) else expression })
        }
    }
}

/** The two halves of the call [e] of `parallel`. */
class Halves(val e: IrElement)

/** A function that was the lambda [source] in [owner]. The first [captured] parameters are what it uses from around it. */
class Lifted(val owner: IrFunction, val source: IrExpression, val captured: Int)

/** The parameter [parameter] of the inline function [function], which got [argument]. */
class Passed(val function: IrSimpleFunction, val parameter: IrValueParameter, val mode: Mode, val argument: IrExpression)

package korrekt.viper.translator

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
import java.math.BigInteger

/*
 * One function of the core in Viper. This is the Lean translator's `Functions.kt` with another output: the same walk over the code, the
 * same guards in the same order with the same words at the same elements, the same labels. A function that is ported has the name that
 * it has there (stmt, returning, branches, valueOf, cond, comparison, range, equality, math, literal, coerce, expr, raw, call, prop, cases,
 * block, term, numTerm, machine, measure, givenByTypes, ensures, contract, transparent, definition).
 *
 * Code is translated to the statement tree (`St` over `Ex`) and never to text, clauses are translated to `Ex`. What the Lean translator
 * handles and this one does not yet fails with [notYet] at the element: search for that name to find every such place.
 */

/** The start of the message for what the Lean translator translates and this one does not yet. */
const val NOT_YET = "internal error: the Viper translator does not translate this yet: "
fun notYet(e: IrElement?, what: String): Nothing = fail(e, NOT_YET + what)

/** The variable of every proof method that holds what the function returns. No name from Kotlin has this form. */
const val RESULT = "res\$"

/**
 * The statements written so far at one place of the code: of the function, or of one branch. (Lean: `Out`, with statements for lines.)
 * [checked] and [held] are those of the Lean translator: values that are known not to be null here, and what they hold; only for
 * values that are never assigned again. A branch sees what the code around it knows.
 */
class Out(private val around: Out? = null) {
    val statements = ArrayList<St>()
    operator fun plusAssign(s: St) { statements += s }
    fun child() = Out(this)
    val checked = LinkedHashMap<Ex, Ex>()
    fun held(v: Ex): Ex? = checked[v] ?: around?.held(v)
    /** The type of the variable [name], if a statement that was written here or around this place declares it: a loop forgets variables of the code in front of it. */
    fun declared(name: String): Ty? = statements.declaration(name)?.type ?: around?.declared(name)
}

/** What earlier `when`/`if` branches established about immutable values: the properties of a value that is known to be one case, and the value inside of one that is known not to be null. (Lean: `Env`.) */
data class Env(val views: Map<IrValueSymbol, Pair<IrClass, Map<String, Ex>>> = emptyMap(), val some: Map<IrValueSymbol, Ex> = emptyMap())

/** One claim of a contract with the label that the frontend gives it (`File.kt:3:5 requires of f`). */
class Clause(val loc: String, val claim: Ex)

/**
 * What a function demands and promises, as claims over the variables of its own proof method: its parameters, and [RESULT] for what it
 * returns. Whoever uses a claim somewhere else (at a call, in a fact) puts other values in the place of these variables with [values].
 * All calls of core functions in the claims are written at [Level.TOP].
 *
 * [given]: what holds for every value of the parameter types. [requires]: the conjuncts of the `requires` clauses. Both together are
 * `Req` of the Lean translator, in its order. [ensures]: `Ens` in its order, the automatic claims included. [measure]: the number of
 * the `decreases` clause, before it is cut off at 0. [result]: the type of what the function returns ([Ty.UNIT] for none, and then
 * nothing ever reads the value).
 */
class Contract(
    val fn: IrFunction, val file: IrFile, val name: String, val parameters: List<FunctionTranslator.Param>, val types: List<Ty>, val result: Ty,
    val given: List<Clause>, val requires: List<Clause>, val ensures: List<Clause>, val measure: Ex?, val recursive: Boolean,
    /** The objects that the function is lent for changing, in the order of its parameters. Only [ensures] speaks of them as they are at the end. */
    val lent: List<Lent> = emptyList(),
) {
    init {
        // A variable of this function that stays in a claim would be read as a variable of the method that the claim is written into.
        val own = parameters.map { it.viper }.toSet()
        for (c in given + requires) check(c.claim.free().all { it in own }) { "the claim '${c.loc}' of $name mentions more than the parameters" }
        val ends = lent.map { it.variable }.toSet()
        check(ends.size == lent.size && ends.none { it in own || it == RESULT }) { "the objects that $name changes have no variables of their own" }
        for (c in ensures) check(c.claim.free().all { it in own || it == RESULT || it in ends }) { "the claim '${c.loc}' of $name mentions more than the parameters and the result" }
        measure?.let { m -> check(m.free().all { it in own }) { "the measure of $name mentions more than the parameters" } }
    }
    val hasResult: Boolean get() = result != Ty.UNIT
    /** If [fn] was a lambda: the contract of the function that creates its value, see `FunctionTranslator.creation`. */
    var creation: Contract? = null

    /**
     * What to put in the place of the variables of the contract: [arguments] for the parameters, and [result] for what is returned.
     * [outs]: the objects of [lent] as they are afterwards. Whoever names a result names them too: a variable of [lent] that stayed in
     * a claim would be read as a variable of the method that the claim is written into.
     */
    fun values(arguments: List<Ex>, result: Ex? = null, outs: List<Ex> = emptyList()): Map<String, Ex> {
        check(arguments.size == parameters.size) { "$name has ${parameters.size} parameters, not ${arguments.size}" }
        check(if (result == null) outs.isEmpty() else outs.size == lent.size) { "$name changes ${lent.size} objects, not ${outs.size}" }
        return parameters.map { it.viper }.zip(arguments).toMap() + listOfNotNull(result?.let { RESULT to it }) + lent.map { it.variable }.zip(outs)
    }
}

/**
 * An object that a function is lent for changing (a parameter with `@Exclusive`): the parameter with the number [index], named
 * [parameter] in the parts of the function (`f$$out$<parameter>`, from `ViperModel.outName`), of the Viper type [type]. [variable] is
 * the variable of the function's own proof method that holds the object as it is at the end; the variable of the parameter itself
 * is the object as the function received it, which is what `old(...)` means.
 */
class Lent(val index: Int, val parameter: String, val variable: String, val type: Ty)

private val arith = mapOf("plus" to Bin.ADD, "minus" to Bin.SUB, "times" to Bin.MUL)
private val compare = mapOf("less" to Bin.LT, "lessOrEqual" to Bin.LE, "greater" to Bin.GT, "greaterOrEqual" to Bin.GE)
private val negated = mapOf(Bin.LT to Bin.GE, Bin.LE to Bin.GT, Bin.GT to Bin.LE, Bin.GE to Bin.LT, Bin.EQ to Bin.NE, Bin.NE to Bin.EQ)
private const val IR = "kotlin.internal.ir."
private val MIN32 = BigInteger.valueOf(Int.MIN_VALUE.toLong())
private val MAX32 = BigInteger.valueOf(Int.MAX_VALUE.toLong())
private val MIN64 = BigInteger.valueOf(Long.MIN_VALUE)
private val MAX64 = BigInteger.valueOf(Long.MAX_VALUE)
private val ZERO: Ex = Num(BigInteger.ZERO)
private val limits = mapOf("kotlin.Int.Companion.<get-MIN_VALUE>" to MIN32, "kotlin.Int.Companion.<get-MAX_VALUE>" to MAX32, "kotlin.Long.Companion.<get-MIN_VALUE>" to MIN64, "kotlin.Long.Companion.<get-MAX_VALUE>" to MAX64)
/** The value of every expression of type `Unit`. */
val UNIT_VALUE: Ex = App("unit", emptyList())

/** A number in Kotlin's `Int` (or `Long`): written out, there are no macros. */
fun inRange(long: Boolean, e: Ex): Ex = if (long) between(MIN64, e, MAX64) else between(MIN32, e, MAX32)
/** A measure as a number that is not negative, as Lean's `Int.toNat`. */
fun toNat(e: Ex): Ex = Cond(Op(Bin.LT, e, ZERO), ZERO, e)
private fun either(a: Ex, b: Ex): Ex = when { a == FALSE -> b; b == FALSE -> a; else -> Op(Bin.OR, a, b) }

/**
 * Translates one function, or the `init` checks of a class if [fn] is its constructor.
 *
 * [fresh] gives the names of the method that the code is written into (for `init` conditions: of the axiom that states them).
 * [contracts] gives the contract of a core function, for the code of a call of it; null if that contract could not be written, which
 * the translation of that function reports.
 */
class FunctionTranslator(
    val model: ViperModel, val file: IrFile, val fn: IrFunction, private val flow: Flow, @Suppress("unused") private val effects: Effects?,
    val fresh: Names = Names(), private val contracts: (IrFunction) -> Contract? = { null },
) {
    val core = model.core

    // ---------------------------------------------------------------- the state, for all that the Lean translator keeps for a function

    /** The Viper variable of a parameter, a `val` or a `var`. */
    private val names = HashMap<IrValueSymbol, String>()
    /** A `val` that is only another name for an immutable value. */
    private val alias = HashMap<IrValueSymbol, IrValueSymbol>()
    /** Class invariants of the `var`s in scope, which a loop has to keep. */
    private val mutable = mutableListOf<Clause>()
    /** Inside a loop that contains `return`, the Lean translator carries the result out in a variable. A `return` is a jump here, so nothing takes its place. */
    /** The enum value that the last condition compared: when all entries are excluded, the compiler's `else` is unreachable. */
    private var enumSubject: IrGetValue? = null
    /** Values that `val`s inside a clause stand for, and the parameter of an `ensures` lambda. */
    private val bound = HashMap<IrValueSymbol, T>()
    /** Clause mode, at the head of a loop: values are read as the loop finds them. */
    private var loopHead = false
    /** How often a clause said that a partial operation succeeds (Lean: the words of `partial` in the text of a claim), and how often that was a call or a null check (Lean: `Returns`). */
    private var partials = 0
    private var returns = 0
    /** A call was left out because the contract of the called function could not be written. Such a translation is never used: the run has failed. */
    var incomplete = false
        private set
    /**
     * The Viper variable that holds each object in scope, as a whole, and the type of the object. In the order in which the objects
     * appear: a loop writes lines for them in this order, and the same code has to give the same Viper every time. (Lean: `rootNames`, `rootTypes`.)
     */
    private val rootNames = LinkedHashMap<Root, String>()
    private val rootTypes = LinkedHashMap<Root, IrType>()
    private fun own(r: Root, name: String, type: IrType) { rootNames[r] = name; rootTypes[r] = type }

    private fun loc(e: IrElement, what: String) = core.loc(e, file, what)
    private fun canon(s: IrValueSymbol): IrValueSymbol = alias[s]?.let { canon(it) } ?: s
    private fun nameOf(s: IrValueSymbol, at: IrElement) = names[canon(s)] ?: fail(at, if (fn is IrConstructor && s.owner in fn.parameters) "an init check has to hold for the object as long as it exists, but ${s.owner.name} is only an argument of the constructor; use a property, for example with 'this.'" else "reference to ${s.owner.name} outside its scope")
    private fun immutable(s: IrValueSymbol) = (s.owner as? IrVariable)?.isVar != true
    /** The Viper type of a value: everything that the model accepts but a function value that takes or returns an object that can change. */
    private fun ty(t: IrType, at: IrElement): Ty = model.type(t, at).also {
        // Nothing says what a function value does to an object that it is given.
        // Today the frontend refuses such a type itself: `functionParts` fails with its message, the one that the Lean backend gives. The `notYet` is for the day on which it no longer does.
        if (t.isFunctionType() && core.functionParts(t, at).any { core.isMutable(it) }) notYet(at, "a function value that takes or returns a mutable object, of the type ${t.render()}")
    }
    private fun numeric(t: IrType) = t.nonNull().let { it.isInt() || it.isLong() }

    /** A binder of the method: a parameter, or for the `init` checks of a class a property. [viper] is its variable. */
    class Param(val name: String, val viper: String, val type: IrType, val at: IrDeclaration, val mode: Mode)

    val params: List<Param> = if (fn is IrConstructor && core.isPlain(fn.parentAsClass)) core.properties(fn.parentAsClass).map { p ->
        val from = (p.backingField!!.initializer?.expression as? IrGetValue)?.takeIf { it.origin == IrStatementOrigin.INITIALIZE_PROPERTY_FROM_PARAMETER }
        Param(p.name.asString(), fresh.local(p.name.asString()), p.backingField!!.type, p, Mode.VALUE).also { x -> from?.let { names[it.symbol] = x.viper } }
    } else fn.parameters.map {
        if (it.defaultValue != null && fn is IrSimpleFunction) default(it)
        val self = it.kind == IrParameterKind.ExtensionReceiver || it.kind == IrParameterKind.DispatchReceiver
        Param(if (self) "this" else it.name.asString(), fresh.local(if (self) "self" else it.name.asString()), it.type, it, if (fn is IrConstructor) Mode.VALUE else core.mode(fn, it)).also { x -> names[it.symbol] = x.viper }
    }
    /** First everything that the Lean translator rejects here, then what is not ported: of two errors the one that both backends have is reported. */
    val types: List<Ty> = params.map { model.type(it.type, it.at) }
    val result: Ty = if (fn is IrConstructor) Ty.BOOL else model.type(fn.returnType, fn)
    /** Objects lent for changing. */
    val changed = params.filter { it.mode == Mode.CHANGE }
    private val unit = fn !is IrConstructor && fn.returnType.isUnit()
    private val statements = if (fn is IrConstructor) emptyList() else (fn.body as? IrBlockBody)?.statements ?: fail(fn, "no body")
    val clauses = statements.takeWhile { it.specCall() != null }.map { it.specCall()!! }
    init { fn.calls().firstOrNull { it.symbol.owner.parent !is IrClass && it.fq().startsWith(DSL) && it.fq() !in clauseNames && it.fq() != OLD && it.fq() != PARALLEL }?.let { fail(it, "unknown contract clause ${it.fq()}") } }
    val recursive = core.callsIn(fn).any { it.symbol == fn.symbol }
    /** If [fn] was a lambda, what it uses from around it, and its own parameters. */
    private val lifted = core.lambdas[fn]
    private val label = if (lifted == null) fn.name.asString() else "the lambda"
    /** The Viper name of the function: what its parts and its method are named after. */
    val name = model.name(fn)
    /** The variable that holds the measure of the parameters as the function received them. */
    val measureName: String = fresh.local("measure")
    init {
        // The `init` conditions of a class only carry its properties: what a condition reads is looked at where it reads it.
        if (fn !is IrConstructor) { for (p in params) ty(p.type, p.at); ty(fn.returnType, fn) }
        // A lambda that is given an object, or uses one of the code around it
        // (the frontend lets a function value use the `val`s of an object). Nothing of that is translated or tested.
        // Such a lambda exists: `fun(@Exclusive a: Acc): Int { .. }` as a value. The frontend refuses the type of the value, where somebody asks for
        // it: the Lean translator does when it writes the function that creates the value (`definition`). Asked here, so that the error is the one that both backends have.
        if (lifted != null) ty(lifted.source.type.nonNull(), fn)
        if (lifted != null && params.any { it.mode != Mode.VALUE || core.isMutable(it.type) }) notYet(fn, "a lambda that uses a mutable object")
        // The objects of the parameters. One that the function may change or keep gets a variable of its own in `definition`: the
        // variable of the parameter stays the object as it was given. The names are fixed here, since the contract is written first.
        if (fn is IrConstructor) { for (p in fn.parameters) if (core.isMutable(p.type)) names[p.symbol]?.let { own(Root(p.symbol), it, p.type) } }
        else for (p in params) if (core.isMutable(p.type)) own(Root((p.at as IrValueParameter).symbol), if (p.mode == Mode.READ) p.viper else fresh.local(if (p.name == "this") "self" else p.name), p.type)
    }
    /** The objects that the function is lent for changing, for its contract: each with the variable that holds it at the end. */
    val lent: List<Lent> get() = changed.map { p -> val at = p.at as IrValueParameter; Lent(fn.parameters.indexOf(at), model.outName(at), rootNames.getValue(Root(at.symbol)), types[params.indexOf(p)]) }

    /** Where a check has its place that has no label in Lean: the function. */
    val place: Spot get() = Spot(plain(core.label(file)), file.fileEntry.getLineNumber(fn.startOffset) + 1, 1)

    // ---------------------------------------------------------------- code

    /**
     * The code of the function as statements: what stands between the declarations at the front of its method and the label at its
     * end. The first statement declares [RESULT], if the function returns something.
     */
    fun definition(): List<St> {
        if (fn.typeParameters.isNotEmpty()) fail(fn, "generic functions are not supported yet")
        if (fn is IrSimpleFunction && fn.isSuspend) fail(fn, "suspend functions are outside the core subset")
        val out = Out()
        var env = Env()
        if (!unit) out += Local(RESULT, result)
        // An object that the function may change or keep: a variable that starts as the parameter. Its last value is the object at the end.
        if (fn !is IrConstructor) for ((i, p) in params.withIndex()) if (core.isMutable(p.type) && p.mode != Mode.READ) {
            val n = rootNames.getValue(Root((p.at as IrValueParameter).symbol))
            mayBreak(n, p.type, p.at, p.name); assigned += n
            out += Local(n, types[i], Var(p.viper))
        }
        if (fn is IrConstructor) {
            for (c in core.requirements(fn.parentAsClass)) { val holds = cond(c, out, env); out += Branch(Not(holds), listOf(Assign(RESULT, FALSE), Return)) }
            out += Assign(RESULT, TRUE); out += Return
        }
        for (s in statements.drop(clauses.size)) env = stmt(s, out, env)
        // The end of a function that returns something, where the code does not end with a jump. The compiler lets a function
        // end like that only where it takes the end for a place that no run reaches: behind a loop without an exit, behind a call that
        // never returns, and behind `f { return x }` if it believes that `f` runs its lambda. The JVM returns null or 0 there. With a
        // `contract { }` that said so of a function that never calls its lambda, `fun box(x: Int): Box { never { return Box(x) } }` was
        // proved to return a Box, and returned null. (Such a contract is refused now, see `onlyProofsAreBelieved`; this is the check
        // of the place itself. The Lean backend ends with an internal error for that program: what it writes there is no Lean.)
        if (!unit && fn !is IrConstructor && statements.lastOrNull()?.let { diverges(it) } != true) out += unreachable(loc(fn, "end without return"))
        return out.statements
    }

    /** The `init` conditions of the class of [fn] as one claim about the [values] of its properties. (Lean: `ownInvariant`.) */
    fun ownInvariant(values: List<Ex>): Ex {
        ownershipChecked = false // see `neverCompared`
        val claims = core.requirements(fn.parentAsClass).flatMap { conjuncts(it) }.map { prop(it, true) }
        // This is written into an axiom about all values of the class, and no mark is in a fact about all values.
        return all(claims).unmarked().subst(params.map { it.viper }.zip(values).toMap())
    }

    /** In `init` blocks and in the initial values of the properties of an object that is being made, a property of `this` is the value that it was just given. */
    private fun isOwnValue(e: IrExpression) = e is IrGetValue && (fn is IrConstructor && fn.parentAsClass.thisReceiver?.symbol == e.symbol || beginning.keys.any { it.thisReceiver?.symbol == e.symbol })
    /** The Lean translator ends with an exception for a property that is none of [params], and for one that is read before it has a value. */
    private fun ownField(name: String, at: IrElement): Ex {
        beginning.entries.lastOrNull()?.let { (k, values) -> return values[name] ?: fail(at, "property $name of ${k.name} is read before it has a value") }
        return (params.firstOrNull { it.name == name } ?: fail(at, "property $name is not a primary-constructor property")).let { ty(it.type, at); if (it.type.isUnit()) UNIT_VALUE else Var(it.viper) }
    }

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
    //
    // An object is a value without identity, held as a whole in one Viper variable (`rootNames`). A place is such a variable and a path
    // of properties. Reading a place reads the variable as it is at that moment; writing one assigns the variable a whole new object
    // that differs at the path. Every such variable is in `assigned`, so nothing that was read from it is taken to be the same later.
    // Only an object that the function is lent for reading never changes: its variable is the parameter, and what is read from it is kept.

    /** Loops have to keep the class invariant of the objects they change. (Lean: `mayBreak`.) */
    private fun mayBreak(n: String, type: IrType, at: IrElement, name: String) { model.invariant(type, Var(n), fresh)?.let { mutable += Clause(loc(at, "init check of $name"), it) } }

    private fun placeOf(e: IrExpression): Place = when (e) {
        is IrGetValue -> flow.place[e] ?: Place(Root(e.symbol))
        is IrTypeOperatorCall -> placeOf(e.argument)
        is IrCall -> if (e.fq() == NOT_NULL) placeOf(e.arguments[0]!!) else placeOf(e.arguments[0]!!) + (core.property(e) ?: fail(e, "internal error: not a place")).name.asString()
        is IrContainerExpression -> placeOf(e.statements.last() as IrExpression)
        is IrWhen -> placeOf(e.live() ?: fail(e, "internal error: not a place"))
        else -> fail(e, "internal error: not a place")
    }

    /** What evaluating the way to an object does besides finding it: null checks, and an early `return` as in `x ?: return`. (Lean: `refer`.) */
    private fun refer(e: IrExpression, out: Out, env: Env) {
        when (e) {
            is IrTypeOperatorCall -> refer(e.argument, out, env)
            is IrCall -> { refer(e.arguments[0]!!, out, env); if (e.fq() == NOT_NULL) { val (v, t) = read(placeOf(e), e, out, env); if (t.isNullable()) nonNull(v, t, e, out) } }
            is IrContainerExpression -> { var en = env; for (x in e.statements.dropLast(1)) en = stmt(x, out, en); refer(e.statements.last() as IrExpression, out, en) }
            is IrWhen -> { val live = e.live() ?: fail(e, "internal error: not a place"); branches(e.branches, out, env) { x, o, en -> if (x !== live) stmt(x, o, en) }; refer(live, out, env) }
            else -> {}
        }
    }

    private fun fieldType(t: IrType, f: String, at: IrElement): IrType = core.fields(t.nonNull().classOrNull?.owner ?: fail(at, "internal error: not a place")).firstOrNull { it.first == f }?.second ?: fail(at, "property $f is not a primary-constructor property")
    /** The property [f] of the object [o], which has the type [t] without `null`. */
    private fun part(o: Ex, t: IrType, f: String, at: IrElement): Ex {
        val k = t.nonNull().classOrNull?.owner ?: fail(at, "internal error: not a place")
        // The Lean translator writes `o.f`, which is no Lean for a case: a value of a hierarchy has no properties before it is known which
        // case it is. (The frontend means to refuse a `var` in a case, and lets a class that is no data class pass.)
        if (core.root(k) != null) fail(at, "${k.name} is a case of a sealed class and has a 'var', which is only possible in final classes that are not part of a sealed hierarchy")
        fieldType(t, f, at)
        return model.field(k, f, o)
    }

    /** The current object at [p], and its type there. (Lean: `read`.) */
    private fun read(p: Place, at: IrElement, out: Out, env: Env): Pair<Ex, IrType> {
        val own = ownClass(p.root)
        if (own != null) { // `this.f` while the object is being created: the value that `f` was just given
            val f = p.path.firstOrNull() ?: fail(at, "'this' cannot be used before the object is complete")
            return read(ownField(f, at), fieldType(own.defaultType, f, at), p.path.drop(1), at, out)
        }
        val v = rootNames[p.root] ?: fail(at, "nothing is known about this object here, probably because this code can never be reached; if so, remove it"); val t = rootTypes.getValue(p.root)
        val known = (p.root.key as? IrValueSymbol)?.let { env.some[it] }.takeIf { t.isNullable() && p.path.isNotEmpty() }
        return if (known != null) read(known, t.nonNull(), p.path, at, out) else read(Var(v), t, p.path, at, out)
    }
    private fun read(obj: Ex, type: IrType, path: List<String>, at: IrElement, out: Out): Pair<Ex, IrType> {
        var v = obj; var t = type
        for (f in path) {
            if (t.isNullable()) v = nonNull(v, t, at, out)
            // What is read from an object that never changes is the same value in the rest of the function.
            val o = v; v = part(o, t, f, at).also { if (isFixed(o)) paths += it }; t = fieldType(t, f, at)
        }
        return v to t
    }
    /** [v], an object of the type [from], where one of the type [to] is needed: the two differ in whether they may be `null`. (Lean: `fit`.) */
    private fun fit(v: Ex, from: IrType, to: IrType, at: IrElement, out: Out): Ex = if (from.isNullable() && !to.isNullable()) nonNull(v, from, at, out) else if (!from.isNullable() && to.isNullable()) some(v, to) else v

    /**
     * Puts [value] at the place [p]: the variable of the object gets a new object, built along the path from the parts that stay,
     * with a null check for every part on the way that may be `null`. Each new object has the mark of a value that the code built.
     * (Lean: `write`, `{ o with f := x }`.)
     *
     * Kotlin makes these null checks once, when it finds the object: before the new value is computed, and before a call is given
     * the object. Those checks are written there ([refer], [read]) and are kept, and the flow check lets nothing in between take a
     * part on the way out. So the checks here ask again what is known, as the Lean translator's do: they say nothing new about
     * whether the code returns, and none of them can be the first one that fails.
     */
    private fun write(p: Place, value: Ex, at: IrElement, out: Out) {
        val root = rootNames[p.root] ?: fail(at, "nothing is known about this object here, probably because this code can never be reached; if so, remove it")
        var v: Ex = Var(root); var t = rootTypes.getValue(p.root)
        val outer = p.path.map { f -> if (t.isNullable()) v = nonNull(v, t, at, out); val o = v; val type = t; v = part(o, t, f, at); t = fieldType(t, f, at); o to type }
        val new = p.path.indices.reversed().fold(value) { x, i ->
            val (o, type) = outer[i]
            built(model.update(type.nonNull().classOrNull!!.owner, o, p.path[i], x), type.nonNull()).let { if (type.isNullable()) some(it, type) else it }
        }
        out += Assign(root, new)
    }

    /** `x.f = value` (Lean: `assign`.) */
    private fun assign(e: IrCall, p: IrProperty, out: Out, env: Env): Ex {
        val (target, value) = e.arguments.map { it!! }
        refer(target, out, env)
        val v = expr(value, out, env, p.backingField!!.type)
        write((flow.place[e] ?: placeless(e, "assign to a property of an object")) + p.name.asString(), v, e, out)
        return UNIT_VALUE
    }

    private fun ownClass(r: Root): IrClass? = (beginning.keys + listOfNotNull((fn as? IrConstructor)?.parentAsClass)).firstOrNull { it.thisReceiver?.symbol == r.key }

    /**
     * [at] writes to an object, and [flow] has no place for it: nothing says which variable gets the new object. That is never left
     * out. A lost write is a claim about the object from before it: `Wrap(Counter(5)).d.n == 5` was proved for a class whose initial
     * values lend the counter to a function that counts it up, and so was a null check on a part that the JVM finds empty.
     *
     * There are two kinds of code without places. The initial values of the properties of a class are code of its constructor, which
     * the flow check has read with the flow of the constructor; they are translated into every function that creates an object
     * (see [initialise]), and [flow] is the flow of that function. And code that the flow check never got to, behind a `return` or a
     * `throw`: the Lean translator says for an assignment there that the code cannot be reached, and leaves a call as it is.
     */
    private fun placeless(at: IrElement, does: String): Nothing = fail(at, beginning.keys.lastOrNull()?.let { "an initial value of a property cannot $does: this is not supported yet; make the change in the function that creates the ${it.name}" } ?: "this code cannot be reached")

    /** A parameter that is only read. It never changes during the function, so facts about it can be kept like those about immutable values. */
    private fun constant(v: IrGetValue): IrValueSymbol? =
        if (!core.isMutable(v.type)) v.symbol.takeIf { immutable(it) } else flow.place[v]?.takeIf { it.path.isEmpty() }?.root?.key?.let { k -> params.firstOrNull { it.mode == Mode.READ && (it.at as? IrValueParameter)?.symbol == k } }?.let { (it.at as IrValueParameter).symbol }

    /**
     * Calls and assignments that change something, apart from [e] itself. If there are any, what was read before has to be written down:
     * a tree that reads a `var` must not be used behind a statement that assigns it.
     */
    private fun changesInside(e: IrElement): Boolean = elements(e).any { c -> c !== e && changes(c) }
    private fun changes(c: IrElement) = c is IrSetValue || c is IrCall && (core.isSetter(c) || c.symbol.owner in core.functions && c.symbol.owner.parameters.any { core.mode(c.symbol.owner, it) == Mode.CHANGE })
    private var snapshots = false
    private fun <R> snapshots(e: IrElement, body: () -> R): R { val old = snapshots; snapshots = old || changesInside(e); try { return body() } finally { snapshots = old } }
    /** The value [v] of something that can be assigned, fixed at the place where Kotlin reads it. */
    private fun snapshot(v: Ex, type: Ty, out: Out): Ex { if (!snapshots) return v; val x = fresh.temp(); out += Local(x, type, v); return Var(x) }

    private fun <R> scope(body: () -> R): R { val n = mutable.size; try { return body() } finally { while (mutable.size > n) mutable.removeAt(mutable.lastIndex) } }
    /**
     * The statements of the block [e], whoever walks them: at its end the `var`s that it declares are gone, and no loop behind it has
     * to keep anything for them. Without this, a loop claimed the class invariant of a `var` of a block that had ended, also of one
     * in a branch that was not taken, where the variable never got a value: `val a = if (c) { var m = Lim(1); ... } else 0` and a
     * loop behind it was rejected with `init check of m`. (The Lean translator cuts the list where this one did, only at the
     * branches that are statements and at the bodies of loops, and names a variable that Lean does not know.) What a composite
     * declares belongs to the code around it.
     */
    private fun <R> scoped(e: IrContainerExpression, body: () -> R): R = if (e is IrComposite) body() else scope(body)

    private fun body(e: IrExpression, out: Out, env: Env) { scope { stmt(e, out, env) } }

    /** A value behind a place that the code never gets past: some value of the type, which nothing is known about. */
    private fun dead(type: IrType, at: IrElement, out: Out): Ex {
        if (type.isUnit()) return UNIT_VALUE
        if (type.isNothing()) notYet(at, "an expression that never has a value, where a value is used")
        return Var(fresh.temp().also { out += Local(it, ty(type, at)) })
    }

    /** The `val`s of the type Nothing whose value is `x!!`: the check of `x!!` is all that is written for them, and no way gets past it. */
    private val unborn = HashSet<IrValueSymbol>()

    /**
     * What [e] does, where its value is asked for and its type says that it never has one (Nothing): a condition, a number.
     * `x!!` has its check under the name that it has wherever it is a value (see [call]; as a statement it is named after the
     * function, and the Lean translator has both names too). A `return`, `break` or `continue` is a statement or a branch and
     * nothing else: as a value it is refused, with the words of [raw] and of the Lean translator. Everything else is what it is as
     * a statement, which ends every way through it: see [stmt] for an `if` with a branch that would have a value.
     */
    private fun never(e: IrExpression, out: Out, env: Env) {
        if (e is IrReturn || e is IrBreakContinue || e is IrCall && e.fq() == NOT_NULL && !e.arguments[0]!!.type.isNullableNothing()) expr(e, out, env, e.type) else stmt(e, out, env)
    }

    private fun stmt(s: IrStatement, out: Out, env: Env): Env {
        when (s) {
            is IrVariable -> {
                val init = s.initializer ?: fail(s, "variables must be initialised at their declaration")
                // A name for a part of an object is no variable: every use of it is translated to the place that it stands for.
                if (s in flow.names) { refer(init, out, env); return env }
                if (init is IrGetValue && !s.isVar && !core.isMutable(s.type) && immutable(init.symbol) && init.type == s.type) { alias[s.symbol] = init.symbol; return env }
                // An `if` or `when` that never has a value, for a variable of the type Nothing: the Lean translator writes it, and fails at the type of the variable.
                if (s.type.isNothing() && (init is IrWhen || init is IrContainerExpression && init.statements.lastOrNull() is IrWhen)) { snapshots(init) { stmt(init, out, env) }; ty(s.type, s) }
                // `val n = x!!` where the compiler takes `x` for null: the check of `x!!`, which no way gets past, and no variable (see
                // `expr` for what reads it). The Lean translator has no error at such a variable either.
                if (s.type.isNothing() && init is IrCall && init.fq() == NOT_NULL && !init.arguments[0]!!.type.isNullableNothing()) { snapshots(init) { never(init, out, env) }; unborn += s.symbol; return env }
                // The same for every other value of such a variable (`val n: Nothing = error("no")`): refused at its type, which is none of the
                // core. But not for the call of a function of the core: that function is refused where it is declared, for its type, and
                // the Lean translator has no second error at the variable (see below).
                if (s.type.isNothing() && !(init is IrCall && init.symbol.owner in core.functions)) ty(s.type, s)
                val v = snapshots(init) { expr(init, out, env, s.type) }
                if (core.isMutable(s.type)) {
                    // An object of its own: one variable for the whole object, which every change of a part assigns anew, also for a `val`.
                    val n = fresh.local(s.name.asString().replace("tmp\\d+_".toRegex(), "").replace("<this>", "self")); own(Root(s.symbol), n, s.type); mayBreak(n, s.type, s, s.name.asString())
                    assigned += n
                    // The value is a call whose contract could not be written (see `call`), which is reported at the called function.
                    if (v != Var("broken\$")) out += Local(n, model.type(s.type, s), v)
                    return env
                }
                val n = fresh.local(s.name.asString().replace("tmp\\d+_".toRegex(), "").replace("<this>", "self"))
                names[s.symbol] = n
                if (s.isVar) assigned += n
                // The value is a call whose contract could not be written (see `call`), which is reported at the called function. The Lean
                // translator does not ask for the type of a `val` that one call gives its value (catalog G.2.21): it has no second error here.
                if (!s.isVar && v == Var("broken\$")) return env
                val type = ty(s.type, s)
                if (s.isVar) model.invariant(s.type, Var(n), fresh)?.let { mutable += Clause(loc(s, "init check of ${s.name}"), it) }
                out += Local(n, type, v)
            }
            is IrSetValue -> {
                val v = snapshots(s.value) { expr(s.value, out, env, s.symbol.owner.type) }
                if (core.isMutable(s.symbol.owner.type)) out += Assign(rootNames[Root(s.symbol)] ?: fail(s, "nothing is known about this object here, probably because this code can never be reached; if so, remove it"), v)
                else out += Assign(nameOf(s.symbol, s), v)
            }
            is IrReturn -> {
                if (s.returnTargetSymbol != fn.symbol) fail(s, "return from a lambda is outside the core subset")
                snapshots(s.value) { returning(s.value, out, env) }
            }
            is IrWhen -> {
                // The forms that narrow a value for the rest of the block: `if (x == null) return ...`, `if (x !is A) return ...`.
                val b = s.branches.singleOrNull()
                val alternatives = b?.takeIf { diverges(it.result) && elements(it.result).none { e -> e is IrVariable || e is IrLoop || e is IrFunctionExpression } }?.let { alternatives(it.condition) }
                // `if (x == null || y == null) return ...` is the same as two checks one after the other. Written like this, both are known afterwards.
                if (alternatives != null && alternatives.size in 2..4 && alternatives.any { test(it)?.isNull == true || nullTest(it) != null }) {
                    var en = env
                    for (c in alternatives) en = stmt(IrWhenImpl(s.startOffset, s.endOffset, s.type, s.origin, listOf(IrBranchImpl(b.startOffset, b.endOffset, c, b.result))), out, en)
                    return en
                }
                val m = b?.let { test(it.condition) }
                if (b != null && m != null && diverges(b.result) && (m.isNull || m.notIs != null)) {
                    val alternative = out.child(); stmt(b.result, alternative, env)
                    val x = Var(nameOf(m.symbol, s)); val key = canon(m.symbol)
                    if (m.isNull) {
                        out += Branch(Not(isSome(x)), alternative.statements)
                        return env.copy(some = env.some + (key to inside(x, key.owner.type)))
                    }
                    out += Branch(Not(model.isCase(m.notIs!!, x)), alternative.statements)
                    return env.copy(views = env.views + (key to (m.notIs to pattern(m.notIs, x, key, s, out))))
                }
                // The same for a value that is read from another one and never changes, such as `x.next`.
                if (b != null && diverges(b.result)) nullTest(b.condition)?.let { x ->
                    val scratch = out.child(); val v = expr(x, scratch, env, x.type)
                    if (scratch.statements.isEmpty() && isFixed(v) && out.held(v) == null) {
                        val leaves = out.child(); stmt(b.result, leaves, env)
                        out += Branch(Not(isSome(v)), leaves.statements)
                        // The Lean translator has a null check of its own here, which this branch has just made true.
                        out += check(isSome(v), loc(b, "null check"), kept = true, runtime = true)
                        out.checked[v] = inside(v, x.type).also { paths += it }
                        return env
                    }
                }
                // The conditions are evaluated before the branches, which are statements of their own.
                branches(s.branches, out, env) { e, o, en ->
                    // `if (x == null) x ?: return 1`: Kotlin knows that the branch with the value of x is never taken, and here it has to be proved.
                    if (s.type.isNothing() && !diverges(e)) { scope { stmt(e, o, en) }; o += unreachable(loc(e, "a value that cannot exist")) } else body(e, o, en)
                }
            }
            is IrWhileLoop -> loop(s, out, env)
            is IrDoWhileLoop -> fail(s, "do-while loops are not supported yet")
            is IrBreakContinue -> {
                // A jump has the checks of the innermost loop, and its way through the round ends with them.
                val l = loops.lastOrNull()?.takeIf { it.loop == s.loop } ?: fail(s, "leaving an outer loop is not supported yet; use a variable, or a function of its own with 'return'")
                if (s is IrBreak) out += l.left else { l.counter?.let { out.statements += it }; out += l.next }
                out += Assume(FALSE)
            }
            is IrThrow -> out += unreachable(loc(s, "throw"))
            is IrTypeOperatorCall -> if (s.operator == IrTypeOperator.IMPLICIT_COERCION_TO_UNIT) return stmt(s.argument, out, env) else snapshots(s) { expr(s, out, env, s.type) }
            is IrContainerExpression -> {
                if (s.origin == IrStatementOrigin.FOR_LOOP) { forLoop(s, out, env); return env }
                var en = env
                scoped(s) { for (x in s.statements) en = stmt(x, out, en) }
                return if (s.origin == null) env else en
            }
            is IrCall -> {
                if (s.specCall() != null) fail(s, "contract clauses must come first in the function or loop body")
                snapshots(s) { when {
                    s.type.isNothing() && s.symbol.owner !in core.functions -> impossible(s, s.symbol.owner.name.asString(), out)
                    s.fq() == "kotlin.require" || s.fq() == "kotlin.check" -> { val holds = cond(s.arguments[0]!!, out, env); out += check(holds, loc(s, s.symbol.owner.name.asString()), kept = true, runtime = true) }
                    else -> expr(s, out, env, s.type)
                } }
            }
            // Not an object: a statement that only names one makes the JVM run the code of its class, and that of an object from outside
            // of the core is checked by nobody. `Side; return 1` was proved and threw an ExceptionInInitializerError. It is a value like
            // everywhere else (`raw`): a case of the core or `Unit`, or it is refused. (The Lean translator leaves the statement out.)
            is IrGetValue, is IrConst -> {}
            is IrExpression -> snapshots(s) { expr(s, out, env, s.type) }
            else -> fail(s, "${s::class.simpleName} is outside the core subset")
        }
        return env
    }

    private fun returning(e: IrExpression, out: Out, env: Env) {
        when {
            // `return (x ?: return 7)` where the compiler takes `x` for null: an `if` that never has a value returns none. The statement
            // has the check for a branch that would have one (see `expr`; without this the branch returned the value of `x`).
            e is IrWhen && e.type.isNothing() -> stmt(e, out, env)
            e is IrWhen && e.origin != IrStatementOrigin.ANDAND && e.origin != IrStatementOrigin.OROR -> branches(e.branches, out, env) { x, o, en -> returning(x, o, en) }
            e is IrContainerExpression && e.statements.isNotEmpty() -> scoped(e) {
                var en = env
                for (x in e.statements.dropLast(1)) en = stmt(x, out, en)
                val last = e.statements.last()
                if (last is IrExpression) returning(last, out, en) else stmt(last, out, en)
            }
            diverges(e) -> stmt(e, out, env)
            else -> {
                val v = expr(e, out, env, fn.returnType)
                if (!unit) out += Assign(RESULT, v)
                out += Return
            }
        }
    }

    // ---------------------------------------------------------------- branching

    private class Test(val symbol: IrValueSymbol, val isA: IrClass? = null, val notIs: IrClass? = null, val isNull: Boolean = false, val notNull: Boolean = false)

    /** A condition that says which case a value is, or whether it is null: the branches then know more about the value. */
    private fun test(c: IrExpression): Test? {
        if (c is IrTypeOperatorCall && (c.operator == IrTypeOperator.INSTANCEOF || c.operator == IrTypeOperator.NOT_INSTANCEOF)) {
            val v = c.argument as? IrGetValue ?: return null
            val k = c.typeOperand.classOrNull?.owner ?: return null
            if (!immutable(v.symbol) || core.isMutable(v.type) || core.root(k) == null || v.type.isNullable()) return null
            return if (c.operator == IrTypeOperator.INSTANCEOF) Test(v.symbol, isA = k) else Test(v.symbol, notIs = k)
        }
        if (c is IrCall && c.fq() == EQUALS) {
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
    private fun nullTest(c: IrExpression): IrExpression? = (c as? IrCall)?.takeIf { it.fq() == EQUALS }?.let { e ->
        val (a, b) = e.arguments.map { it!! }; (if (b.isNull()) a else if (a.isNull()) b else null)?.takeIf { it.type.isNullable() && !it.isNull() } }

    /**
     * `if`/`when`: the first branch whose condition holds. The statements of the first condition are written in front of the branch,
     * those of a later one where the conditions before it have failed. The first branch is the first side of the [Branch]: the report
     * of the checks follows it first, as Lean's does.
     */
    private fun branches(bs: List<IrBranch>, out: Out, env: Env, leaf: (IrExpression, Out, Env) -> Unit) {
        if (bs.isEmpty()) return
        val b = bs.first(); val rest = bs.drop(1)
        if (b.condition.isTrue()) { leaf(b.result, out, env); return }
        val m = test(b.condition)
        if (m != null) { narrowing(m, bs, out, env, leaf); return }
        val c = snapshots(b.condition) { cond(b.condition, out, env) }
        val then = out.child(); leaf(b.result, then, env)
        enumSubject = enumTest(b.condition)
        val otherwise = out.child(); if (rest.isNotEmpty()) branches(rest, otherwise, env, leaf)
        out += Branch(c, then.statements, otherwise.statements)
    }

    private fun enumTest(c: IrExpression): IrGetValue? = c.calls().firstOrNull { it.fq() == EQUALS && it.arguments[1] is IrGetEnumValue }?.arguments?.get(0) as? IrGetValue
    /** A place that the code must not get to. */
    private fun impossible(at: IrExpression, what: String, out: Out) {
        // Behind a `when` over every constant of an enum, the Lean translator tells its prover that the value is one of the constants
        // (`Kt.known (E.all' x)` for the value of [enumSubject]). Here nothing has to be said: enum values are compared by their
        // numbers, and wherever the number of a value is named, the prover knows that it is the number of a constant.
        out += unreachable(loc(at, what))
    }

    /** `if`/`when` as a value: a variable that every branch which has a value assigns. */
    private fun valueOf(bs: List<IrBranch>, at: IrElement, out: Out, env: Env, expected: IrType): Ex {
        if (expected.isNothing()) notYet(at, "an 'if' or 'when' that never has a value, where a value is used")
        val t = if (expected.isUnit()) null else fresh.temp().also { out += Local(it, ty(expected, at)) }
        branches(bs, out, env) { e, o, en -> if (diverges(e)) stmt(e, o, en) else { val v = expr(e, o, en, expected); if (t != null) o += Assign(t, v) } }
        return if (t == null) UNIT_VALUE else Var(t)
    }

    // ---------------------------------------------------------------- expressions

    /** A condition. What its parts do besides having a value (checks, calls, assignments) is written to [out] in the order of Kotlin. */
    private fun cond(e: IrExpression, out: Out, env: Env): Ex {
        // A condition that never has a value (`if (error("no")) ..`): what it does are statements, the JVM never gets past them, and so
        // it is no matter which answer the code behind them is given. (The Lean translator writes the call, and Lean takes it.)
        if (e.type.isNothing()) { never(e, out, env); return FALSE }
        if (e is IrCall) {
            val fq = e.fq()
            if (fq == "kotlin.Boolean.not") return Not(cond(e.arguments[0]!!, out, env))
            comparison(e)?.let { (op, a, b) -> val x = math(a, out, env); val y = math(b, out, env); return Op(op, x, y) }
            range(e)?.let {
                // Kotlin computes the three numbers in an order of its own, which is not that of the Lean translator. Where no number changes anything, every order gives the same values.
                if (listOf(it.x, it.low, it.high).any { n -> elements(n).any { c -> changes(c) } }) fail(e, "a range test with a part that changes a variable or an object is not supported: compute that part before the test, and keep it in a 'val'")
                val a = math(it.low, out, env); val b = math(it.high, out, env); val x = math(it.x, out, env)
                return Op(Bin.AND, Op(Bin.LE, a, x), Op(if (it.open) Bin.LT else Bin.LE, x, b))
            }
            if (fq == EQUALS) return equality(e, out, env)
        }
        if (e is IrWhen && (e.origin == IrStatementOrigin.ANDAND || e.origin == IrStatementOrigin.OROR)) {
            val and = e.origin == IrStatementOrigin.ANDAND
            val rhs = if (and) e.branches[0].result else e.branches[1].result
            val l = cond(e.branches[0].condition, out, env)
            val right = out.child(); val r = cond(rhs, right, env)
            if (right.statements.isEmpty()) return Op(if (and) Bin.AND else Bin.OR, l, r)
            // The right side does something, and Kotlin only gets to it if the left side does not decide: a branch of its own.
            val t = fresh.temp(); out += Local(t, Ty.BOOL); right += Assign(t, r)
            out += if (and) Branch(l, right.statements, listOf(Assign(t, FALSE))) else Branch(l, listOf(Assign(t, TRUE)), right.statements)
            return Var(t)
        }
        if (e is IrTypeOperatorCall && e.operator == IrTypeOperator.INSTANCEOF) return instance(e, expr(e.argument, out, env, e.argument.type))
        if (e is IrTypeOperatorCall && e.operator == IrTypeOperator.NOT_INSTANCEOF) return Not(instance(e, expr(e.argument, out, env, e.argument.type)))
        return expr(e, out, env, e.type)
    }

    private fun comparison(e: IrCall): Triple<Bin, IrExpression, IrExpression>? {
        // By the whole name: a function `less` of a program without a package was once taken for the compiler's comparison.
        val name = e.fq(); val op = (if (name.startsWith(IR)) compare[name.removePrefix(IR)] else null) ?: return null
        val a = e.arguments[0]!!; val b = e.arguments[1]!!
        if (a is IrCall && libraryCompare(a) && b is IrConst && b.value == 0) {
            a.arguments.firstOrNull { it != null && !it.type.isInt() && !it.type.isLong() }?.let { fail(e, "only Int and Long can be compared with ${mapOf(Bin.LT to "<", Bin.LE to "≤", Bin.GT to ">", Bin.GE to "≥").getValue(op)}") }
            // Only the compareTo of Kotlin's own numbers is the comparison. One of the program is called like any other function: the
            // Lean translator takes it for the comparison too, and proves `(compareTo(x, y) < 0) == (x < y)` for one that returns 0.
            if (a.fq() == "kotlin.Int.compareTo" || a.fq() == "kotlin.Long.compareTo") return Triple(op, a.arguments[0]!!, a.arguments[1]!!)
        }
        return Triple(op, a, b)
    }

    /**
     * Is [e] the call of a `compareTo` that Kotlin's library declares: the one of a number or a String, or the one that an enum class
     * of the program has from `Enum`? Only such a call is what the compiler writes for `<`. A `compareTo` that the program declares
     * is a function like any other, whatever it takes: by the end of the name alone, `compareTo(a: Box, b: Box) < 0` was refused
     * with the words about `<`. (The Lean translator refuses it so.)
     */
    private fun libraryCompare(e: IrCall): Boolean = e.symbol.owner.let { f -> f.name.asString() == "compareTo" && (f.resolveFakeOverride() ?: f).library() != null }

    /** `x in a..b`, `x in a until b`: the bounds, and whether the upper one is excluded. */
    private class Range(val x: IrExpression, val low: IrExpression, val high: IrExpression, val open: Boolean)
    private fun range(e: IrExpression): Range? {
        // Only a `contains` of Kotlin's ranges: `operator fun IntRange.contains(x: Long) = false` of a program was once taken for the test.
        if (e !is IrCall || e.symbol.owner.name.asString() != "contains" || !e.fq().startsWith("kotlin.ranges.")) return null
        val r = e.arguments[0] as? IrCall ?: return null; val x = e.arguments[1] ?: return null
        val open = when (r.fq()) { "kotlin.Int.rangeTo", "kotlin.Long.rangeTo" -> false; "kotlin.ranges.until", "kotlin.Int.rangeUntil", "kotlin.Long.rangeUntil" -> true; else -> return null }
        return Range(x, r.arguments[0]!!, r.arguments[1]!!, open).takeIf { listOf(it.x, it.low, it.high).all { n -> !n.type.isNullable() && numeric(n.type) } }
    }

    private fun equality(e: IrCall, out: Out, env: Env): Ex {
        val a = e.arguments[0]!!; val b = e.arguments[1]!!
        if (a.isNull() && b.isNull()) return TRUE
        if (a.isNull() || b.isNull()) {
            val x = if (a.isNull()) b else a; val v = expr(x, out, env, x.type)
            return if (x.type.isNullable()) Not(isSome(v)) else FALSE // a smart cast has already excluded null
        }
        if (!a.type.isNullable() && !b.type.isNullable() && numeric(a.type) && numeric(b.type)) { val x = math(a, out, env); val y = math(b, out, env); return x eq y }
        val t = if (a.type.isNullable() || b.type.isNullable()) a.type.makeNullable() else a.type
        neverCompared(a, b)
        ty(a.type, a); ty(b.type, b)
        val x = expr(a, out, env, t); val y = expr(b, out, env, t)
        return model.equal(t, x, y)
    }

    /** [v], a value of the Kotlin type [type], as a number without bounds. */
    private fun toInt(v: Ex, type: IrType, at: IrElement): Ex = type.nonNull().let { if (it.isInt()) App("i32", v) else if (it.isLong()) App("i64", v) else fail(at, "internal error: a value of the type ${type.render()} is read as a number") }
    private fun mk(long: Boolean, n: Ex): Ex = App(if (long) "mk64" else "mk32", n)

    private fun math(e: IrExpression, out: Out, env: Env): Ex = literal(e)?.let { Num(it) }
        // A number that never exists (`x!! + 1` where the compiler takes `x` for null): what the expression does, and then any
        // number, which no way gets to. (This was an internal error, "a value of the type kotlin.Nothing is read as a number", for a
        // program that the Lean backend proves.)
        ?: if (e.type.isNothing()) { never(e, out, env); Var(fresh.temp().also { out += Local(it, Ty.INT) }) }
        else toInt(expr(e, out, env, e.type.nonNull()), e.type, e)

    private fun literal(e: IrExpression): BigInteger? = when {
        e is IrConst && (e.kind == IrConstKind.Int || e.kind == IrConstKind.Long) -> BigInteger(e.value.toString())
        e is IrCall && (e.fq() == "kotlin.Int.toLong" || e.fq() == "kotlin.Number.toLong") -> literal(e.arguments[0]!!)
        // By the whole name: any property with `Companion` and `_VALUE` in its name was once read as one of these four numbers.
        e is IrCall && e.origin == IrStatementOrigin.GET_PROPERTY && e.fq() in limits -> limits.getValue(e.fq())
        else -> null
    }

    private fun coerce(v: Ex, from: IrType, to: IrType, e: IrExpression, out: Out, env: Env): Ex {
        sameFunction(from, to, e)
        return when {
            from.isNullable() && !to.isNullable() && !from.isNullableNothing() ->
                (e as? IrGetValue)?.let { constant(it) }?.let { env.some[canon(it)] } ?: nonNull(v, from, e, out)
            !from.isNullable() && to.isNullable() && !from.isNothing() && !to.isAny() && !to.isNullableAny() -> some(v, to)
            else -> v
        }
    }

    /** The value of [e] as one of the type [expected]. A type with one value has that value, whatever the code does to get to it: see `ViperModel.single`. */
    private fun expr(e: IrExpression, out: Out, env: Env, expected: IrType): Ex {
        // A `val` that never got a value, read (also under another name, `val m = n`): any value of the type that is asked for, which no way gets to.
        if (e is IrGetValue && canon(e.symbol) in unborn) return dead(expected, e, out)
        val from = typeOf(e, expected); val v = raw(e, out, env, expected)
        // What never has a value for the compiler (its type is Nothing) gives none to the code around it, whatever was written for
        // it. The compiler takes `x ?: return 7` for such an expression where it takes `x` for null, and it believes that from a
        // `contract { }` too, which nobody checks: the JVM then throws a ClassCastException where it gets a value all the same.
        // `val y: Int = x ?: return 7` behind such a contract was read as the value of `x`, and the function was proved. (The Lean
        // translator proves it.) The same `if` as a statement has this check for its branch, see `stmt`.
        if (e.type.isNothing()) out += unreachable(loc(e, "a value that cannot exist"))
        return coerce(model.single(from) ?: v, from, expected, e, out, env).let { model.single(expected) ?: it }
    }
    /** `when`/blocks already coerce their leaves to the expected type. */
    private fun typeOf(e: IrExpression, expected: IrType) = when (e) {
        is IrWhen -> if (e.origin == IrStatementOrigin.ANDAND || e.origin == IrStatementOrigin.OROR) e.type else expected
        is IrContainerExpression -> expected
        else -> e.type
    }

    private fun raw(e: IrExpression, out: Out, env: Env, expected: IrType): Ex {
        literal(e)?.let { n -> return when (ty(e.type, e)) { Ty.I32 -> mk(false, Num(n)); Ty.I64 -> mk(true, Num(n)); else -> notYet(e, "a number of the type ${e.type.render()}") } }
        return when (e) {
            is IrConst -> when (e.kind) {
                IrConstKind.Boolean -> Truth(e.value as Boolean)
                // `null` where a value that is not `null` is needed is one of the ways through an `if`, a `when` or a safe call that `!!` stands behind: the code throws there.
                IrConstKind.Null -> if (expected.isNullable()) nul(expected, e) else { out += unreachable(loc(e, "null check")); dead(expected, e, out) }
                IrConstKind.String -> string(e)
                else -> fail(e, "${e.kind} literals are outside the core subset")
            }
            // The object as it is now, written down if something later in this statement can change it: its variable is assigned with every change.
            is IrGetValue -> if (core.isMutable(e.type)) read(placeOf(e), e, out, env).let { (v, t) -> fit(v, t, e.type, e, out) }.let { v -> if (isFixed(v)) v else snapshot(v, model.type(e.type, e), out) } else nameOf(e.symbol, e).let { n ->
                val type = ty(e.symbol.owner.type, e)
                if (e.type.isUnit()) UNIT_VALUE else if (immutable(e.symbol)) Var(n) else snapshot(Var(n), type, out) }
            is IrGetObjectValue -> core.root(e.symbol.owner)?.let { model.construct(e.symbol.owner, emptyList()) } ?: if (e.type.isUnit()) UNIT_VALUE else fail(e, "object ${e.symbol.owner.name} is not a core value")
            is IrGetEnumValue -> { model.type(e.type, e); model.constant(e.symbol.owner) }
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
                IrTypeOperator.NOT_INSTANCEOF -> Not(instance(e, expr(e.argument, out, env, e.argument.type)))
                IrTypeOperator.IMPLICIT_CAST -> { ty(e.typeOperand, e); cast(e, expr(e.argument, out, env, if (e.typeOperand.isNullable()) e.argument.type else e.argument.type.nonNull()), out, env) }
                // A value that is dropped where Unit is wanted (`val u: Unit = run { one() }`): the JVM computes it, with all
                // that can go wrong on the way, and throws it away. The Lean translator refuses this with the message about `as` below,
                // in a program that has none. (As a statement it is translated in `stmt`.)
                IrTypeOperator.IMPLICIT_COERCION_TO_UNIT -> { expr(e.argument, out, env, e.argument.type); UNIT_VALUE }
                else -> fail(e, "'as' casts are outside the core subset; use 'is' and a smart cast")
            }
            is IrWhen -> if (e.origin == IrStatementOrigin.ANDAND || e.origin == IrStatementOrigin.OROR) cond(e, out, env) else valueOf(e.branches, e, out, env, expected)
            is IrContainerExpression -> scoped(e) {
                var en = env
                for (s in e.statements.dropLast(1)) en = stmt(s, out, en)
                expr(e.statements.lastOrNull() as? IrExpression ?: fail(e, "block without a value"), out, en, expected)
            }
            is IrCall -> call(e, out, env, expected)
            is IrThrow -> { out += unreachable(loc(e, "throw")); dead(expected, e, out) }
            is IrFunctionExpression, is IrFunctionReference -> fail(e, "function values are outside the core subset")
            is IrStringConcatenation -> fail(e, "strings are outside the core subset")
            else -> fail(e, "${e::class.simpleName} is outside the core subset")
        }
    }

    // ---------------------------------------------------------------- casts that the compiler writes

    /**
     * A cast that the compiler has put in because it takes the value for one case of its hierarchy: [e] is the cast, [v] the value.
     * The JVM runs the cast, and it throws for a value of another case. So it has a check, the one of a property that is read through
     * such a cast, with that one's label. The Lean translator writes none, and neither did this one: the compiler knows the case from
     * a test in the code, and then the claim follows from the way that leads here. But it also believes what the `contract { }` of a
     * function says, and nobody checks that. With `contract { returns(true) implies (s is Circle) }` on a function that returns true
     * for every shape, `Holder(s)` behind `if (isCircle(s))` was proved, and threw a ClassCastException for a square.
     *
     * No check for a value that a branch has shown to be this case (the branch is on this very claim), none where the value has
     * the type of the case already, and none where a property is read through the cast: `fieldsOf` writes that one, at the property.
     */
    private fun cast(e: IrTypeOperatorCall, v: Ex, out: Out, env: Env): Ex {
        val k = e.typeOperand.classOrNull?.owner?.takeIf { core.root(it) != null } ?: return v
        if (e === through || e.argument.type.classOrNull?.owner == k || model.single(e.argument.type.nonNull()) != null) return v
        val value = generateSequence(e.argument) { (it as? IrTypeOperatorCall)?.takeIf { t -> t.operator == IrTypeOperator.IMPLICIT_CAST }?.argument }.last()
        if ((value as? IrGetValue)?.let { env.views[canon(it.symbol)] }?.first == k) return v
        // A cast from `Shape?` to `Circle?` leaves `null` as it is.
        val optional = e.typeOperand.isNullable() && e.argument.type.isNullable()
        out += check(if (optional) Op(Bin.OR, Not(isSome(v)), model.isCase(k, inside(v, e.argument.type))) else model.isCase(k, v), loc(e, "smart cast"), kept = true, runtime = true)
        return v
    }

    /** The cast that a property is being read through. */
    private var through: IrExpression? = null
    private fun <R> readThrough(recv: IrExpression, body: () -> R): R { val old = through; through = recv; try { return body() } finally { through = old } }

    // ---------------------------------------------------------------- the labels of the checks

    /**
     * A label as the tree layer takes it. A name with a line separator in it (Kotlin takes U+2028 between backticks) makes a label
     * that is none for the tree layer, and none for the Lean checker either: that one reports such a check as an obligation of the
     * function that is being proved, at its first line. So does every check that is written here. A clause keeps its label as it
     * is, because the function that checks it may be another one.
     */
    fun legible(loc: String): String = if (spot(loc) == null) "$place obligation" else loc
    private fun check(claim: Ex, loc: String, kept: Boolean, runtime: Boolean): Check = korrekt.viper.translator.check(claim, legible(loc), kept, runtime)
    private fun unreachable(loc: String): Unreachable = korrekt.viper.translator.unreachable(legible(loc))

    // ---------------------------------------------------------------- values that are more than a number: null, strings, cases, objects

    private fun isSome(v: Ex): Ex = App("isSome", v)
    /** What is in [v], a value of the type [type] that is not `null`. */
    private fun inside(v: Ex, type: IrType): Ex = model.single(type.nonNull()) ?: App("get", v)
    /**
     * [v], a value of the type [type] that the code builds, with the mark that lets the proof compute a recursive function on it
     * (see `Proofs.atBuiltValues`). Only objects are marked: no function is recursive over the size of anything else. Marks are
     * for the statements of a method and the claims written there; a fact takes them out (`unmarked`).
     */
    private fun built(v: Ex, type: IrType): Ex = if (model.size(type, v) != null) Mark(v) else v
    /** [v] as a value of the type [to], which may be `null`. */
    private fun some(v: Ex, to: IrType): Ex = built(App("some", v), to)
    /** `null`. Its Viper type is always written: nothing else says of which type it is. */
    private fun nul(type: IrType, at: IrElement): Ex {
        // The Lean translator writes `none` and fails where the type of the variable is written. An expression of this type is no other value.
        if (type.isNullableNothing()) return App("nul")
        return App("nul", emptyList(), ty(type, at).takeIf { it.name == "Opt" } ?: fail(at, "internal error: null as a value of the type ${type.render()}"))
    }

    private fun string(e: IrConst): Ex {
        val s = e.value as String
        if (s.any { it.isSurrogate() || it.isISOControl() }) fail(e, "string literals in the core may not contain control characters or surrogates")
        return model.string(s)
    }

    /** `x is K`, for the value [v] of `x`. */
    private fun instance(e: IrTypeOperatorCall, v: Ex): Ex {
        val k = e.typeOperand.classOrNull?.owner ?: fail(e, "type test against ${e.typeOperand.render()}")
        if (core.root(k) == null) { if (e.argument.type.nonNull() == e.typeOperand && e.argument.type.isNullable()) return isSome(v); fail(e, "type test against ${k.name}") }
        if (e.argument.type.isNullable()) fail(e, "type test on a nullable sealed value is not supported yet; test for null first")
        return model.isCase(k, v)
    }

    /** The variables that are assigned again: every `var`. A value that is read from one of them may be another one later. */
    private val assigned = HashSet<String>()
    /** Values that are the same in the rest of the function: what is read from a variable that is never assigned again. Only asked, never listed. */
    private val paths = HashSet<Ex>()
    /** Is [v] a variable, or something read from one, that means the same in the rest of the function? Only then can a fact about it be kept. */
    private fun isFixed(v: Ex) = v is Var && v.name !in assigned || v in paths

    /**
     * The value in [v], which has the type [type] and may be `null`: the check that it is not, and what is in it. For a value that
     * never changes the check is written once, and what follows it in the same block knows. (Lean: `nonNull`, with `remembered`.)
     */
    private fun nonNull(v: Ex, type: IrType, at: IrElement, out: Out): Ex = out.held(v) ?: run {
        out += check(isSome(v), loc(at, "null check"), kept = true, runtime = true)
        inside(v, type).also { if (isFixed(v)) { out.checked[v] = it; paths += it } }
    }

    /**
     * What a branch knows about the value [x] of the variable [symbol] when it is the case [k]: its properties, each one written
     * down under a name of its own. The Lean translator binds these names with a pattern; here they are what shows the prover
     * that the value is made of its properties, as it sees it there. A `val` that only renames one of them gets a variable of its
     * own here, so there is nothing like the `stable` names of the Lean translator.
     */
    private fun pattern(k: IrClass, x: Ex, symbol: IrValueSymbol, at: IrElement, out: Out): Map<String, Ex> {
        val base = symbol.owner.name.asString().replace("tmp\\d+_".toRegex(), "").replace("<this>", "self")
        return core.fields(k).associate { (f, t) ->
            val v = model.field(k, f, x)
            f to if (model.single(t) != null) v else Var(fresh.local("${base}_$f").also { out += Local(it, model.type(t, at), v) })
        }
    }

    /**
     * A branch on the case of a value or on `null` ([m] is the test of the first of [bs]): each side knows what the test has shown,
     * and reads the value without a check. The sides are in the order of the Lean translator's `match`, which is the order of the report.
     */
    private fun narrowing(m: Test, bs: List<IrBranch>, out: Out, env: Env, leaf: (IrExpression, Out, Env) -> Unit) {
        val b = bs.first(); val rest = bs.drop(1)
        val x = Var(nameOf(m.symbol, b.condition)); val key = canon(m.symbol)
        when {
            m.isA != null -> {
                val root = core.root(m.isA)!!
                val run = bs.takeWhile { c -> test(c.condition)?.let { it.isA != null && canon(it.symbol) == key } == true }
                val others = root.sealedSubclasses.any { s -> run.none { test(it.condition)!!.isA == s.owner } }
                fun arm(i: Int, o: Out) {
                    if (i == run.size) { branches(bs.drop(run.size), o, env, leaf); return }
                    val k = test(run[i].condition)!!.isA!!
                    val then = o.child(); leaf(run[i].result, then, env.copy(views = env.views + (key to (k to pattern(k, x, key, b.condition, then)))))
                    // The last of the cases, when every case has a branch: the value is this case, because it is none of the others.
                    // Nothing behind these branches is translated, as in the Lean translator, where the `match` is complete.
                    if (i == run.lastIndex && !others) { o.statements += then.statements; return }
                    val otherwise = o.child(); arm(i + 1, otherwise)
                    o += Branch(model.isCase(k, x), then.statements, otherwise.statements)
                }
                arm(0, out)
            }
            m.notIs != null -> {
                val then = out.child()
                branches(rest, then, env.copy(views = env.views + (key to (m.notIs to pattern(m.notIs, x, key, b.condition, then)))), leaf)
                // A hierarchy with one case: the value is that case, and the Lean translator writes no other side.
                if (core.root(m.notIs)!!.sealedSubclasses.size <= 1) { out.statements += then.statements; return }
                val otherwise = out.child(); leaf(b.result, otherwise, env)
                out += Branch(model.isCase(m.notIs, x), then.statements, otherwise.statements)
            }
            else -> {
                val known = env.copy(some = env.some + (key to inside(x, key.owner.type)))
                val none = out.child(); if (m.isNull) leaf(b.result, none, env) else branches(rest, none, env, leaf)
                val some = out.child(); if (m.isNull) branches(rest, some, known, leaf) else leaf(b.result, some, known)
                out += Branch(Not(isSome(x)), none.statements, some.statements)
            }
        }
    }

    /** The check that making a [c] from the [values] of its properties does. (Lean: `construct`.) */
    private fun construct(c: IrClass, values: List<Ex>, at: IrElement, out: Out) {
        if (core.requirements(c).isNotEmpty()) out += check(model.own(c, values), loc(at, "init check of ${c.name}"), kept = true, runtime = true)
    }
    private fun constructed(c: IrClass, values: List<Ex>): Ex = built(model.construct(c, values), c.defaultType)

    /** Classes whose constructor is being evaluated, with the properties that have a value already. (Lean: `beginning`.) */
    private val beginning = LinkedHashMap<IrClass, Map<String, Ex>>()
    /**
     * The first values of all properties of a class that may have more of them than its constructor has parameters. (Lean: `initialise`.)
     *
     * These values are code that the JVM runs whenever an object is made, and no statement of this function contains it. So two
     * things that the translation of a statement relies on have to be said for it here:
     * - Whether something in it changes what it has read is asked for each value ([snapshots]): the answer for the statement that
     *   creates the object says nothing about them. (`val s: Int = k.let { var t = it; t - (t++) }` was 1 without this, and 0 on the JVM.)
     * - [flow] has no place for anything in them: the flow check has read them with the flow of the constructor. They are translated
     *   as code that has values and no places: an object that is lent for reading is read, a name for a part is a copy of that part.
     *   That is the same as long as nothing writes to an object, and whatever would is refused ([placeless]): an assignment to a
     *   property, and a call that is lent an object for changing. (The Lean translator leaves the write of such a call out.)
     */
    private fun initialise(k: IrClass, ps: List<IrValueParameter>, arguments: List<Ex>, at: IrElement, out: Out, env: Env): List<Ex> {
        if (k in beginning) fail(at, "creating a ${k.name} creates another ${k.name}, without end")
        // An object that can change as an argument is one that the new object owns from here on: the parameter is the place of that object, which nothing changes while the properties get their values.
        for ((p, v) in ps.zip(arguments)) names[p.symbol] = fresh.local(p.name.asString()).also { out += Local(it, ty(p.type, at), v); if (core.isMutable(p.type)) own(Root(p.symbol), it, p.type) }
        val values = LinkedHashMap<String, Ex>(); beginning[k] = values
        try { for (p in core.properties(k)) p.backingField!!.initializer!!.expression.let { x -> values[p.name.asString()] = snapshots(x) { expr(x, out, env, p.backingField!!.type) } } } finally { beginning.remove(k) }
        return values.values.toList()
    }

    /** How to read the properties of [recv], which has the static type [k] here. (Lean: `fieldsOf`.) */
    private fun fieldsOf(recv: IrExpression, k: IrClass, at: IrExpression, out: Out, env: Env): (String) -> Ex {
        if (isOwnValue(recv)) return { ownField(it, at) }
        // A property of an object that can change is another value after an assignment: only what is read from a value stays what it is.
        fun read(x: Ex): (String) -> Ex = { f -> model.field(k, f, x).also { if (isFixed(x) && !core.isMutable(k)) paths += it } }
        if (core.root(k) == null) return read(expr(recv, out, env, recv.type.nonNull()))
        val value = generateSequence(recv) { (it as? IrTypeOperatorCall)?.takeIf { t -> t.operator == IrTypeOperator.IMPLICIT_CAST }?.argument }.last()
        (value as? IrGetValue)?.let { env.views[canon(it.symbol)] }?.takeIf { it.first == k }?.let { view -> return { view.second.getValue(it) } }
        val x = readThrough(recv) { expr(recv, out, env, recv.type.nonNull()) }
        out += check(model.isCase(k, x), loc(at, "smart cast"), kept = true, runtime = true)
        return read(x)
    }

    /** The claim that [n] is a number of the type, which the code that follows may rely on, and the value of that type. (Lean: `Kt.chk32`, `Kt.chk64`.) */
    private fun checked(long: Boolean, at: IrElement, what: String, n: Ex, out: Out): Ex {
        out += check(inRange(long, n), loc(at, what), kept = true, runtime = true)
        return mk(long, n)
    }

    private fun call(e: IrCall, out: Out, env: Env, expected: IrType): Ex {
        val f = e.symbol.owner; val fq = e.fq(); val op = f.name.asString()
        val prim = fq.removePrefix("kotlin.Int.").removePrefix("kotlin.Long.") != fq
        fun a(i: Int) = e.arguments[i]!!
        if (prim) {
            // The Lean translator writes something that Lean refuses for any other type of the result.
            fun long(): Boolean = if (e.type.isLong()) true else if (e.type.isInt()) false else notYet(e, "arithmetic with a result of the type ${e.type.render()}")
            arith[op]?.let { o -> val x = math(a(0), out, env); val y = math(a(1), out, env); return checked(long(), e, "overflow", Op(o, x, y), out) }
            when (op) {
                "div", "rem" -> {
                    val x = math(a(0), out, env); val y = math(a(1), out, env); val wide = long()
                    // Lean's claims of Kt.div and Kt.rem. Only a division has the case of the smallest number and -1; a remainder is 0 there, as on the JVM.
                    val claim = Op(Bin.AND, y ne ZERO, inRange(wide, x)).let { if (op == "rem") it else Op(Bin.AND, it, Not(Op(Bin.AND, x eq Num(if (wide) MIN64 else MIN32), y eq Num(-1L)))) }
                    out += check(claim, loc(e, "division"), kept = false, runtime = true)
                    val value = App(if (op == "div") "tdiv" else "tmod", x, y)
                    // What the check implies. It is said for this operation only: the quotient of a remainder can be outside of the type.
                    out += Assume(inRange(wide, value))
                    return mk(wide, value)
                }
                "unaryMinus" -> { val x = math(a(0), out, env); return checked(long(), e, "overflow", Op(Bin.SUB, ZERO, x), out) }
                "inc" -> { val x = math(a(0), out, env); return checked(long(), e, "overflow", Op(Bin.ADD, x, Num(1L)), out) }
                "dec" -> { val x = math(a(0), out, env); return checked(long(), e, "overflow", Op(Bin.SUB, x, Num(1L)), out) }
                "unaryPlus" -> return expr(a(0), out, env, e.type)
                "toLong" -> return if (a(0).type.isLong()) expr(a(0), out, env, e.type) else if (a(0).type.isNothing()) mk(true, math(a(0), out, env)) else mk(true, toInt(expr(a(0), out, env, a(0).type), a(0).type, e))
                "toInt" -> return if (a(0).type.isInt()) expr(a(0), out, env, e.type) else checked(false, e, "lossy toInt", math(a(0), out, env), out)
            }
        }
        if (fq == "kotlin.Number.toLong") return mk(true, toInt(expr(a(0), out, env, a(0).type), a(0).type, e))
        if (comparison(e) != null || range(e) != null || fq == EQUALS || fq == "kotlin.Boolean.not") return cond(e, out, env)
        // `x!!` that the compiler gives the type Nothing, though `x` has a type with values: a smart cast has told it that `x` is null
        // (`if (x == null) { val y: Int? = x!! }`), or the `contract { }` of a function has, which nobody checks. The JVM then throws for
        // every value: a NullPointerException for null, and a KotlinNothingValueException for anything else (asked from the JVM, with a
        // function whose contract lies). So the code never gets past it, and its value is not the value of `x`: that one was written
        // here as a number where a number that may be null was declared, which is no Viper, and behind a contract that lies
        // `same(x!!)` was proved to return and threw. (The Lean translator proves that too.) Where a property is read from it
        // (`x!!.n`), a value of the type Nothing is asked for: the code that reads gets some value of the type of `x`, and never runs.
        if (fq == NOT_NULL && e.type.isNothing() && !a(0).type.isNullableNothing()) { expr(a(0), out, env, a(0).type); out += unreachable(loc(e, "null check")); return dead(if (expected.isNothing()) a(0).type.nonNull() else expected, e, out) }
        when (fq) {
            // `null!!` as a value never has one. (As a statement it is a place that the code must not get to, see `stmt`.)
            NOT_NULL -> if (a(0).type.isNullableNothing()) { expr(a(0), out, env, a(0).type); impossible(e, op, out); return dead(expected, e, out) } else return expr(a(0), out, env, a(0).type.nonNull())
            IR + "noWhenBranchMatchedException", "kotlin.internal.throwNoWhenBranchMatchedException", "kotlin.error" -> { impossible(e, op, out); return dead(expected, e, out) }
        }
        val prop = f.correspondingPropertySymbol?.owner
        if (core.isSetter(e)) return assign(e, prop!!, out, env)
        if (prop != null && f == prop.getter && f !in core.functions) {
            // The Lean translator ends with an exception for a property that is in no class.
            val k = f.parent as? IrClass ?: fail(e, "call to $fq, which is not a core function")
            if (k !in core.classes) fail(e, "property ${prop.name} of ${k.kotlinFqName} is outside the core subset")
            if (core.isMutable(k) && !isOwnValue(a(0))) {
                val recv = a(0)
                // The Lean translator writes the name of any property here, and Lean knows only those that an object is made of.
                if (core.fields(k).none { it.first == prop.name.asString() }) fail(e, "property ${prop.name} is not a primary-constructor property")
                // An object that is no place is a value that was just made, or one of two: a property of it is read like that of any value.
                if (!core.isPlace(recv)) return part(expr(recv, out, env, recv.type.nonNull()), k.defaultType, prop.name.asString(), e)
                refer(recv, out, env)
                // The property as it is now, written down if something later in this statement can change the object.
                return read(placeOf(recv) + prop.name.asString(), e, out, env).first.let { v -> if (isFixed(v)) v else snapshot(v, model.type(e.type, e), out) }
            }
            if (core.fields(k).none { it.first == prop.name.asString() }) fail(e, "property ${prop.name} is not a primary-constructor property")
            if (isOwnValue(a(0))) return ownField(prop.name.asString(), e)
            return fieldsOf(a(0), k, e, out, env)(prop.name.asString())
        }
        if (op == "copy" && f.parent in core.classes && f.origin == IrDeclarationOrigin.GENERATED_DATA_CLASS_MEMBER) {
            val k = f.parentAsClass
            val old = fieldsOf(a(0), k, e, out, env)
            val vs = core.fields(k).mapIndexed { i, (n, t) -> e.arguments[i + 1]?.let { expr(it, out, env, t) } ?: old(n) }
            construct(k, vs, e, out)
            return constructed(k, vs)
        }
        if (callsFunction(e)) return invoke(e, out, env)
        core.lambdas[f]?.let { l -> return lambda(e, f, l, out, env) }
        if (f in core.functions) {
            // 1. The arguments in the order of Kotlin, each one fixed in a variable of its own where Kotlin evaluates it.
            val callee = contracts(f)
            // An object that the function borrows is a place: only what finding it does is done here. (Lean: `early`.)
            val early = f.parameters.indices.map { i ->
                val x = argument(e, i)
                if (x in flow.place && core.isPlace(x) && core.mode(f, f.parameters[i]) != Mode.TAKE) { refer(x, out, env); null } else {
                // An object that is lent for changing comes back to its place. Without a place it is read like a value only if it is none: a new object, which nobody looks at behind the call.
                if (core.mode(f, f.parameters[i]) == Mode.CHANGE && core.isPlace(x)) placeless(x, "lend an object to ${f.name}, which may change it")
                val v = expr(argument(e, i), out, env, f.parameters[i].type)
                if (callee == null) v else Var(fresh.temp().also { out += Local(it, callee.types[i], v) })
                }
            }
            // 2. The borrowed objects, read when the call starts: behind all arguments. The flow check makes sure that later arguments leave them alone.
            val args = early.mapIndexed { i, known ->
                known ?: argument(e, i).let { x -> read(flow.place.getValue(x), x, out, env).let { (o, t) -> fit(o, t, f.parameters[i].type, x, out) } }
                    .let { v -> if (callee == null) v else Var(fresh.temp().also { out += Local(it, callee.types[i], v) }) }
            }
            // The contract of f could not be written, which is reported there. This translation is thrown away.
            if (callee == null) { incomplete = true; return Var("broken\$") }
            val values = callee.values(args)
            // 3. What the call needs, each as a check of its own: a failed one neither hides nor helps the next. Lean's order: the measure, then `Req`.
            if (f == fn) out += Check(Op(Bin.LT, toNat(callee.measure!!.subst(values)), toNat(Var(measureName))), place, "obligation", kept = false, runtime = false)
            for (c in callee.given + callee.requires) out += check(c.claim.subst(values), c.loc, kept = false, runtime = false)
            // 4. The value of the call, and that it returns.
            val t = if (callee.hasResult) fresh.temp().also { out += Local(it, callee.result) } else null
            // Each object that the function may change, as it is afterwards, in a variable of its own.
            val outs = callee.lent.map { l -> fresh.temp().also { out += Local(it, l.type) } }
            out += CallCore(t, callee.name, args, callee.lent.zip(outs).map { (l, o) -> l.parameter to o })
            val value = if (t == null) UNIT_VALUE else Var(t)
            // 5. What the function promises. Nothing about what it demanded: those claims may have failed.
            for (c in callee.ensures) out += Assume(c.claim.subst(callee.values(args, value, outs.map { Var(it) })))
            // 6. The changed objects go back to the places that they were borrowed from, in the order of the parameters, behind everything else of the call.
            // Only a new object goes back nowhere. Step 1 has refused every other one that has no place; it is asked again here, where the write would be lost.
            for ((l, o) in callee.lent.zip(outs)) argument(e, l.index).let { lent -> flow.place[lent] ?: if (core.isPlace(lent)) placeless(lent, "lend an object to ${f.name}, which may change it") else null }?.let { place ->
                val type = place.path.fold(rootTypes[place.root] ?: fail(e, "nothing is known about this object here, probably because this code can never be reached; if so, remove it")) { x, n -> fieldType(x, n, e) }
                write(place, fit(Var(o), f.parameters[l.index].type, type, e, out), e, out)
            }
            return value
        }
        fail(e, "call to $fq, which is not a core function")
    }

    // ---------------------------------------------------------------- function values

    /** What the lambda uses from around it, and its own parameters. (Lean: `captured`, `own`.) */
    private val captured: List<Param> get() = params.take(lifted?.captured ?: 0)
    private val own: List<Param> get() = params.drop(captured.size)
    /** New variables for a quantifier over the parameters [ps]. (Lean: `binders`, which writes the parameters themselves.) */
    private fun binders(ps: List<Param>): List<Pair<String, Ty>> = ps.map { fresh.bound(it.name) to ty(it.type, it.at) }

    /**
     * Whether [e] is the call of a function value. `isInvoke` goes by the name `invoke` and by the type of the first argument, and
     * that is also what the frontend leaves in the place of a reference `f::invoke`: the call of the lifted function, which keeps the
     * name `invoke`, with `f` as what it uses from around it. That one creates a value and calls nothing. (The Lean translator takes
     * it for the call of `f` and ends with an exception.) What is left has to be `invoke` of one of Kotlin's function types: by
     * the place where a library declares it, and not by a name. The full name of the class says nothing: a Java class
     * `kotlin.Function9` of the program has such a name, the frontend takes it for a function type, and its `invoke` does what the
     * program says. The guard for names (`libraryNamesAreReal`) refuses that call before this is asked; this does not rely on it.
     */
    private val functionInvoke = Regex("kotlin/Function[0-9]+\\.invoke|kotlin\\.reflect/KFunction[0-9]+\\.invoke")
    private fun callsFunction(e: IrCall): Boolean {
        if (!e.isInvoke() || e.symbol.owner in core.lambdas) return false
        val declared = e.symbol.owner.takeUnless { it.isFromJava() }?.library() ?: ""
        if (!functionInvoke.matches(declared)) fail(e, "call to ${e.fq()}, which is not a core function")
        return true
    }

    /** `app<n>$ok(f, a..)` or `app<n>$val(f, a..)` of the prelude, for a function value and its arguments [vs]. (Lean: `apply`.) */
    private fun apply(vs: List<Ex>, part: String): Ex = App("app${vs.size - 1}\$$part", vs)

    /**
     * Kotlin takes a function where one with other types is needed: `(Int?) -> Int` for `(Int) -> Int`. The model does not: the two
     * are values of different Viper types. (Lean: `sameFunction`, which compares the Lean types; these are the same types.)
     *
     * Kotlin also takes a value that is no function at all: a constant of an enum class that implements a function type, which the
     * frontend accepts (an enum class may have every supertype). The model has no function value for it, and must not get one
     * for nothing: a function value returns for every argument, and nobody has shown that for the `invoke` of the enum, which may
     * demand something. (The Lean translator has no check for it, and Lean refuses the text.) What Kotlin puts where a function is
     * needed without it being a value: an expression that never has one, and `null`.
     */
    private fun otherFunction(from: IrType, to: IrType, e: IrElement) = to.isFunctionType() &&
        (if (from.isFunctionType()) ty(from.nonNull(), e) != ty(to.nonNull(), e) else !from.isNothing() && !from.isNullableNothing())
    private fun needsLambda(from: IrType, to: IrType) = if (from.isFunctionType()) "this function has the type ${from.render()}, but ${to.render()} is needed here; write a lambda that calls it"
        else "a value of the type ${from.render()} is no function value of the core, and ${to.render()} is needed here; write a lambda that calls it"
    private fun sameFunction(from: IrType, to: IrType, e: IrElement) { if (otherFunction(from, to, e)) fail(e, needsLambda(from, to)) }

    /**
     * Two values with a function in them are never compared: on the JVM `==` asks whether two functions are the same object, and here
     * two function values are equal when they were made in the same way. The check of ownership refuses such a comparison with these
     * words before anything is translated. This is what holds if it lets one through. (The Lean translator writes it, and Lean
     * refuses the text where the comparison is code.)
     *
     * The conditions of an `init` block are written twice: for the invariant of the class, which is before the check of ownership
     * has seen them, and as the code of the `init` function after it. Nothing is refused the first time, so that the check of
     * ownership reports every comparison of the program together, as it does with the Lean backend. The second time counts.
     */
    private var ownershipChecked = true
    private fun neverCompared(a: IrExpression, b: IrExpression) {
        if (!ownershipChecked) return
        listOf(a, b).firstOrNull { core.hasFunctions(it.type) }?.let { fail(it, "functions cannot be compared, and there is one in ${it.type.render()}") }
    }

    /**
     * What the code that creates the function value learns about it, written as the contract of a function of its own:
     * `<lambda>$$fn`, a function of what the lambda uses from around it, which returns the function value. (Lean: `creation`.)
     *
     * It is the contract [c] of the lambda as a function, cut in two. What that contract takes as given and demands about the
     * captured values, the creation demands at the place of the lambda expression: the invariants of their types, and what the
     * lambda `requires`, which can only be about them. The rest is the promise: for all arguments for which the given facts of
     * the lambda's own parameters hold, a call of the value returns, and what it returns satisfies everything that the lambda
     * promises. [RESULT] stands for the function value there. That is true because the lambda is proved like every function, for
     * all values of its parameters that satisfy exactly these two halves; there is nothing left to prove for the value. (Lean:
     * `created` is that proof.)
     *
     * Nobody else learns this about a function value: its type says less.
     */
    private fun creation(c: Contract): Contract {
        val l = lifted ?: fail(fn, "internal error: ${fn.name} is no lambda")
        val around = captured.map { it.viper }.toSet(); val mine = own.map { it.viper }.toSet()
        // Every given fact is about one parameter. One about both halves could be put on neither side.
        val (outside, inside) = c.given.partition { g -> g.claim.free().all { it in around } }
        if (inside.any { g -> g.claim.free().any { it !in mine } }) fail(fn, "internal error: a fact about the parameters of this lambda is about a captured value and about an argument")
        // The frontend refuses a `requires` about an argument of the lambda. Asked again, because such a claim would be read as one about a variable of the code that creates the value.
        if (c.requires.any { r -> r.claim.free().any { it !in around } }) fail(fn, "internal error: a 'requires' of this lambda is about more than what the lambda uses from around it")
        val uses = outside.map { Clause(loc(l.source, "value that this lambda uses"), it.claim) }
        val vs = binders(own); val arguments = vs.map { Var(it.first) }
        val call = listOf<Ex>(Var(RESULT)) + arguments
        val ok = apply(call, "ok"); val returned = apply(call, "val")
        val values = own.map { it.viper }.zip(arguments).toMap() + (RESULT to if (unit) UNIT_VALUE else returned)
        // No mark of a built value: this is a claim about all arguments, like a fact.
        val claim = (all(inside.map { it.claim.subst(values) }) implies all(listOf(ok) + c.ensures.map { it.claim.subst(values) })).unmarked()
        val promise = if (vs.isEmpty()) claim else Forall(vs, listOf(listOf(ok), listOf(returned)), claim)
        return Contract(fn, file, model.callName(fn), captured, types.take(captured.size), Ty.fn(types.drop(captured.size), result), uses, c.requires, listOf(Clause(loc(l.source, "contract of the lambda"), promise)), null, false)
    }

    /**
     * A lambda that is a value: the call that the frontend has left in its place, with what the lambda uses from around it as the
     * arguments. It is written like the call of a core function, with the contract of [creation]: the values that are captured,
     * each fixed where Kotlin reads it, what the creation demands as checks of their own with its labels, the value, and what is
     * known about it from here on. (Lean: rule 15 of `call`.)
     */
    private fun lambda(e: IrCall, f: IrSimpleFunction, l: Lifted, out: Out, env: Env): Ex {
        usesNoVar(e, l)
        val callee = contracts(f)?.creation
        val args = (0 until l.captured).map { i ->
            val v = expr(e.arguments[i]!!, out, env, f.parameters[i].type)
            if (callee == null) v else Var(fresh.temp().also { out += Local(it, callee.types[i], v) })
        }
        // The contract of the lambda could not be written, which is reported there. This translation is thrown away.
        if (callee == null) { incomplete = true; return Var("broken\$") }
        if (ty(e.type, e) != callee.result) fail(e, "internal error: this lambda is a ${callee.result}, and it stands where a ${e.type.render()} is created")
        val values = callee.values(args)
        for (c in callee.given + callee.requires) out += check(c.claim.subst(values), c.loc, kept = false, runtime = false)
        val t = fresh.temp().also { out += Local(it, callee.result) }
        out += CallCore(t, callee.name, args)
        for (c in callee.ensures) out += Assume(c.claim.subst(callee.values(args, Var(t))))
        return Var(t)
    }

    /**
     * `f(..)` for a function value: the value where it is not `null`, the arguments as values of the types that the function takes,
     * the check that the call returns, and what it returns. The check is part of what the code does, and what follows it knows that
     * it held. Nothing changes a variable here: the code of a function value cannot reach one. (Lean: `invoke`.)
     */
    private fun invoke(e: IrCall, out: Out, env: Env): Ex {
        val ts = core.functionParts(e.arguments[0]!!.type, e)
        if (e.arguments.size != ts.size) fail(e, "internal error: a function with ${ts.size - 1} parameters is called with ${e.arguments.size - 1} arguments")
        val vs = e.arguments.mapIndexed { i, a -> expr(a!!, out, env, if (i == 0) a.type.nonNull() else ts[i - 1]) }
        out += check(apply(vs, "ok"), loc(e, "call of ${(e.arguments[0] as? IrGetValue)?.symbol?.owner?.name ?: "a function value"}"), kept = true, runtime = true)
        return apply(vs, "val")
    }

    /** The call of a function value in a clause: the claim that it returns, and what follows for its value. (Lean: `Kt.Returns ((Kt.app1 f a)) (fun v => ...)`.) */
    private fun invoked(e: IrCall, k: (T) -> Ex): Ex {
        val ts = core.functionParts(e.arguments[0]!!.type, e)
        if (e.arguments.size != ts.size) fail(e, "internal error: a function with ${ts.size - 1} parameters is called with ${e.arguments.size - 1} arguments")
        return term(e.arguments[0]!!) { g -> present(g, e) { h ->
            // A `val` of a clause stands for the value that it was given, with the type of that value, which can be another one than
            // the type of the `val` that is called here: a function that takes more, or an enum value that is no function for the
            // model. In code such a `val` is refused where it gets its value.
            // So the call is the call of that value: the arguments are made values of its parameter types (`0` for an `Int?` is
            // `some(0)`), and the result has its result type. A value that is no function of the model at all stays refused.
            // (This refused every such call: `g.let { f: (Int) -> Int -> f(0) == f(0) }` for a `g: (Int?) -> Int`, which the Lean
            // backend proves, because Lean makes the argument an `Option` by itself.)
            val own = if (h is Raw && h.type.isFunctionType()) core.functionParts(h.type, e) else ts
            if (h is Raw && (!h.type.isFunctionType() || own.size != ts.size)) sameFunction(h.type, e.arguments[0]!!.type, e.arguments[0]!!)
            terms(e.arguments.drop(1).map { it!! }, own.dropLast(1)) { vs ->
                partials++; returns++
                val call = listOf(h.e) + vs
                apply(call, "ok") and k(Raw(if (own.last().isUnit()) UNIT_VALUE else apply(call, "val"), own.last()))
            }
        } }
    }

    /** A lambda in a clause: the claim that the function which creates its value returns, and what follows for the value. (Lean: `Kt.Returns (f.lambdaN.fn c..) (fun v => ...)`.) */
    private fun creating(e: IrCall, f: IrSimpleFunction, l: Lifted, k: (T) -> Ex): Ex {
        val made = Ty.fn(f.parameters.drop(l.captured).map { ty(it.type, e) }, ty(f.returnType, e))
        if (ty(e.type, e) != made) fail(e, "internal error: this lambda is a $made, and it stands where a ${e.type.render()} is created")
        return terms((0 until l.captured).map { e.arguments[it]!! }, f.parameters.take(l.captured).map { it.type }) { vs ->
            partials++; returns++
            val n = model.callName(f)
            Core(n, Part.Ok, Level.TOP, vs) and k(Raw(Core(n, Part.Val, Level.TOP, vs), e.type))
        }
    }

    // ---------------------------------------------------------------- where mutable objects meet function values

    /**
     * What a lambda that is a value uses of an object from around it. The frontend lets it use what never changes of the object,
     * the `val`s behind a path of `val`s, and puts the expression (`a.id`) where the lambda stood, as an argument of the function
     * that creates the value: the model reads it once, there. On the JVM the lambda keeps the variable `a`, and reads `a.id` every
     * time it is called. That is the same value only if `a` names the same object every time, and the frontend does not ask whether
     * `a` is a `var`. With `var a = C(1, 0); val g = { x: Int -> a.id }; a = C(7, 0)`, `app(g, 0) == 1` was proved, and the JVM
     * gives 7. With a function in the object it is a function value that calls itself with no recursion in the program:
     * `var h = H({ x: Int -> x }, 0); val g = { x: Int -> h.f(x) }; h = H(g, 0)`. There `g(1)` ends with a StackOverflowError,
     * and every function value of the model returns. (The Lean backend proves both.)
     *
     * So a lambda in code that uses something of a `var` is refused, with the words that the frontend has for a `var` of a value
     * that cannot change. In a clause it is not refused: a clause is about one moment, at which the value is created and called.
     * What stands in front of `::` in a reference is left alone too: Kotlin reads that where the reference stands, like the model.
     */
    private fun usesNoVar(e: IrCall, l: Lifted) {
        val bound = literalFunction(l.source)?.bound?.size ?: 0
        for (i in 0 until l.captured - bound) {
            val used = e.arguments[i] ?: fail(e, "internal error: a lambda without the value that it uses from around it")
            var root: IrExpression = used; val path = mutableListOf<String>()
            while (true) { val c = root as? IrCall ?: break; val p = core.property(c)?.takeIf { !core.isSetter(c) } ?: break; path.add(0, p.name.asString()); root = c.arguments[0] ?: break }
            // The frontend puts nothing else there. What it may put there one day is not known to be read at the same moment by the JVM.
            val v = (root as? IrGetValue)?.symbol?.owner ?: notYet(used, "a lambda that uses something from around it which is no name and no property of one")
            if (v is IrVariable && v.isVar) fail(used, "a function value can run at any time and in any thread, so it cannot use '${v.name}', which is a 'var'; read '${(listOf(v.name.asString()) + path).joinToString(".")}' into a 'val' first")
        }
    }

    // ---------------------------------------------------------------- loops

    /**
     * The loops around the current statement, and what a `for` loop has to do before the next round. [next] and [left] stand where a
     * `continue` and a `break` of the loop have their checks. The checks are written there when the header of the loop has been read,
     * which the Lean translator does behind the body: what is wrong in the body is reported first.
     */
    private class Inside(val loop: IrLoop, val counter: List<St>?) { val next = gap("the checks at a continue"); val left = gap("the checks at a break") }
    private val loops = mutableListOf<Inside>()
    private fun <R> inside(l: Inside, body: () -> R): R { loops += l; try { return scope(body) } finally { loops.removeAt(loops.lastIndex) } }

    private fun loop(l: IrWhileLoop, out: Out, env: Env) {
        val stmts = (l.body as? IrContainerExpression)?.statements ?: listOfNotNull(l.body)
        val spec = stmts.takeWhile { it.specCall() != null }.map { it.specCall()!! }
        val here = Inside(l, null)
        val pre = out.child()
        // The objects that exist in front of the loop, before the condition and the body add theirs.
        val outer = rootNames.keys.toList()
        val c = inside(here) { snapshots(l.condition) { cond(l.condition, pre, env) } }
        val b = out.child(); var en = env
        inside(here) { for (s in stmts.drop(spec.size)) en = stmt(s, b, en) }
        val head = loopHeader(l, spec, !breaks(l), null, unchangedBy(l, outer, out), pre.statements)
        cut(here, head, pre.statements, c, b.statements, out)
    }

    /**
     * What a loop leaves alone in the objects that it changes does not have to be written down as an invariant: the objects as they are
     * in front of the loop, and the claims that their other parts are still the same. These are claims to prove. What a loop
     * forgets is another matter, and is never taken from here (see [cut]).
     */
    private fun unchangedBy(l: IrLoop, outer: List<Root>, out: Out): List<Ex> {
        val writes = flow.loopWrites[l] ?: return emptyList()
        return outer.mapNotNull { r ->
            val n = rootNames.getValue(r); val type = rootTypes.getValue(r)
            val written = (effects ?: fail(l, "internal error: nothing says what the loop changes")).of(r, writes).ifEmpty { return@mapNotNull null }
            val before = fresh.local(n.substringBeforeLast('$') + "_before")
            // The object as it is in front of the loop, directly before the claims of the header are checked for the first time.
            unchanged(type, written, Var(before), Var(n), l)?.also { out += Local(before, model.type(type, l), Var(n)) }
        }
    }
    /**
     * The claim that [now] differs from [before] only in the parts that [written] lists; null if that says nothing. For an object that
     * may be `null`: both are `null` or neither is, and then the parts of what is in them. (Lean: `unchanged`, with `Kt.Same`.)
     */
    private fun unchanged(t: IrType, written: Set<List<String>>, before: Ex, now: Ex, at: IrElement): Ex? {
        val same = (effects ?: fail(at, "internal error: nothing says what is changed")).unchanged(t, written)
        fun at(o: Ex, path: List<String>): Ex { var v = o; var type = t.nonNull(); for (f in path) { v = part(v, type, f, at); type = fieldType(type, f, at) }; return v }
        if (t.isNullable()) return if (emptyList<String>() in written) null else Op(Bin.AND, isSome(before) eq isSome(now), isSome(now) implies all(same.map { at(inside(now, t), it) eq at(inside(before, t), it) }))
        return if (same.isEmpty()) null else all(same.map { at(now, it) eq at(before, it) })
    }

    private fun breaks(l: IrLoop) = l.body?.let { b -> elements(b).any { it is IrBreak && it.loop == l } } ?: false

    /**
     * The header of a loop. [kept]: the claims that hold whenever the loop looks at its condition, in the order of the Lean translator
     * (its `invariant done => ...` without what `done` adds). [measure]: the number that gets smaller with every round, before it is cut
     * off at 0. [exit]: what holds in addition when the condition has become false; null for a loop with `break`, which can end anywhere.
     */
    private class Header(val kept: List<Check>, val measure: Ex, val exit: Check?)

    /** A claim that the Lean translator writes without a label: an error names the function, and calls it an obligation. */
    private fun obligation(claim: Ex) = Check(claim, place, "obligation", kept = false, runtime = false)

    /**
     * [extra]: the measure and the exit fact of a `for` loop, which has no clauses for them. [auto]: the claims that are generated for
     * the loop. [condition]: the statements of the condition.
     */
    private fun loopHeader(l: IrLoop, spec: List<IrCall>, exitFact: Boolean, extra: Pair<Ex, Ex>?, auto: List<Ex> = emptyList(), condition: List<St> = emptyList()): Header {
        val invs = spec.filter { it.fq() == DSL + "invariant" }.flatMap { conjuncts(it.lambda().single()) }
            .map { check(atLoopHead { prop(it, true) }, loc(it, "invariant"), kept = false, runtime = false) }
        // Two measures of a `while` loop: without this, the next line finds none and says that the loop needs one. (The Lean translator says that.)
        if (extra == null) spec.filter { it.fq() == DSL + "decreases" }.getOrNull(1)?.let { fail(it, "more than one 'decreases' clause; a loop has one measure") }
        val measure = spec.singleOrNull { it.fq() == DSL + "decreases" }?.let { atLoopHead { measure(it.lambda().single()) } }
            ?: extra?.first ?: fail(l, "every loop in the core needs a 'decreases { }' measure")
        val exit = if (!exitFact) null else extra?.second ?: run {
            // Not in the Lean translator, which writes the call into the exit fact a second time: Lean refuses that text. The claim would
            // be about a call that the code never makes, on the object as it is after the loop.
            if (condition.writesBack()) fail(l.condition, "the condition of a loop without 'break' calls a function that changes an object, so what holds when the loop has ended cannot be said; make the call in the body, and leave the loop with 'break'")
            // The same for a variable (`while (x++ < 3)`): the exit fact would be a claim about a value that the condition has changed
            // by then. Without this line the clause mode refuses the condition with its message for a clause that the program wrote
            // (`only 'val' is allowed inside a contract clause`), and the program has no clause there. (The Lean translator says that.)
            if (elements(l.condition).any { it is IrSetValue }) fail(l.condition, "the condition of a loop without 'break' changes a variable, so what holds when the loop has ended cannot be said; make the change in the body, and leave the loop with 'break'")
            // A condition that never has a value (`while (error("no"))`) never says no, so the loop never ends by it. The fact is checked
            // where the condition has said no, like every other one, before anything relies on it. (As a clause it is refused: "this
            // expression is not supported in a contract clause", which the Lean translator says, about a program without such a clause.)
            if (l.condition.type.isNothing()) FALSE else
            atLoopHead { prop(l.condition, false) }
        }
        val kept = auto.map { obligation(it) } + mutable.map { check(it.claim, it.loc, kept = false, runtime = false) } + invs
        allRead(spec, setOf(DSL + "invariant", DSL + "decreases"), "a loop", "what holds before every round, and so behind the loop, is an 'invariant { }'")
        return Header(kept, measure, exit?.let { obligation(it) })
    }

    /**
     * Every clause at the start of a loop body or of a function is read, or it is refused here. The Lean translator takes the kinds
     * that it knows at that place and leaves the others out without a word, and with them every measure where there are two: nobody
     * checks what such a clause says. A loop that starts with `ensures { r == 77 }` was proved, and a function that starts with
     * `invariant { false }`, and `decreases { 7 }` was refused in a `for` loop and accepted when it was written twice.
     *
     * [kinds]: the clauses of [where]. Called behind everything that reads them, so of two errors the one that both backends have
     * comes first. Two measures of a `while` loop or of a recursive function are refused before this, where the measure is read
     * (`loopHeader`, `contract`): the Lean translator says there that a measure is needed, which is not what is wrong. The clauses of a
     * lambda that runs in a loop stand in front of the loop's own, so the message does not say which of two measures came second.
     */
    private fun allRead(spec: List<IrCall>, kinds: Set<String>, where: String, instead: String) {
        spec.firstOrNull { it.fq() !in kinds }?.let { fail(it, "$where has no '${it.fq().removePrefix(DSL)}' clause; $instead") }
        spec.filter { it.fq() == DSL + "decreases" }.getOrNull(1)?.let { fail(it, "more than one 'decreases' clause; $where has one measure") }
    }

    /**
     * Writes a loop as one round, cut out of all its rounds (Lean: the rule of `while ... invariant ... decreasing`):
     *
     *     the claims of [head] hold in front of the loop                 each one a check of its own, here and below
     *     a round, taken or not:
     *         every variable that the loop gives a value is any value    and the claims of the header are all that is known
     *         the measure is fixed
     *         [pre], the statements of the condition [c]
     *         c holds:      [body]; the measure is smaller; the claims hold
     *         otherwise:    the claims hold, and the exit fact
     *         nothing of the round reaches the code behind the loop
     *     every such variable is any value again                         and the claims with the exit fact are all that is known
     *
     * A `continue` has the checks of the end of the body, a `break` those of the other side, and a `return` has neither: it leaves
     * for the end of the method, where the claims of the function are checked.
     *
     * The variables that are forgotten are read from the statements of the round and from nothing else, see [forgotten].
     */
    private fun cut(here: Inside, head: Header, pre: List<St>, c: Ex, body: List<St>, out: Out) {
        val known = head.kept.map { Assume(it.claim) }
        val before = fresh.local("measure")
        val goesOn = listOf(obligation(Op(Bin.LT, toNat(head.measure), toNat(Var(before))))) + head.kept
        val ended = head.kept + listOfNotNull(head.exit)
        val round = (known + Local(before, Ty.INT, head.measure) + pre + Branch(c, body + goesOn, ended)).filled(here.next, goesOn).filled(here.left, ended)
        val forget = forgotten(round).map { Havoc(it, out.declared(it) ?: fail(here.loop, "internal error: the loop gives $it a value, and nothing in front of the loop declares it")) }
        out.statements += head.kept
        out += Choice(forget + round, round = true)
        out.statements += forget
        out.statements += known
        head.exit?.let { out += Assume(it.claim) }
    }

    /** `for (i in a until b)`: a counting loop; the measure and the bounds of i are generated. */
    private fun forLoop(s: IrContainerExpression, out: Out, env: Env) {
        val range = ((s.statements[0] as IrVariable).initializer as? IrCall)?.arguments?.get(0) as? IrCall
        val l = s.statements[1] as IrWhileLoop
        // A bound that never has a value (`0 until x!!` where the compiler takes `x` for null) is one of `a until b` all the same.
        fun counts(t: IrType) = t.isInt() || t.isNothing()
        if (range == null || range.fq() !in setOf("kotlin.ranges.until", "kotlin.Int.rangeUntil") || !counts(range.arguments[0]!!.type)) fail(s, "for loops are supported over 'a until b' / 'a..<b' with Int bounds only")
        // `0 until n` with a Long `n` counts with a Long. (The Lean translator lets it pass, and its model does not check.)
        if (!counts(range.arguments[1]!!.type)) fail(s, "for loops are supported over 'a until b' / 'a..<b' with Int bounds only")
        // The full name does not say that this is Kotlin's `until`: the static method `until` of a Java class `ranges` in the package
        // `kotlin` has the name `kotlin.ranges.until` too. With an `operator fun Int.iterator()` of the program, a loop over such a
        // method was once translated as `a until b`, and it ran one more round on the JVM. The guard for names refuses a declaration
        // of Java since then. This asks for more: the function that is declared at Kotlin's place, with Kotlin's range as its result.
        if (range.symbol.owner.library() !in setOf("kotlin.ranges/until", "kotlin/Int.rangeUntil") || range.type.classFqName?.asString() != "kotlin.ranges.IntRange")
            fail(range, "${range.fq()} here is not the one of Kotlin's library: a declaration that only has that name is not supported")
        val body = (l.body as IrContainerExpression).statements
        val v = body[0] as IrVariable
        // `for (i: Int? in a until b)`: the counter is a number here, and the code of the body reads a value of the declared type.
        // `Int?` is taken: the variable that the code reads is then one of its own, with the counter in it, see `boxed` below.
        val optional = v.type.isNullable() && v.type.nonNull().isInt()
        if (!v.type.isInt() && !optional) notYet(v, "a for loop whose variable is declared with another type than Int")
        val inner = (body.getOrNull(1) as? IrContainerExpression)?.takeIf { it.origin != IrStatementOrigin.FOR_LOOP && body.size == 2 }?.statements ?: body.drop(1)
        val lower = range.arguments[0]!!; val upper = range.arguments[1]!!
        // Kotlin computes the bounds once, the lower one first. Its value is fixed here, in front of the statements of the upper bound,
        // which may change what it read. (The Lean translator reads the lower bound behind them, and proves a wrong number of rounds.)
        val lo = fresh.local("${v.name}_start"); val hi = fresh.local("${v.name}_end")
        snapshots(range) {
            // Such a bound is what it does, and then any number, which no way gets to: see `math`.
            fun bound(x: IrExpression): Ex = if (x.type.isNothing()) mk(false, math(x, out, env)) else expr(x, out, env, x.type)
            out += Local(lo, Ty.I32, bound(lower))
            out += Local(hi, Ty.I32, bound(upper))
        }
        val n = fresh.local(v.name.asString()); names[v.symbol] = n
        // `for (i: Int? in ..)`: what the code and the clauses read is `some(counter)`, kept in step with the counter wherever that
        // one gets a value, and known to be it at the head of the loop. (The Lean translator reads the counter itself as the value:
        // Lean takes that where a number is compared, and refuses it where the value is tested for `null`.)
        val boxed = if (optional) fresh.local("${v.name}_value").also { names[v.symbol] = it } else null
        val i = App("i32", Var(n))
        val from = literal(lower)?.let { Num(it) } ?: App("i32", Var(lo)); val to = literal(upper)?.let { Num(it) } ?: App("i32", Var(hi))
        val end = if (from is Num && to is Num) Num(from.value.max(to.value)) else Cond(Op(Bin.LT, from, to), to, from)
        out += Local(n, Ty.I32, Var(lo))
        boxed?.let { out += Local(it, ty(v.type, v), some(Var(n), v.type)) }
        val spec = inner.takeWhile { it.specCall() != null }.map { it.specCall()!! }
        val b = out.child(); var en = env
        val outer = rootNames.keys.toList()
        val next = listOf(check(inRange(false, Op(Bin.ADD, i, Num(1L))), loc(l, "loop counter"), kept = true, runtime = true), Assign(n, mk(false, Op(Bin.ADD, i, Num(1L))))) +
            listOfNotNull(boxed?.let { Assign(it, some(Var(n), v.type)) })
        val here = Inside(l, next)
        inside(here) { for (x in inner.drop(spec.size)) en = stmt(x, b, en) }
        b.statements += next
        val head = loopHeader(l, spec, !breaks(l), Op(Bin.SUB, to, i) to (i eq end), unchangedBy(l, outer, out) + Op(Bin.AND, Op(Bin.LE, from, i), Op(Bin.LE, i, end)) +
            listOfNotNull(boxed?.let { Var(it) eq some(Var(n), v.type) }))
        cut(here, head, emptyList(), Op(Bin.LT, i, to), b.statements, out)
    }

    /** Clause mode at the head of a loop. (With the objects under the names that they have there, Lean's `with`.) */
    private fun <X> atLoopHead(body: () -> X): X { loopHead = true; try { return with({ r -> Var(rootNames[r] ?: fail(fn, "internal error: nothing is known about this object at the head of the loop")) }, body) } finally { loopHead = false } }

    // ---------------------------------------------------------------- clauses about objects

    /** What a mutable object is in a clause: the object at the start of the function, at its end, or in its code. (Lean: `objectName`.) */
    private var objectName: (Root) -> Ex = ::atStart
    private fun atStart(r: Root): Ex = params.firstOrNull { (it.at as? IrValueParameter)?.symbol == r.key || (r.key as? IrValueSymbol)?.let { k -> names[k] } == it.viper }?.let { Var(it.viper) } ?: fail(fn, "internal error: this object is not a parameter")
    private fun <X> with(naming: (Root) -> Ex, body: () -> X): X { val old = objectName; objectName = naming; try { return body() } finally { objectName = old } }
    /** Inside of `old()`. */
    private var before = false

    /**
     * An object in a clause: the object of its place, in the state that the clause means, with the claim for every part on the way
     * that may be `null` that it is not. (Lean: `objectTerm`.)
     */
    private fun objectTerm(e: IrGetValue, k: (T) -> Ex): Ex {
        val p = if (before) Place(Root(e.symbol)) else placeOf(e); val root = if (before) atStart(p.root) else objectName(p.root)
        fun go(v: Ex, t: IrType, path: List<String>): Ex = when {
            path.isEmpty() -> if (t.isNullable() && !e.type.isNullable()) unwrap(Raw(v, t)) { k(Raw(it.e, e.type)) } else k(Raw(if (!t.isNullable() && e.type.isNullable()) some(v, e.type) else v, e.type))
            t.isNullable() -> unwrap(Raw(v, t)) { go(it.e, t.nonNull(), path) }
            else -> go(part(v, t, path[0], e), fieldType(t, path[0], e), path.drop(1))
        }
        return go(root, if (before) e.symbol.owner.type else rootTypes[p.root] ?: e.symbol.owner.type, p.path)
    }

    // ---------------------------------------------------------------- clauses: a claim that holds, or fails to hold, whatever its parts do

    /** A value in a clause: [Raw] is a value of a Kotlin type, [Whole] a number without bounds (Lean: `Raw` and `Num`). */
    private sealed interface T { val e: Ex }
    private class Raw(override val e: Ex, val type: IrType) : T
    private class Whole(override val e: Ex) : T

    private fun num(t: T, at: IrElement): Ex = when (t) { is Whole -> t.e; is Raw -> if (numeric(t.type)) toInt(t.e, t.type, at) else fail(at, "not a number") }
    private fun numTerm(x: IrExpression, k: (Ex) -> Ex): Ex = term(x) { t ->
        // The constant `null` where a number is read: the other side of `?:` behind a safe call. The Lean translator gives its `num` a value of the type Nothing there.
        if (t is Raw && t.type.isNullableNothing()) fail(x, "not a number")
        if (t is Raw && t.type.isNullable()) unwrap(t) { k(num(it, x)) } else k(num(t, x)) }
    @Suppress("UNUSED_PARAMETER")
    private fun present(t: T, at: IrElement, k: (T) -> Ex): Ex = if (t is Raw && t.type.isNullable()) unwrap(t, k) else k(t)
    /** A value that may be `null`, where the clause needs what is in it: the claim that it is not `null`, and what follows for the value in it. (Lean: `Kt.Returns (Kt.nn "" v) (fun v => ...)`.) */
    private fun unwrap(t: Raw, k: (T) -> Ex): Ex {
        partials++; returns++
        if (t.type.isNullableNothing()) return FALSE // `null!!` never has a value
        return isSome(t.e) and k(Raw(inside(t.e, t.type), t.type.nonNull()))
    }
    /** A property of [x] is read as one of the case [c]: the claim that the value is this case, and what follows. (Lean: `Kt.Returns (T.asC "" x) (fun v => ...)`.) */
    private fun asCase(c: IrClass, x: T, k: () -> Ex): Ex {
        if (core.root(c) == null) return k()
        partials++; returns++
        return model.isCase(c, x.e) and k()
    }
    /**
     * A cast that the compiler wrote, in a clause: the claim that the JVM gets past it, and what follows. The compiler writes one where
     * it knows more about a value than the type of its variable says, and it believes that from a `contract { }` too, which nobody
     * checks (see [cast], which has the check for code). With `contract { returns(true) implies (s is Circle) }` on a function that
     * returns true for every shape, `ensures { r -> if (isCircle(s)) two(s) == r else false }` was proved, and so was a `requires`
     * of that form at a call with a square: the JVM throws a ClassCastException in both. (The Lean translator writes no claim.)
     *
     * To a case of a hierarchy: the value is that case, or `null` where the cast leaves that. (Where a property is read through the
     * cast, [asCase] claims the same once more; where the value is taken as it is, the cast is not read at all: [asItIs].) To
     * `Nothing?`, which the compiler writes where it takes the value for `null` and the type of the variable does not fit (a `Shape?`
     * for a parameter `Circle?`): the JVM casts to what is asked for there, so the claim is that the value is `null`, which is what
     * the compiler knows on every way that an honest program takes. To `Nothing`: no value passes.
     */
    private fun believed(e: IrTypeOperatorCall, x: T, k: (T) -> Ex): Ex {
        val optional = x is Raw && x.type.isNullable()
        val claim = if (e.typeOperand.isNothing() || e.typeOperand.isNullableNothing()) { if (optional && e.typeOperand.isNullable()) Not(isSome(x.e)) else FALSE } else {
            val c = e.typeOperand.classOrNull?.owner?.takeIf { core.root(it) != null } ?: return k(x)
            if (e.argument.type.classOrNull?.owner == c || model.single(e.argument.type.nonNull()) != null) return k(x)
            if (optional) Op(Bin.OR, Not(isSome(x.e)), model.isCase(c, inside(x.e, (x as Raw).type))) else model.isCase(c, x.e)
        }
        partials++
        return if (claim == FALSE) FALSE else claim and k(x)
    }
    /**
     * [e] without a cast to a case that the compiler wrote around it, where what takes the value takes it as it is: a type test
     * ([wanted] is null), or a parameter of the type that the value has without the cast. The JVM runs no cast there: behind a
     * `contract { }` that calls every shape a circle, `area(s)` for a parameter `Shape` and `s is Square` have their values for a
     * square, and `s is Circle` is false. So there is nothing to claim, and a claim would refuse what is true: in
     * `while (s is Ci) { invariant { s is Sq || k == 1 }; .. }` the compiler writes such a cast for what the condition of the loop
     * says, and the invariant is read where that condition may be false. Only a cast that changes nothing but the case is left out
     * of a type test: one from `Shape?` to `Circle` is also the claim that the value is not `null`.
     */
    private fun asItIs(e: IrExpression, wanted: IrType?): IrExpression {
        if (e !is IrTypeOperatorCall || e.operator != IrTypeOperator.IMPLICIT_CAST || e.typeOperand.classOrNull?.owner?.let { core.root(it) } == null) return e
        val same = if (wanted == null) e.argument.type.isNullable() == e.typeOperand.isNullable() else e.argument.type.classOrNull == wanted.classOrNull
        return if (same && e.argument.type.classOrNull != null) e.argument else e
    }
    /** A new object in a clause; the clause claims that its `init` check succeeds. (Lean: `made`.) */
    private fun made(c: IrClass, vs: List<Ex>, type: IrType, k: (T) -> Ex): Ex {
        val rest = k(Raw(constructed(c, vs), type))
        if (core.requirements(c).isEmpty()) return rest
        partials++
        return model.own(c, vs) and rest
    }
    /**
     * What follows the initial value of a property, to the end of the clause. A value with several ways (an `if`) gets here once for each
     * way, and behind the first way the translator is back in the middle of that value, where the second way reads the parameters of the
     * constructor, the names of the value and the properties from before it. What followed the first way has gone on in the meantime:
     * through the later properties, and perhaps through another object of the same class, whose code is the same code with the same
     * names (`W(k).x + W(j).x`). So what the names stand for is put back. (Without this the claim about `fun two(k: Int, j: Int) =
     * W(k).x + W(j).x` read `j` in the second way of `W(k)`: a claim that does not hold, reported as `cannot prove: value of two`.)
     */
    private fun rest(body: () -> Ex): Ex {
        val names = HashMap(bound); val classes = LinkedHashMap(beginning)
        try { return body() } finally { bound.clear(); bound.putAll(names); beginning.clear(); beginning.putAll(classes) }
    }
    /** Back to a value of a Kotlin type, for arguments and for comparisons of values; claims that it fits. */
    private fun machine(t: T, type: IrType, at: IrElement, k: (Ex) -> Ex): Ex = when (t) {
        // A function of another type than the one that is needed, see `sameFunction`. (The Lean translator writes it, and Lean refuses the text.)
        is Raw if otherFunction(t.type, type, at) -> fail(at, needsLambda(t.type, type))
        is Raw -> if (type.isNullable() && !t.type.isNullable()) k(some(model.single(t.type) ?: t.e, type)) else if (loopHead && !type.isNullable()) present(t, at) { k(it.e) }
            // A value that may be `null` by the type of its variable, where one that is not is needed: the other side of `?:`, which Kotlin reads without a cast.
            else if (t.type.isNullable() && !type.isNullable()) unwrap(t) { k(model.single(type) ?: it.e) }
            // `null` is written with the type that it has where it is used: a clause has no other place that says it.
            else k(model.single(type) ?: if (t.type.isNullableNothing() && type.isNullable() && !type.isNullableNothing()) nul(type, at) else t.e)
        is Whole -> {
            val long = type.nonNull().isLong(); partials++
            inRange(long, t.e) and k(mk(long, t.e).let { if (type.isNullable()) some(it, type) else it })
        }
    }

    fun conjuncts(e: IrExpression): List<IrExpression> =
        if (e is IrWhen && e.origin == IrStatementOrigin.ANDAND) conjuncts(e.branches[0].condition) + conjuncts(e.branches[0].result) else listOf(e)

    /**
     * `e` evaluates normally to [pos]. Partial operations inside are claimed to succeed, whatever the polarity: no `!`, `==>`, `? :`
     * or `==` ever stands around a claim that an operation succeeds, and such a claim is never an argument.
     */
    private fun prop(e: IrExpression, pos: Boolean): Ex {
        if (e is IrConst && e.kind == IrConstKind.Boolean) return if (e.value == pos) TRUE else FALSE
        if (e is IrWhen) {
            val c = e.branches[0].condition; val a = e.branches[0].result
            val b = e.branches.getOrNull(1)?.takeIf { it.condition.isTrue() }?.result
            if (e.origin == IrStatementOrigin.ANDAND) return if (pos) both(prop(c, true), prop(a, true)) else { val no = prop(c, false); val yes = prop(c, true); either(no, both(yes, prop(a, false))) }
            if (e.origin == IrStatementOrigin.OROR) return if (pos) { val yes = prop(c, true); val no = prop(c, false); either(yes, both(no, prop(b!!, true))) } else both(prop(c, false), prop(b!!, false))
            return cases(e.branches, e) { prop(it, pos) }
        }
        if (e is IrContainerExpression) return block(e) { prop(it, pos) }
        if (e is IrTypeOperatorCall && (e.operator == IrTypeOperator.INSTANCEOF || e.operator == IrTypeOperator.NOT_INSTANCEOF)) {
            val yes = (e.operator == IrTypeOperator.INSTANCEOF) == pos
            // The value as one of the type that the test is written for: the Lean translator reads it as it comes, which is no Lean for a number without bounds.
            // (And the value as it is: the JVM tests it without a cast that the compiler wrote around it, see `asItIs`.)
            val x = asItIs(e.argument, null)
            return term(x) { t -> machine(t, x.type, e) { v -> instance(e, v).let { if (yes) it else Not(it) } } }
        }
        if (e is IrCall) {
            if (e.fq() == "kotlin.Boolean.not") return prop(e.arguments[0]!!, !pos)
            if (e.fq() == OLD) { val outside = before; before = true; try { return prop(e.arguments[0]!!, pos) } finally { before = outside } }
            comparison(e)?.let { (op, a, b) -> return numTerm(a) { x -> numTerm(b) { y -> Op(if (pos) op else negated.getValue(op), x, y) } } }
            range(e)?.let { return numTerm(it.low) { a -> numTerm(it.high) { b -> numTerm(it.x) { x ->
                if (pos) Op(Bin.AND, Op(Bin.LE, a, x), Op(if (it.open) Bin.LT else Bin.LE, x, b)) else Op(Bin.OR, Op(Bin.LT, x, a), Op(if (it.open) Bin.GE else Bin.GT, x, b)) } } } }
            if (e.fq() == EQUALS) {
                val a = e.arguments[0]!!; val b = e.arguments[1]!!
                if (a.isNull() && b.isNull()) return if (pos) TRUE else FALSE
                // A value of the type `Nothing?` is `null`: the constant itself, which has no Viper type that `isSome` could be asked for.
                if (a.isNull() || b.isNull()) return (if (a.isNull()) b else a).let { x -> term(x) { if (it is Raw && it.type.isNullableNothing()) (if (pos) TRUE else FALSE) else if (it is Raw && it.type.isNullable()) isSome(it.e).let { some -> if (pos) Not(some) else some } else if (pos) FALSE else TRUE } }
                val nullable = a.type.isNullable() || b.type.isNullable()
                if (!nullable && a.type.isBoolean()) { val x = both(prop(a, true), prop(b, pos)); return either(x, both(prop(a, false), prop(b, !pos))) }
                if (!nullable && numeric(a.type)) return numTerm(a) { x -> numTerm(b) { y -> Op(if (pos) Bin.EQ else Bin.NE, x, y) } }
                val t = if (nullable) a.type.makeNullable() else a.type
                neverCompared(a, b)
                return term(a) { x -> term(b) { y -> machine(x, t, a) { p -> machine(y, t, b) { q -> model.equal(t, p, q).let { if (pos) it else Not(it) } } } } }
            }
        }
        // `present`: the other side of `?:` is a Boolean that may be `null` by the type of its variable.
        return term(e) { t -> present(t, e) { truth(it, e).let { v -> if (pos) v else Not(v) } } }
    }

    /** A conjunction in the order of its parts. `false && x` stays as it is: the claim of `x` is part of what was written. */
    private fun both(a: Ex, b: Ex): Ex = a and b
    private fun truth(t: T, at: IrElement): Ex = if (t is Raw && t.type.isBoolean()) t.e else fail(at, "internal error: a condition of a clause is not a Boolean")

    /** `when` and `if` in a clause: the first branch that applies decides. */
    private fun cases(branches: List<IrBranch>, at: IrElement, k: (IrExpression) -> Ex): Ex {
        val b = branches.firstOrNull() ?: fail(at, "a 'when' without a value in a contract clause")
        // An `if` that never has a value by its own type, whatever its branches are: `x ?: error("no")` where the compiler takes `x`
        // for null, which it believes from a `contract { }` that nobody checks. The branch with the value of `x` throws a
        // ClassCastException on the JVM, so the clause is undefined on every way, and counts as false. (With the rule below alone,
        // the branch behind the one that throws decided: `ensures { r -> if (lie(x)) (x ?: error("no")) == r else false }` was proved.)
        if (at is IrWhen && at.type.isNothing()) { partials++; return FALSE }
        // A branch that never has a value, with others behind it (`if (x < 0) error("no") else x`, `x ?: return 7`): where it is taken
        // the clause is undefined, and where it is not, the other branches decide. The Lean translator writes `False` for the whole
        // `if` here, and so did this one: no function whose first branch throws could be proved, however true it was.
        if (b.result.type.isNothing() && branches.size > 1 && !b.condition.isTrue()) { partials++; return both(prop(b.condition, false), cases(branches.drop(1), at, k)) }
        if (b.result.type.isNothing()) { partials++; return FALSE } // no branch matched: the clause is undefined, so it counts as false
        if (b.condition.isTrue()) return k(b.result)
        val yes = prop(b.condition, true); val then = k(b.result); val no = prop(b.condition, false)
        return either(both(yes, then), both(no, cases(branches.drop(1), at, k)))
    }

    private fun block(e: IrContainerExpression, k: (IrExpression) -> Ex): Ex {
        fun go(rest: List<IrStatement>): Ex {
            val s = rest.firstOrNull() ?: fail(e, "a block without a value in a contract clause")
            if (rest.size == 1) return k(s as? IrExpression ?: fail(s, "a block without a value in a contract clause"))
            if (s !is IrVariable || s.isVar) fail(s, "only 'val' is allowed inside a contract clause")
            return term(s.initializer!!) { bound[s.symbol] = it; go(rest.drop(1)) }
        }
        return go(e.statements)
    }

    /** A call in a clause: the claim that it returns, and what follows for its value. (Lean: `Kt.Returns (f a) (fun v => ...)`.) */
    private fun bind(f: IrSimpleFunction, args: List<Ex>, k: (T) -> Ex): Ex {
        partials++; returns++
        val n = model.name(f)
        return Core(n, Part.Ok, Level.TOP, args) and k(Raw(if (f.returnType.isUnit()) UNIT_VALUE else Core(n, Part.Val, Level.TOP, args), f.returnType))
    }

    private fun terms(es: List<IrExpression>, types: List<IrType>, k: (List<Ex>) -> Ex): Ex {
        fun go(i: Int, acc: List<Ex>): Ex = if (i == es.size) k(acc) else term(asItIs(es[i], types[i])) { t -> machine(t, types[i], es[i]) { go(i + 1, acc + it) } }
        return go(0, emptyList())
    }

    private fun term(e: IrExpression, k: (T) -> Ex): Ex {
        literal(e)?.let { return k(Whole(Num(it))) }
        when (e) {
            is IrConst -> return k(Raw(raw(e, Out(), Env(), e.type), e.type))
            is IrGetValue -> return bound[e.symbol]?.let(k) ?: if (core.isMutable(e.type)) objectTerm(e, k) else k(Raw(nameOf(e.symbol, e).let { ty(e.symbol.owner.type, e); model.single(e.type) ?: Var(it) }, e.type))
            is IrWhen -> if (e.origin != IrStatementOrigin.ANDAND && e.origin != IrStatementOrigin.OROR) return cases(e.branches, e) { term(it, k) }
            is IrContainerExpression -> return block(e) { term(it, k) }
            is IrGetObjectValue, is IrGetEnumValue -> return k(Raw(raw(e, Out(), Env(), e.type), e.type))
            is IrTypeOperatorCall -> if (e.operator == IrTypeOperator.IMPLICIT_CAST) return term(e.argument) { t ->
                // A value that the clause has computed without `null` is that value. (The Lean translator writes a null check that is no Lean then.)
                if (e.argument.type.isNullable() && !e.typeOperand.isNullable() && !loopHead && t is Raw && t.type.isNullable()) unwrap(t) { believed(e, it, k) } else believed(e, t, k) }
            is IrConstructorCall -> {
                val c = e.symbol.owner.parentAsClass; if (c !in core.classes) fail(e, "constructing ${c.kotlinFqName} in a clause")
                val ps = e.symbol.owner.parameters
                return terms(ps.indices.map { argument(e, it) }, ps.map { it.type }) { vs ->
                    if (!core.isPlain(c)) made(c, vs, e.type, k) else {
                        if (c in beginning) fail(e, "creating a ${c.name} creates another ${c.name}, without end")
                        for ((p, v) in ps.zip(vs)) bound[p.symbol] = Raw(v, p.type)
                        fun go(i: Int, values: Map<String, Ex>): Ex {
                            if (i == core.properties(c).size) { beginning.remove(c); return made(c, values.values.toList(), e.type, k) }
                            val p = core.properties(c)[i]; val t = p.backingField!!.type; beginning[c] = LinkedHashMap(values)
                            return term(p.backingField!!.initializer!!.expression) { v -> rest { machine(v, t, p) { go(i + 1, values + (p.name.asString() to it)) } } }
                        }
                        // Whatever happens: a value that a clause cannot say ends this with an exception (see `transparent`), and one that never has a value
                        // does not get to the end. A class that stayed here made the next object of it one that "creates another, without end".
                        try { go(0, emptyMap()) } finally { beginning.remove(c) }
                    }
                }
            }
            is IrCall -> {
                val f = e.symbol.owner; val op = f.name.asString(); val fq = e.fq()
                if (fq == OLD) { // only the argument is old, not what is done with it
                    val outside = before; before = true
                    try { return term(e.arguments[0]!!) { t -> before = outside; try { k(t) } finally { before = true } } } finally { before = outside }
                }
                // `x!!` that never has a value for the compiler, though `x` has a type with values (see `call`): the JVM throws there for
                // every value of `x`, so the clause is undefined, and counts as false. Read as the value of `x`, a clause behind a
                // `contract { }` that lies was proved: `ensures { r -> if (lie(x)) same(x!!) == r else false }`, and a `requires`
                // that no caller can meet on the JVM. (The Lean translator proves them.)
                if (fq == NOT_NULL && e.type.isNothing()) return term(e.arguments[0]!!) { partials++; returns++; FALSE }
                // `!!` on a value that is not `null` by its type does nothing. It counts as one all the same, for what a measure may be.
                if (fq == NOT_NULL) return term(e.arguments[0]!!) { t -> if (t is Raw && t.type.isNullable()) unwrap(t, k) else { returns++; k(t) } }
                if (fq.startsWith("kotlin.Int.") || fq.startsWith("kotlin.Long.") || fq == "kotlin.Number.toLong") {
                    arith[op]?.let { o -> return numTerm(e.arguments[0]!!) { x -> numTerm(e.arguments[1]!!) { y -> k(Whole(Op(o, x, y))) } } }
                    when (op) {
                        "div", "rem" -> return numTerm(e.arguments[0]!!) { x -> numTerm(e.arguments[1]!!) { y -> partials++; (y ne ZERO) and k(Whole(App(if (op == "div") "tdiv" else "tmod", x, y))) } }
                        "unaryMinus" -> return numTerm(e.arguments[0]!!) { k(Whole(Op(Bin.SUB, ZERO, it))) }
                        "toLong" -> return numTerm(e.arguments[0]!!) { k(Whole(it)) }
                        "toInt" -> return numTerm(e.arguments[0]!!) { partials++; inRange(false, it) and k(Whole(it)) }
                    }
                }
                val prop = f.correspondingPropertySymbol?.owner
                if (prop != null && f !in core.functions && f.parent in core.classes) {
                    if (isOwnValue(e.arguments[0]!!)) return k(Raw(ownField(prop.name.asString(), e), prop.getter!!.returnType))
                    val c = f.parentAsClass; val type = prop.getter!!.returnType
                    // The Lean translator writes the name of any property here, and Lean knows only those that a value is made of.
                    if (core.fields(c).none { it.first == prop.name.asString() }) fail(e, "property ${prop.name} is not a primary-constructor property")
                    return term(e.arguments[0]!!) { o -> present(o, e) { x -> asCase(c, x) { k(Raw(model.field(c, prop.name.asString(), x.e), type)) } } }
                }
                if (op == "copy" && f.parent in core.classes && f.origin == IrDeclarationOrigin.GENERATED_DATA_CLASS_MEMBER) {
                    val c = f.parentAsClass; val fields = core.fields(c)
                    // `present`, as for a property: the object can be the other side of `?:`, which may be `null` by the type of its variable.
                    return term(e.arguments[0]!!) { o -> present(o, e) { x ->
                        fun go(i: Int, acc: List<Ex>): Ex = if (i == fields.size) made(c, acc, e.type, k) else {
                            val (n, t) = fields[i]; val new = e.arguments[i + 1]
                            if (new == null) go(i + 1, acc + model.field(c, n, x.e)) else term(new) { v -> machine(v, t, new) { go(i + 1, acc + it) } }
                        }
                        asCase(c, x) { go(0, emptyList()) }
                    } }
                }
                if (callsFunction(e)) return invoked(e, k)
                core.lambdas[f]?.let { l -> return creating(e, f, l, k) }
                if (f in core.functions) {
                    // A clause never speaks about a call that changes an object: there is no value of such a call that a claim could name.
                    // The flow check refuses it in a clause that the program wrote, and a call that keeps an object as well; this is for the claim
                    // about what a function with one expression computes (`transparent`), which is then left out. (The Lean translator writes it,
                    // and Lean refuses the text.) A call that keeps an object has a value like every other call, and that claim speaks about it,
                    // as the Lean translator's does: `fun mk(k: Int) = Ate(Counter(k))`, where the first value of a property is `eat(c)`.
                    f.parameters.firstOrNull { core.mode(f, it) == Mode.CHANGE }?.let { fail(e, "a contract can only look at objects, and ${f.name} may change or keep '${it.name}'") }
                    return terms(f.parameters.indices.map { argument(e, it) }, f.parameters.map { it.type }) { vs -> bind(f, vs, k) }
                }
            }
            else -> {}
        }
        if (e is IrCall && e.fq() == "kotlin.Boolean.not") return term(e.arguments[0]!!) { t -> present(t, e) { k(Raw(Not(truth(it, e)), e.type)) } }
        // A condition as a value, for example as an argument: one case for each answer.
        if (e is IrWhen || e is IrTypeOperatorCall && (e.operator == IrTypeOperator.INSTANCEOF || e.operator == IrTypeOperator.NOT_INSTANCEOF) ||
            range(e) != null || e is IrCall && (e.fq() == EQUALS || comparison(e) != null)) {
            val before = partials
            val yes = prop(e, true)
            // Nothing in it can fail, so it is either true or false, and the claim does not have to be written twice.
            if (partials == before) return k(Raw(yes, e.type))
            val then = k(Raw(TRUE, e.type)); val no = prop(e, false)
            return either(both(yes, then), both(no, k(Raw(FALSE, e.type))))
        }
        fail(e, "this expression is not supported in a contract clause")
    }

    /** The number of a `decreases` clause. With `if`/`when` it is the number of the branch that is taken, see [number]. */
    private fun measure(e: IrExpression): Ex {
        if (e is IrTypeOperatorCall && e.operator == IrTypeOperator.IMPLICIT_CAST) return measure(e.argument)
        if (numeric(e.type)) {
            // The Lean translator reads the number out of a value that may be `null`, which is no Lean.
            if (e.type.isNullable()) fail(e, "a decreases measure that may be null is not supported")
            var r: Ex? = null; val before = returns
            r = number(e)
            // A measure is a number, and what a call returns is only known inside of a claim. That a divisor is not 0 doesn't matter here: nobody calculates the measure.
            if (returns != before) fail(e, "a decreases measure cannot call functions or use '!!'; keep the number in a variable, and say in an invariant or 'requires' what it stands for")
            return r ?: fail(e, "internal error: this decreases measure has no value")
        }
        if (e is IrGetValue && e.type.nonNull().classOrNull?.owner in core.classes) {
            if (core.isMutable(e.type)) {
                val p = placeOf(e)
                if (p.path.isNotEmpty()) fail(e, "this object is a part of another one; use the whole object as measure")
                val type = rootTypes[p.root] ?: e.symbol.owner.type
                return model.size(type, objectName(p.root)) ?: fail(e, "internal error: a value of the type ${type.render()} has no size")
            }
            return model.size(e.type, Var(nameOf(e.symbol, e))) ?: fail(e, "internal error: a value of the type ${e.type.render()} has no size")
        }
        fail(e, "a decreases measure is an Int, a Long, or a value of a core type")
    }

    /**
     * The number that the measure [e] stands for; null if it has none. A measure that is an `if` or a `when` is the number of the
     * branch that is taken: `decreases { if (a > b) a - b else b - a }` is the distance of the two. (The Lean translator takes the
     * number of the last branch, whatever the conditions say, and so did this one: the measure above was `b - a`, and a function
     * that is true with it was rejected.)
     *
     * Whatever number this gives, a proof with it is a proof that the code ends: the number is computed from the same values at
     * every place, it is cut off at 0, and every round and every call has to make it smaller. So a condition that cannot be
     * computed (it divides by 0) is no danger: the measure is then the number behind `else`. A branch that never has a value is
     * left out for the same reason. What is not followed is an `if` inside of a calculation, as in `10 - (if (c) a else b)`: there
     * the number is still that of the last branch, as in the Lean translator.
     */
    private fun number(e: IrExpression): Ex? {
        // `when (x) { .. }` is a block with a name for `x` in front of the branches.
        if (e is IrContainerExpression && e.statements.size > 1 && e.statements.dropLast(1).all { it is IrVariable && !it.isVar } && e.statements.last() is IrWhen) {
            for (s in e.statements.dropLast(1)) { s as IrVariable; var ways = 0; term(s.initializer!!) { bound[s.symbol] = it; ways++; TRUE }; if (ways != 1) return last(e) }
            return number(e.statements.last() as IrExpression)
        }
        if (e is IrWhen && e.origin != IrStatementOrigin.ANDAND && e.origin != IrStatementOrigin.OROR) {
            val live = e.branches.filter { !it.result.type.isNothing() }
            var r = number(live.lastOrNull()?.result ?: return null) ?: return null
            for (b in live.dropLast(1).asReversed()) r = Cond(prop(b.condition, true), number(b.result) ?: return null, r)
            return r
        }
        return last(e)
    }
    /** The number that [e] has on the last of its ways. */
    private fun last(e: IrExpression): Ex? { var r: Ex? = null; term(e) { r = num(it, e); TRUE }; return r }

    // ---------------------------------------------------------------- contract

    /** Facts that hold for every value of the parameter types, because their constructors check them. */
    private fun givenByTypes(): List<Clause> = params.mapNotNull { p -> model.invariant(p.type, Var(p.viper), fresh)?.let { Clause(loc(p.at, "value of type ${p.type.render()}"), it) } }

    private fun ensures(): List<Clause> {
        val ofResult = model.invariant(fn.returnType, Var(RESULT), fresh)?.takeIf { fn !is IrConstructor }?.let { Clause(loc(fn, "init check of the result"), it) }
        // `init check of P at the end` and `unchanged parts of P` for every lent object come here, in this order.
        // Objects come back with their class invariant, and nothing has changed in them that the code never touches.
        val ends = lent.associate { it.index to Var(it.variable) }
        val back = changed.flatMap { p ->
            val i = fn.parameters.indexOf(p.at); val now = ends.getValue(i)
            listOfNotNull(model.invariant(p.type, now, fresh)?.let { Clause(loc(p.at, "init check of ${p.name} at the end"), it) },
                unchanged(p.type, (effects ?: fail(fn, "internal error: nothing says what $label changes")).of(fn, i), Var(p.viper), now, p.at)?.let { Clause(loc(p.at, "unchanged parts of ${p.name}"), it) })
        }
        val atEnd = { r: Root -> changed.firstOrNull { (it.at as IrValueParameter).symbol == r.key }?.let { ends.getValue(fn.parameters.indexOf(it.at)) } ?: atStart(r) }
        return listOfNotNull(ofResult) + back + clauses.filter { it.fq() == DSL + "ensures" }.flatMap { c ->
            val l = c.lambda()
            l.parameters.singleOrNull()?.let { p ->
                if (p.type != fn.returnType) fail(c, "ensures talks about ${p.type.render()}, but $label returns ${fn.returnType.render()}")
                bound[p.symbol] = Raw(if (unit) UNIT_VALUE else Var(RESULT), p.type)
            }
            conjuncts(l.single()).map { Clause(loc(it, "ensures of $label"), with(atEnd) { prop(it, true) }) }
        }
    }

    fun contract(): Contract {
        if (fn is IrConstructor) {
            val c = fn.parentAsClass
            val own = Clause(loc(core.requirements(c).first(), "init check of ${c.name}"), Var(RESULT) eq model.own(c, params.map { Var(it.viper) }))
            return Contract(fn, file, name, params, types, result, givenByTypes(), emptyList(), listOf(own), null, false)
        }
        val req = clauses.filter { it.fq() == DSL + "requires" }.flatMap { conjuncts(it.lambda().single()) }.map { Clause(loc(it, "requires of $label"), prop(it, true)) }
        val ens = ensures() + transparent()
        val m = clauses.singleOrNull { it.fq() == DSL + "decreases" }?.let { measure(it.lambda().single()) }
        // Two measures of a recursive function: without this, the next line says that it needs one. (The Lean translator says that.)
        if (recursive) clauses.filter { it.fq() == DSL + "decreases" }.getOrNull(1)?.let { fail(it, "more than one 'decreases' clause; a function has one measure") }
        if (recursive && m == null) fail(fn, "recursive core function ${fn.name} needs a 'decreases { }' measure")
        allRead(clauses, setOf(DSL + "requires", DSL + "ensures", DSL + "decreases"), "a function", "an invariant belongs at the start of a loop body")
        return Contract(fn, file, name, params, types, result, givenByTypes(), req, ens, m, recursive, lent).also { if (lifted != null) it.creation = creation(it) }
    }

    /** A function that is one expression and has no `ensures` tells its callers what it computes. This is proved like any other contract. */
    private fun transparent(): List<Clause> {
        if (recursive || changed.isNotEmpty() || clauses.any { it.fq() == DSL + "ensures" }) return emptyList()
        val body = (statements.drop(clauses.size).singleOrNull() as? IrReturn)?.value ?: return emptyList()
        val claim = try {
            val t = fn.returnType
            when {
                t.isUnit() -> return emptyList()
                t.isBoolean() -> { val yes = both(Var(RESULT), prop(body, true)); either(yes, both(Not(Var(RESULT)), prop(body, false))) }
                numeric(t) && !t.isNullable() -> numTerm(body) { toInt(Var(RESULT), t, body) eq it }
                else -> term(body) { v -> machine(v, t, body) { model.equal(t, Var(RESULT), it) } }
            }
        } catch (u: Unsupported) {
            // What a clause cannot say is left out, as in the Lean translator. What this translator cannot say yet is an error like everywhere.
            if (u.message?.startsWith(NOT_YET) == true) throw u
            return emptyList()
        }
        return listOf(Clause(loc(body, "value of $label"), claim))
    }
}

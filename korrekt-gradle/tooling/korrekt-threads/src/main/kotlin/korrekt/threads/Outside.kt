package korrekt.threads

import korrekt.frontend.*
import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.declarations.*
import org.jetbrains.kotlin.ir.expressions.*
import org.jetbrains.kotlin.ir.symbols.IrValueSymbol
import org.jetbrains.kotlin.ir.types.*
import org.jetbrains.kotlin.ir.util.*
import org.jetbrains.kotlin.ir.visitors.*

/*
 * Code outside of the core is not proved, but the proofs rely on it in one point: only one thread at a time uses a mutable object of the core.
 *
 * So such an object is either local or in a `Guarded`. Local means: in variables, parameters and results, whose type says what it is. It is never
 * in a property, in a collection, or in a lambda that may run later or in another thread. Then only the thread that has it can reach it.
 * What goes into a `Guarded` is new, so nobody else has it, and what `change` and `look` hand out cannot leave them.
 *
 * All this can be seen in each function alone. It is stricter than necessary, because there are no markers and nothing is tracked.
 */
class OutsideCheck(private val facts: Facts, private val files: List<IrFile>, private val allFiles: Set<IrFile>, private val wrong: (IrFile, IrElement, String) -> Unit) {
    private lateinit var file: IrFile
    /** The last call with a place in the code, for everything that the compiler adds without one. */
    private var near: IrElement? = null
    private fun no(e: IrElement, text: String) = wrong(file, if (e.startOffset < 0) near ?: e else e, text)

    /** IN_PLACE: the lambda of an inline function. CHANGE, LOOK: of a `Guarded`. LATER: any other one, which may be called at any time, by any thread. */
    private enum class Kind { FUNCTION, IN_PLACE, CHANGE, LOOK, LATER }
    private val scopes = ArrayList<Kind>()
    /** The scope in which something is declared. */
    private val declaredIn = HashMap<IrValueSymbol, Int>()
    /** What `look` hands out. */
    private val readOnly = HashSet<IrValueSymbol>()
    private val kinds = HashMap<IrFunction, Kind>()

    fun run() = files.forEach { f -> file = f; f.acceptChildrenVoid(Visitor()) }

    private fun mutable(t: IrType) = facts.isMutable(t)
    private fun name(t: IrType) = t.classFqName?.shortName()?.asString() ?: t.render()
    /** A mutable object that is part of something else, for example of a list. Functions only pass it on, and their code is checked as well. */
    private fun inside(t: IrType): IrType? = if (t.isFunctionType() || t.classFqName == GUARDED) null else t.arguments().firstNotNullOfOrNull { a -> a?.let { if (mutable(it)) it else inside(it) } }
    private fun isScopeFunction(f: IrFunction) = f.fqNameWhenAvailable?.asString()?.let { it in scopeFunctions && it != "kotlin.repeat" } == true
    /** These return their receiver. */
    private val passing = setOf("kotlin.also", "kotlin.apply", "kotlin.takeIf", "kotlin.takeUnless")
    private val generic = setOf("kotlin.checkNotNull", "kotlin.requireNotNull", NOT_NULL)

    /** The expressions whose value [e] can have. */
    private fun values(e: IrExpression?): List<IrExpression> = when (e) {
        null -> emptyList()
        is IrContainerExpression -> values(e.statements.lastOrNull() as? IrExpression)
        is IrWhen -> e.branches.flatMap { values(it.result) }
        is IrTry -> values(e.tryResult) + e.catches.flatMap { values(it.result) }
        is IrTypeOperatorCall -> if (e.operator == IrTypeOperator.IMPLICIT_COERCION_TO_UNIT || e.operator == IrTypeOperator.INSTANCEOF || e.operator == IrTypeOperator.NOT_INSTANCEOF) listOf(e) else values(e.argument)
        else -> listOf(e)
    }
    /** [e] ends up in a place of type [t]. If that is not the type of the object, nobody can follow it any more. */
    private fun into(e: IrExpression?, t: IrType) = values(e).forEach { v -> becomes(v, v.type, t) }
    private fun becomes(at: IrElement, from: IrType, to: IrType) {
        if (to.isUnit() || mutable(to)) return
        if (mutable(from)) no(at, "here a ${name(from)} becomes '${to.classFqName?.shortName() ?: "T"}', and then nobody can see that only one thread uses it")
        else hidden(from, to)?.let { no(at, "the type of this function does not say that it gets or returns a ${name(it)}, and then nobody can see that only one thread uses it. Write a lambda here") }
    }
    /** Functions can change their type, too: an `(Any) -> Unit` is a `(Counter) -> Unit`, but it does not know that its argument is a `Counter`. */
    private fun hidden(from: IrType, to: IrType): IrType? {
        if (to.isUnit() || from.isNothing() || from.isNullableNothing()) return null
        val c = to.nonNull().classOrNull?.owner ?: return results(from)
        val sam = if (c.isFun) c.functions.singleOrNull { it.modality == Modality.ABSTRACT } else null
        val b = if (sam != null) sam.parameters.drop(1).map { it.type } + sam.returnType else to.arguments()
        if (sam != null && !from.isFunctionType()) return null // Its code has the same types.
        if (b.isEmpty()) return results(from)
        val a = if (from.isFunctionType() && (sam != null || to.isFunctionType())) from.arguments() else from.asSuper(c)?.arguments()
        if (a == null || a.size != b.size) return mentioned(to) ?: results(from)
        if (sam == null && !to.isFunctionType()) return a.zip(b).firstNotNullOfOrNull { (x, y) -> if (x == null || y == null) y?.let { mentioned(it) } ?: x?.let { results(it) } else if (x == y) null else hidden(x, y) ?: hidden(y, x) }
        for (i in b.indices) { val last = i == b.lastIndex
            val x = (if (last) a[i] else b[i]) ?: continue; val y = if (last) b[i] else a[i]
            if (y == null || !mutable(y) && !y.isUnit()) (if (mutable(x)) x else if (y != null) hidden(x, y) else null)?.let { return it }
        }
        return null
    }
    /** A mutable object that a function in [t] gets or returns. */
    private fun mentioned(t: IrType): IrType? = t.arguments().firstNotNullOfOrNull { a -> a?.let { if (mutable(it)) it else mentioned(it) } }
    private fun results(t: IrType): IrType? = (if (t.isFunctionType()) t.arguments().takeLast(1) else t.arguments()).firstNotNullOfOrNull { a -> a?.let { if (mutable(it)) it else results(it) } }
    private fun holds(at: IrElement, t: IrType, what: String): Boolean {
        val m = if (mutable(t)) t else inside(t) ?: return false
        no(at, "$what cannot hold a ${name(m)}: other threads could reach it there. Keep a 'Guarded<${name(m)}>' instead"); return true
    }

    /** Does only this expression know the object, so that it can move into a `Guarded`? */
    private fun isNew(e: IrExpression?): Boolean = values(e).all { v -> when {
        v.isNull() || v.type.isNothing() -> true
        v is IrFunctionAccessExpression && v.fq() == NOT_NULL -> isNew(v.arguments[0])
        v is IrCall && v.fq() in passing ->
            isNew(v.arguments[0]).also { literalFunction(v.arguments[1])?.let { l -> kinds[l.function] = Kind.CHANGE } }
        v is IrFunctionAccessExpression && facts.isCore(v.symbol.owner) && v.symbol.owner.let { f -> f is IrConstructor || (f as IrSimpleFunction).correspondingPropertySymbol == null } ->
            v.arguments.withIndex().all { (i, a) -> facts.mode(v.symbol.owner, i) != Mode.TAKE || isNew(a) }
        else -> false
    } }
    private fun IrFunctionAccessExpression.fq() = symbol.owner.fqNameWhenAvailable?.asString()

    private inner class Visitor : IrVisitorVoid() {
        private fun scope(k: Kind, body: () -> Unit) { scopes += k; try { body() } finally { scopes.removeLast() } }
        private fun declare(v: IrValueDeclaration) { declaredIn.putIfAbsent(v.symbol, scopes.lastIndex) }

        override fun visitElement(element: IrElement) = element.acceptChildrenVoid(this)
        override fun visitClass(declaration: IrClass) = scope(if (declaration.isLocal) Kind.LATER else Kind.FUNCTION) {
            declaration.primaryConstructor?.parameters?.forEach { declare(it) }
            for (t in declaration.superTypes) if (inside(t) != null) holds(declaration, t, "'${t.classFqName?.shortName()}'")
            super.visitClass(declaration)
        }
        override fun visitFunction(declaration: IrFunction) {
            if (declaration.isFakeOverride) return
            // Whoever calls the overridden function only knows its type.
            if (declaration is IrSimpleFunction) declaration.overriddenSymbols.forEach { o -> becomes(declaration, declaration.returnType, o.owner.returnType) }
            val lambda = declaration.origin == IrDeclarationOrigin.LOCAL_FUNCTION_FOR_LAMBDA
            scope(kinds[declaration] ?: if (lambda || declaration.isLocal) Kind.LATER else Kind.FUNCTION) { super.visitFunction(declaration) }
        }
        override fun visitValueParameter(declaration: IrValueParameter) {
            declare(declaration)
            inside(declaration.type)?.let { holds(declaration, declaration.type, "'${declaration.type.classFqName?.shortName()}'") }
            into(declaration.defaultValue?.expression, declaration.type); super.visitValueParameter(declaration)
        }
        override fun visitVariable(declaration: IrVariable) {
            declare(declaration)
            // `a?.b` first gives `a` a name.
            if (declaration.origin == IrDeclarationOrigin.IR_TEMPORARY_VARIABLE && !declaration.isVar && mutable(declaration.type) && isChain(declaration.initializer)) {
                var root = declaration.initializer!!; while (root !is IrGetValue) root = if (root is IrTypeOperatorCall) root.argument else (root as IrCall).arguments[0]!!
                declaredIn[declaration.symbol] = declaredIn[root.symbol] ?: 0
                if (isReadOnly(declaration.initializer)) readOnly += declaration.symbol
                return
            }
            if (declaration.origin == IrDeclarationOrigin.IR_TEMPORARY_VARIABLE && !declaration.isVar && isReadOnly(declaration.initializer)) { readOnly += declaration.symbol; return reading(declaration.initializer!!) }
            if (inside(declaration.type) != null) holds(declaration, declaration.type, "'${declaration.type.classFqName?.shortName()}'") else into(declaration.initializer, declaration.type)
            super.visitVariable(declaration)
        }
        override fun visitField(declaration: IrField) {
            if (!holds(declaration.correspondingPropertySymbol?.owner ?: declaration, declaration.type, "a property")) into(declaration.initializer?.expression, declaration.type)
            super.visitField(declaration)
        }
        override fun visitReturn(expression: IrReturn) { (expression.returnTargetSymbol.owner as? IrFunction)?.let { into(expression.value, it.returnType) }; super.visitReturn(expression) }
        override fun visitVararg(expression: IrVararg) {
            for (e in expression.elements) if (e is IrSpreadElement) into(e.expression, expression.type) else values(e as IrExpression).forEach { if (!holds(it, it.type, "an array")) into(it, expression.varargElementType) }
            super.visitVararg(expression)
        }
        override fun visitSetField(expression: IrSetField) { into(expression.value, expression.symbol.owner.type); super.visitSetField(expression) }

        override fun visitSetValue(expression: IrSetValue) {
            val v = expression.symbol.owner
            into(expression.value, v.type)
            if (mutable(v.type)) {
                val from = (declaredIn[v.symbol] ?: 0) + 1
                if (scopes.drop(from).any { it == Kind.CHANGE || it == Kind.LOOK }) no(expression, "'${v.readable()}' is declared outside of this lambda. It could keep the object after the lock is released")
                captured(expression, v)
            }
            super.visitSetValue(expression)
        }
        private fun captured(at: IrElement, v: IrValueDeclaration): Boolean {
            if (scopes.drop((declaredIn[v.symbol] ?: 0) + 1).none { it == Kind.LATER }) return false
            no(at, "this code may run later or in another thread, so it cannot use '${v.readable()}': ${Facts.CHANGES}"); return true
        }
        override fun visitGetValue(expression: IrGetValue) {
            if (!mutable(expression.type)) return
            if (!captured(expression, expression.symbol.owner) && expression.symbol in readOnly) onlyLook(expression)
        }
        private fun onlyLook(e: IrExpression) = no(e, "inside of 'look' nothing can change, so the object can only be used directly: read its properties, and call functions that '@Borrow' it")

        /** An object that `look` hands out, or a part of it. */
        private fun isReadOnly(e: IrExpression?): Boolean = when (e) {
            is IrGetValue -> e.symbol in readOnly
            is IrTypeOperatorCall -> isReadOnly(e.argument)
            is IrCall -> mutable(e.type) && (e.fq() == NOT_NULL || e.symbol.owner.correspondingPropertySymbol?.owner?.getter == e.symbol.owner || e.fq() in passing) && isReadOnly(e.arguments.firstOrNull())
            else -> false
        }
        /** Looks into [e], which is used in a way that changes nothing. */
        private fun reading(e: IrExpression) { when (e) {
            is IrGetValue -> captured(e, e.symbol.owner)
            is IrTypeOperatorCall -> reading(e.argument)
            is IrCall -> if (e.fq() in passing) { legal = e; visitFunctionAccess(e) } else reading(e.arguments[0]!!)
            else -> e.acceptVoid(this)
        } }
        private var legal: IrElement? = null
        private val conversions = setOf(IrTypeOperator.CAST, IrTypeOperator.SAFE_CAST, IrTypeOperator.IMPLICIT_CAST, IrTypeOperator.SAM_CONVERSION)

        override fun visitStringConcatenation(expression: IrStringConcatenation) = expression.arguments.forEach { if (isReadOnly(it)) reading(it) else it.acceptVoid(this) }

        override fun visitTypeOperator(expression: IrTypeOperatorCall) {
            if (expression.operator in conversions && mutable(expression.typeOperand) && !mutable(expression.argument.type) && !expression.argument.type.isNothing() && !expression.argument.type.isNullableNothing())
                no(expression, "nobody can see where this ${name(expression.typeOperand)} comes from and who else uses it")
            else if (expression.operator in conversions && !mutable(expression.argument.type)) becomes(expression, expression.argument.type, expression.typeOperand)
            super.visitTypeOperator(expression)
        }

        override fun visitRichFunctionReference(expression: IrRichFunctionReference) {
            if (!keeps(expression.boundValues)) super.visitRichFunctionReference(expression)
        }
        override fun visitRichPropertyReference(expression: IrRichPropertyReference) { if (!keeps(expression.boundValues)) super.visitRichPropertyReference(expression) }
        private fun keeps(bound: List<IrExpression>): Boolean {
            no(bound.firstOrNull { mutable(it.type) } ?: return false, "this function may be called later or in another thread, so it cannot keep the ${name(bound.first { mutable(it.type) }.type)}: ${Facts.CHANGES}"); return true
        }

        override fun visitFunctionAccess(expression: IrFunctionAccessExpression) {
            val f = expression.symbol.owner; val fq = expression.fq(); val scopeFunction = isScopeFunction(f)
            val guarded = (f.parent as? IrClass)?.fqNameWhenAvailable == GUARDED
            if (expression.startOffset >= 0) near = expression
            if (guarded && f !is IrConstructor && expression.dispatchReceiver?.type?.arguments()?.singleOrNull()?.let { mutable(it) } != true) return no(expression, "the type of this 'Guarded' does not say what is in it")
            if (expression is IrCall && mutable(expression.type) && isReadOnly(expression) && legal !== expression) return onlyLook(expression)
            // `steady` parts of a captured object are always readable.
            val property = (f as? IrSimpleFunction)?.correspondingPropertySymbol?.owner
            if (property != null && f == property.getter && facts.isSteady(property) && !mutable(expression.type) && facts.trouble(expression.type, allFiles) == null && isChain(expression.arguments[0])) return
            if (guarded && f is IrConstructor) guard(expression)
            if (guarded && f !is IrConstructor) (expression as? IrCall)?.typeArguments?.firstOrNull()?.let { r ->
                if (mutable(r) || inside(r) != null) no(expression, "'${f.name}' cannot return the object: then it could be used without the lock")
            }
            else if (!guarded && !facts.isCore(f)) expression.typeArguments.forEach { a -> if (a != null) {
                if (inside(a) != null) holds(expression, a, "'${a.classFqName?.shortName()}'")
                else if (mutable(a) && !scopeFunction && fq !in generic) no(expression, "'${f.name}' works with any type, so nobody knows what it does with a ${name(a)}. Only one thread at a time may use it")
            } }
            expression.arguments.forEachIndexed { i, a ->
                if (a == null) return@forEachIndexed
                val p = f.parameters[i]
                val look = guarded && f.name.asString() == "look"
                if (a is IrFunctionExpression) kinds.getOrPut(a.function) { if (guarded) (if (look) Kind.LOOK else Kind.CHANGE) else if (f.isInline && !p.isNoinline && !p.isCrossinline) Kind.IN_PLACE else Kind.LATER }
                if (p.type.isFunctionType() && (look || scopeFunction && isReadOnly(expression.arguments[0]))) {
                    val code = literalFunction(a)?.function
                    if (code != null) code.parameters.filter { mutable(it.type) }.forEach { readOnly += it.symbol }
                    else if (a !is IrRichPropertyReference) no(a, "inside of 'look' nothing can change, but nobody can see what this function does with the object. Write a lambda here")
                }
                val same = fq == EQUALS || fq == EQUALS_SAME
                if (same && isChain(a) && (fq == EQUALS_SAME || expression.arguments.any { it!!.isNull() })) return@forEachIndexed // only compares references
                if (!same && p.kind != IrParameterKind.DispatchReceiver) into(a, place(expression, i))
                val looks = same || scopeFunction && i == 0 || facts.isCore(f) && facts.mode(f, i) == Mode.READ || fq == NOT_NULL
                if (looks && isReadOnly(a)) reading(a) else a.acceptVoid(this)
            }
        }
        /** The type of the place that argument [i] goes to, with everything that is known about its type parameters. */
        private fun place(e: IrFunctionAccessExpression, i: Int): IrType {
            val f = e.symbol.owner; val c = f.parent as? IrClass
            val known = (f.allTypeParameters.zip(e.typeArguments) + (if (f is IrConstructor || c == null) emptyList() else c.typeParameters.zip(e.dispatchReceiver?.type?.asSuper(c)?.arguments().orEmpty())))
            return f.parameters[i].type.substitute(known.mapNotNull { (p, a) -> a?.let { p.symbol to it } }.toMap())
        }

        /** `a.b.c`, starting with a variable that never changes. */
        private fun isChain(e: IrExpression?): Boolean = e is IrGetValue && (e.symbol.owner as? IrVariable)?.isVar != true || e is IrTypeOperatorCall && isChain(e.argument) || e is IrCall && e.symbol.owner.correspondingPropertySymbol?.owner?.let { it.getter == e.symbol.owner && facts.isSteady(it) } == true && isChain(e.arguments[0])

        private fun guard(e: IrFunctionAccessExpression) {
            val a = e.arguments.last { it != null } ?: return; val c = a.type.nonNull().classOrNull?.owner
            if (c == null || !facts.isMutable(c)) return no(e, "a 'Guarded' is for mutable objects of a verified core, and ${name(a.type)} is none. Nobody checks here what happens to other objects")
            facts.unportable(c)?.let { no(e, "several threads will call the function in $it, so its type has to be '@Portable'") }
            if (!isNew(a)) no(a, "only a new object can be put into a 'Guarded', for example 'Guarded(${c.name}(..))'. Whoever has this one already could use it without the lock")
        }
    }
}

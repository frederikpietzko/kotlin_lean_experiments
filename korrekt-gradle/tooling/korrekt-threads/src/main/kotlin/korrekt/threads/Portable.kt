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

const val EQUALS_SAME = "kotlin.internal.ir.EQEQEQ"

fun IrValueDeclaration.readable(): String = name.asString().let { n ->
    // `a.n++` and `a?.n` make variables of their own for `a`.
    val x = if (this is IrVariable && origin != IrDeclarationOrigin.DEFINED) initializer else null
    when { x is IrGetValue -> x.symbol.owner.readable(); x is IrGetObjectValue -> x.symbol.owner.name.asString(); n == "<this>" || n.startsWith("\$this") -> "this"; x != null -> "an object"; else -> n }
}

/** Every function that ends up in a place of type `@Portable (..) -> ..` must be one that any thread can call. */
class PortableCheck(private val facts: Facts, private val files: List<IrFile>, private val core: Set<IrFile>, private val wrong: (IrFile, IrElement, String) -> Unit) {
    private val here = files.toSet()
    private lateinit var file: IrFile
    /** For functions that can be overridden: who does it in this module. */
    private val overriders: Map<IrSimpleFunction, List<IrSimpleFunction>> by lazy {
        files.flatMap { elements(it) }.filterIsInstance<IrSimpleFunction>().flatMap { f -> f.overriddenSymbols.map { it.owner to f } }.groupBy({ it.first }, { it.second })
    }

    fun run() = files.forEach { f -> file = f; f.acceptVoid(Slots()) }

    /** Finds the places that ask for a portable function. */
    private inner class Slots : IrVisitorVoid() {
        override fun visitElement(element: IrElement) = element.acceptChildrenVoid(this)
        override fun visitFunctionAccess(expression: IrFunctionAccessExpression) {
            // What `parallel` needs in the core is checked together with ownership.
            val f = expression.symbol.owner
            f.parameters.zip(expression.arguments).forEach { (p, a) ->
                if (file in core && f.fqNameWhenAvailable?.asString() == PARALLEL && literalFunction(a) != null) half(a!!) else flows(a, p.type)
            }
            super.visitFunctionAccess(expression)
        }
        override fun visitVariable(declaration: IrVariable) { flows(declaration.initializer, declaration.type); super.visitVariable(declaration) }
        override fun visitField(declaration: IrField) { flows(declaration.initializer?.expression, declaration.type); super.visitField(declaration) }
        override fun visitSetField(expression: IrSetField) { flows(expression.value, expression.symbol.owner.type); super.visitSetField(expression) }
        override fun visitSetValue(expression: IrSetValue) { flows(expression.value, expression.symbol.owner.type); super.visitSetValue(expression) }
        override fun visitValueParameter(declaration: IrValueParameter) { flows(declaration.defaultValue?.expression, declaration.type); super.visitValueParameter(declaration) }
        override fun visitReturn(expression: IrReturn) {
            (expression.returnTargetSymbol.owner as? IrFunction)?.let { f -> if (!f.isLambda()) flows(expression.value, f.returnType) }
            super.visitReturn(expression)
        }
        override fun visitSimpleFunction(declaration: IrSimpleFunction) {
            // Whoever calls the overridden function relies on what is written there.
            if (declaration.origin == IrDeclarationOrigin.DEFINED || declaration.origin == IrDeclarationOrigin.DEFAULT_PROPERTY_ACCESSOR) for (o in declaration.overriddenSymbols.map { it.owner }) {
                if (marked(o.returnType) && !marked(declaration.returnType)) wrong(file, declaration, "${declaration.name} overrides a function or property with a '@Portable' result, so it needs the marker as well")
                declaration.parameters.zip(o.parameters).forEach { (p, q) -> if (marked(p.type) && !marked(q.type)) wrong(file, p, "callers of the overridden function do not know that '${p.name}' has to be '@Portable'") }
            }
            super.visitSimpleFunction(declaration)
        }
    }
    /** One half of a `parallel` in the core. The objects that it changes are the business of the [FlowChecker], but nobody can see what is in a function. */
    private fun half(e: IrExpression) {
        val all = elements(e); val own = all.filterIsInstance<IrValueDeclaration>().map { it.symbol }.toSet<Any>()
        for (x in all) if (x is IrGetValue && x.symbol !in own) {
            val t = x.symbol.owner.type; val v = x.symbol.owner.readable()
            if (t.isFunctionType() && !t.isPortable()) wrong(file, x, "both halves of 'parallel' may run at the same time, so '$v' has to be a '@Portable' function")
            else t.nonNull().classOrNull?.owner?.let { facts.unportable(it) }?.let { wrong(file, x, "both halves of 'parallel' may run at the same time, but the function in $it, a part of '$v', is not '@Portable'") }
        }
    }
    private fun IrFunction.isLambda() = origin == IrDeclarationOrigin.LOCAL_FUNCTION_FOR_LAMBDA
    private fun marked(t: IrType) = t.isFunctionType() && t.isPortable()

    /** [e] ends up in a place of type [t]. Only what a declaration says is believed: an inferred type could promise what nobody has checked. */
    private fun flows(e: IrExpression?, t: IrType) {
        if (e == null || !marked(t) || e.isNull() || e.type.isNothing()) return
        fun unknown(what: String) = wrong(file, e, "$what is not known to be '@Portable', but this place needs a function that any thread can call. Mark its type, or write a lambda here")
        literalFunction(e)?.let { l ->
            for (b in l.bound) facts.trouble(b.type, here)?.let { wrong(file, b, "a '@Portable' function cannot keep what is in front of '::': $it") }
            return Body(null, "", HashSet(l.function.parameters.map { it.symbol }), HashSet()).walk(l.function.body)
        }
        when (e) {
            is IrContainerExpression -> flows(e.statements.lastOrNull() as? IrExpression, t)
            is IrWhen -> e.branches.forEach { flows(it.result, t) }
            is IrTry -> { flows(e.tryResult, t); e.catches.forEach { flows(it.result, t) } }
            is IrTypeOperatorCall -> flows(e.argument, t)
            is IrGetValue -> e.symbol.owner.let { v -> when {
                v is IrValueParameter && marked(v.type) && !(v.parent as IrFunction).isLambda() -> {}
                v is IrVariable && !v.isVar && v.initializer != null -> flows(v.initializer, t)
                v is IrVariable && marked(v.type) && v.origin == IrDeclarationOrigin.DEFINED -> {} // whatever is assigned is checked there
                else -> unknown("'${v.readable()}'")
            } }
            is IrGetField -> if (!marked(e.symbol.owner.type)) unknown("'${e.symbol.owner.name}'")
            is IrCall -> if (e.fq() == NOT_NULL) flows(e.arguments[0], t) else if (!marked(e.symbol.owner.returnType)) unknown("'${(e.symbol.owner.correspondingPropertySymbol?.owner?.name ?: e.symbol.owner.name)}'")
            else -> unknown("this function")
        }
    }

    /** The code of a portable function. [own]: what it declares itself. [via]: the call in it that leads to the code that is looked at now. */
    private inner class Body(private val via: IrElement?, private val how: String, private val own: HashSet<IrValueSymbol>, private val seen: HashSet<IrFunction>) : IrVisitorVoid() {
        fun walk(e: IrElement?) { e?.acceptVoid(this) }
        private fun no(e: IrElement, name: String, why: String) = wrong(file, via ?: e, "a '@Portable' function cannot use '$name'$how: $why")
        private val changes = "it is a 'var', and another thread could change it at the same time; copy it into a 'val' first"

        override fun visitElement(element: IrElement) = element.acceptChildrenVoid(this)
        override fun visitValueParameter(declaration: IrValueParameter) { own += declaration.symbol; super.visitValueParameter(declaration) }
        override fun visitVariable(declaration: IrVariable) {
            // A second name for something from around the function is as harmless, or not, as the first one. `a?.b` makes such names.
            val x = declaration.initializer
            if (x != null && !declaration.isVar && isOutside(x) && facts.trouble(x.type, here) != null) return
            own += declaration.symbol; super.visitVariable(declaration)
        }

        private fun getter(e: IrExpression) = (e as? IrCall)?.symbol?.owner?.let { f -> f.correspondingPropertySymbol?.owner?.takeIf { it.getter == f } }
        /** A property that never changes, and whose getter does nothing else. */
        private fun isSteady(p: IrProperty) = facts.isSteady(p) || !p.isVar && !p.isDelegated && !p.isLateinit && (p.parent as? IrClass)?.let { it.fileOrNull in here && p.modality == Modality.FINAL } == true &&
            p.backingField != null && p.getter?.origin == IrDeclarationOrigin.DEFAULT_PROPERTY_ACCESSOR
        /** Where a chain of `val`s such as `a.b.c` starts. */
        private fun root(e: IrExpression): IrExpression = when {
            e is IrTypeOperatorCall && (e.operator == IrTypeOperator.IMPLICIT_CAST || e.operator == IrTypeOperator.IMPLICIT_NOTNULL) -> root(e.argument)
            e is IrCall && e.fq() == NOT_NULL -> root(e.arguments[0]!!)
            e is IrCall && e.dispatchReceiver != null && getter(e)?.let { isSteady(it) } == true -> root(e.dispatchReceiver!!)
            else -> e
        }
        private fun isOutside(e: IrExpression): Boolean = when (val r = root(e)) {
            is IrGetValue -> r.symbol !in own && !isVar(r.symbol)
            is IrGetObjectValue -> !r.type.isUnit()
            is IrCall -> getter(r)?.let { it.parent !is IrClass && !it.isVar && !it.isDelegated } == true
            else -> false
        }
        private fun isVar(v: IrValueSymbol) = (v.owner as? IrVariable)?.isVar == true
        private fun path(e: IrExpression): String = when (e) {
            is IrGetValue -> e.symbol.owner.readable()
            is IrGetObjectValue -> e.symbol.owner.name.asString()
            is IrTypeOperatorCall -> path(e.argument)
            is IrCall -> getter(e)?.let { p -> (e.dispatchReceiver?.let { path(it) + "." } ?: "") + p.name } ?: e.arguments.firstOrNull()?.takeIf { e.fq() == NOT_NULL }?.let { path(it) } ?: e.symbol.owner.name.asString()
            else -> "an object"
        }

        override fun visitGetValue(expression: IrGetValue) {
            val v = expression.symbol; if (v in own) return
            if (isVar(v)) no(expression, v.owner.readable(), changes) else facts.trouble(expression.type, here)?.let { no(expression, v.owner.readable(), it) }
        }
        override fun visitSetValue(expression: IrSetValue) { if (expression.symbol !in own) no(expression, expression.symbol.owner.readable(), changes); super.visitSetValue(expression) }
        override fun visitGetObjectValue(expression: IrGetObjectValue) {
            val c = expression.symbol.owner; if (c.fileOrNull !in here) return
            facts.trouble(expression.type, here)?.let { return no(expression, path(expression), it) }; creates(expression)
        }
        /** The first use of an `object` runs its `init`. */
        private fun creates(e: IrExpression) { (e as? IrGetObjectValue)?.symbol?.owner?.primaryConstructor?.let { follow(it, e) } }
        override fun visitGetEnumValue(expression: IrGetEnumValue) { facts.trouble(expression.type, here)?.let { no(expression, expression.symbol.owner.name.asString(), it) } }
        override fun visitGetField(expression: IrGetField) { static(expression); super.visitGetField(expression) }
        override fun visitSetField(expression: IrSetField) { static(expression); super.visitSetField(expression) }
        /** Static variables of Java classes. In Kotlin, only the accessors of a property use its field. */
        private fun static(e: IrFieldAccessExpression) {
            val f = e.symbol.owner; if (e.receiver != null || f.fileOrNull in here) return
            (if (!f.isFinal) changes else facts.trouble(f.type, here))?.let { no(e, f.name.asString(), it) }
        }

        override fun visitCall(expression: IrCall) {
            val f = expression.symbol.owner; val p = f.correspondingPropertySymbol?.owner
            // Only the objects themselves are compared.
            if (expression.fq() == EQUALS_SAME || expression.fq() == EQUALS && expression.arguments.any { it!!.isNull() }) return expression.arguments.forEach { if (!isOutside(it!!)) walk(it) }
            if (p != null && expression.dispatchReceiver == null && p.parent !is IrClass) {
                if (p.isVar) return no(expression, p.name.asString(), changes)
                if (p.isConst || facts.isCore(f)) return
                if (p.getter?.origin == IrDeclarationOrigin.DEFAULT_PROPERTY_ACCESSOR || p.fileOrNull !in here) facts.trouble(expression.type, here)?.let { return no(expression, path(expression), it) }
                return super.visitCall(expression)
            }
            if (p != null && f == p.getter && expression.dispatchReceiver?.let { isOutside(it) } == true) {
                val why = facts.trouble(expression.type, here); val receiver = expression.dispatchReceiver!!
                if (isSteady(p)) return if (why == null) creates(root(receiver)) else no(expression, path(expression), why)
                if (facts.trouble(receiver.type, here) != null && p.isVar) return no(expression, path(expression), changes)
            }
            super.visitCall(expression)
        }
        override fun visitFunctionAccess(expression: IrFunctionAccessExpression) { follow(expression.symbol.owner, expression); super.visitFunctionAccess(expression) }

        /** A function of this module may use a global `var`. What libraries do is not known. */
        private fun follow(called: IrFunction, call: IrElement) {
            if (called.fileOrNull !in here || facts.isCore(called) || !seen.add(called)) return
            if (called is IrSimpleFunction) overriders[called]?.forEach { follow(it, call) }
            // An inherited function has its code somewhere else.
            val f = if (called is IrSimpleFunction && called.isFakeOverride) called.resolveFakeOverride() ?: return else called
            if (f.fileOrNull !in here || facts.isCore(f)) return
            val c = f as? IrConstructor; val name = c?.parentAsClass?.name ?: (f as IrSimpleFunction).correspondingPropertySymbol?.owner?.name ?: f.name
            val next = Body(via ?: call, " (in $name, which it uses)", HashSet(own).apply { this += f.parameters.map { it.symbol }; c?.parentAsClass?.thisReceiver?.let { this += it.symbol } }, seen)
            next.walk(f.body); f.parameters.forEach { next.walk(it.defaultValue) }
            (f as? IrSimpleFunction)?.correspondingPropertySymbol?.owner?.let { if (it.isDelegated) next.walk(it.backingField?.initializer) }
            if (c != null) for (d in c.parentAsClass.declarations) if (d is IrAnonymousInitializer) next.walk(d.body) else if (d is IrProperty) next.walk(d.backingField?.initializer)
        }
    }
}

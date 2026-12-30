package korrekt.plugin

import korrekt.frontend.CORE
import korrekt.frontend.MODULE
import korrekt.frontend.PARALLEL
import korrekt.frontend.facts
import korrekt.frontend.isInvoke
import korrekt.frontend.specCall
import korrekt.pipeline.REPORTS
import korrekt.pipeline.Run
import korrekt.pipeline.Step
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.IrStatement
import org.jetbrains.kotlin.ir.declarations.*
import org.jetbrains.kotlin.ir.declarations.impl.IrVariableImpl
import org.jetbrains.kotlin.ir.expressions.*
import org.jetbrains.kotlin.ir.expressions.impl.*
import org.jetbrains.kotlin.ir.symbols.impl.IrVariableSymbolImpl
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.util.fqNameWhenAvailable
import org.jetbrains.kotlin.ir.visitors.IrElementTransformerVoid
import org.jetbrains.kotlin.ir.visitors.IrVisitorVoid
import org.jetbrains.kotlin.ir.visitors.acceptChildrenVoid
import org.jetbrains.kotlin.ir.visitors.transformChildrenVoid
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.name.Name

/*
 * What the plugin changes in the compiled code of a core. These steps are the last ones: they run only if nothing was reported as an error.
 * They change the same code one after the other, in the order of the list in Standard.kt.
 */

/**
 * Proved contracts are not needed when the program runs. It needs the reports, although it does not read them: a list of steps in which
 * nobody decides the claims must not take the contracts out of the code.
 */
class EraseContracts : Step {
    override val name = "erase contracts"
    override val needs = listOf(CORE, REPORTS)
    override fun run(run: Run) = run[CORE].files.forEach { it.accept(Eraser, null) }
}

/** See [Promises]. */
class CatchBrokenPromises : Step {
    override val name = "broken promises"
    override val needs = listOf(MODULE, CORE)
    override fun run(run: Run) { val p = Promises(run[MODULE].context); run[CORE].files.forEach { it.transformChildrenVoid(p) } }
}

/** Leaves notes about the core in the compiled code, for the modules that use it. */
class ExportFacts : Step {
    override val name = "facts"
    override val needs = listOf(MODULE, CORE)
    override fun run(run: Run) = run.facts().export(run[MODULE].context)
}

/** What a function value throws leaves verified code as a `BrokenPromise`: whoever catches it knows that the objects in use may be half changed. */
private class Promises(private val context: IrPluginContext) : IrElementTransformerVoid() {
    private val con = context.finderForBuiltins().findConstructors(ClassId.topLevel(FqName("korrekt.BrokenPromise"))).singleOrNull()
    private var function: IrDeclarationParent? = null
    override fun visitFunction(declaration: IrFunction): IrStatement { val old = function; function = declaration; try { return super.visitFunction(declaration) } finally { function = old } }
    override fun visitClass(declaration: IrClass): IrStatement { val old = function; function = declaration; try { return super.visitClass(declaration) } finally { function = old } }
    override fun visitField(declaration: IrField): IrStatement { val old = function; function = declaration; try { return super.visitField(declaration) } finally { function = old } }
    override fun visitCall(expression: IrCall): IrExpression {
        super.visitCall(expression)
        val v = (expression.arguments.firstOrNull() as? IrGetValue)?.symbol?.owner as? IrValueParameter
        // The lambdas of inline functions are verified code. `parallel` calls functions as well.
        val unverified = expression.isInvoke() && !(v != null && (v.parent as? IrFunction)?.isInline == true && !v.isNoinline)
        if (con == null || !unverified && expression.symbol.owner.fqNameWhenAvailable?.asString() != PARALLEL) return expression
        val at = expression.startOffset; val end = expression.endOffset; val nothing = context.irBuiltIns.nothingType
        fun catch(type: IrType, thrown: (IrExpression) -> IrExpression): IrCatch {
            val x = IrVariableImpl(at, end, IrDeclarationOrigin.CATCH_PARAMETER, IrVariableSymbolImpl(), Name.identifier("e"), type, false, false, false).apply { parent = function!! }
            return IrCatchImpl(at, end, x, IrThrowImpl(at, end, nothing, thrown(IrGetValueImpl(at, end, type, x.symbol, null))))
        }
        return IrTryImpl(at, end, expression.type).apply {
            tryResult = expression
            catches += catch(con.owner.returnType) { it }
            catches += catch(context.irBuiltIns.throwableType) { e -> IrConstructorCallImpl.fromSymbolOwner(at, end, con.owner.returnType, con).apply { arguments[0] = e } }
        }
    }
}

/** Deletes contract clauses from proved code. */
private object Eraser : IrVisitorVoid() {
    override fun visitElement(element: IrElement) {
        val statements: MutableList<IrStatement>? = when (element) {
            is IrBlockBody -> element.statements
            is IrContainerExpression -> element.statements
            else -> null
        }
        statements?.removeAll { it.specCall() != null }
        element.acceptChildrenVoid(this)
    }
}

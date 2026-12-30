package korrekt.frontend

import org.jetbrains.kotlin.diagnostics.DiagnosticReporter
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.analysis.checkers.MppCheckerKind
import org.jetbrains.kotlin.fir.analysis.checkers.context.CheckerContext
import org.jetbrains.kotlin.fir.analysis.checkers.expression.ExpressionCheckers
import org.jetbrains.kotlin.fir.analysis.checkers.expression.FirExpressionChecker
import org.jetbrains.kotlin.fir.analysis.extensions.FirAdditionalCheckersExtension
import org.jetbrains.kotlin.fir.declarations.toAnnotationClassId
import org.jetbrains.kotlin.fir.expressions.FirAnnotationCall
import org.jetbrains.kotlin.fir.expressions.FirExpression
import org.jetbrains.kotlin.fir.extensions.FirExtensionRegistrar
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.declarations.IrFile
import org.jetbrains.kotlin.ir.declarations.path
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.visitors.IrVisitorVoid
import org.jetbrains.kotlin.ir.visitors.acceptChildrenVoid
import org.jetbrains.kotlin.ir.visitors.acceptVoid
import org.jetbrains.kotlin.name.FqName
import java.util.concurrent.ConcurrentHashMap

val BORROW = FqName("korrekt.Borrow")
val EXCLUSIVE = FqName("korrekt.Exclusive")
val UNIQUE = FqName("korrekt.Unique")

/** `@Borrow` or `@Exclusive`, itself at [at], in front of an expression that reaches from [start] to [end]. */
class Marker(val name: FqName, val at: Int, val start: Int, val end: Int)

/**
 * The markers in front of arguments, as in `inc(@Exclusive a)`. The compiler forgets annotations on expressions after its first
 * phase (FIR), so they are collected there, and looked up by their position in the second phase (IR), where the checks are.
 */
class Markers {
    private val found = ConcurrentHashMap<String, ConcurrentHashMap<Int, Marker>>()
    private val used = ConcurrentHashMap.newKeySet<Marker>()

    fun add(path: String, m: Marker) { found.getOrPut(path) { ConcurrentHashMap() }[m.start] = m }

    fun of(file: IrFile, e: IrExpression): Marker? = found[file.path]?.let { all -> val first = range(e).first; all[first] ?: all.values.firstOrNull { it.at == first } }?.also { used += it }
    fun covers(m: Marker, e: IrExpression) = range(e).last <= m.end
    /** Markers that belong to nothing that could be borrowed. */
    fun unused(file: IrFile): List<Marker> = found[file.path]?.values.orEmpty().filter { it !in used }.sortedBy { it.start }

    private fun range(e: IrExpression): IntRange {
        var start = Int.MAX_VALUE; var end = -1
        e.acceptVoid(object : IrVisitorVoid() {
            override fun visitElement(element: IrElement) {
                if (element.startOffset >= 0) { start = minOf(start, element.startOffset); end = maxOf(end, element.endOffset) }
                element.acceptChildrenVoid(this)
            }
        })
        return start..end
    }
}

class MarkerRegistrar(private val markers: Markers) : FirExtensionRegistrar() {
    override fun ExtensionRegistrarContext.configurePlugin() { +{ session: FirSession -> MarkerCollector(session, markers) } }
}

private class MarkerCollector(session: FirSession, private val markers: Markers) : FirAdditionalCheckersExtension(session) {
    override val expressionCheckers = object : ExpressionCheckers() {
        override val annotationCallCheckers = setOf(object : FirExpressionChecker<FirAnnotationCall>(MppCheckerKind.Common) {
            context(context: CheckerContext, reporter: DiagnosticReporter)
            override fun check(expression: FirAnnotationCall) {
                val name = expression.toAnnotationClassId(context.session)?.asSingleFqName()?.takeIf { it == BORROW || it == EXCLUSIVE } ?: return
                val source = (context.annotationContainers.lastOrNull() as? FirExpression)?.source ?: return
                markers.add(context.containingFile?.path ?: return, Marker(name, expression.source?.startOffset ?: return, source.startOffset, source.endOffset))
            }
        })
    }
}

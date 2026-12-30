package korrekt.frontend

import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.IrStatement
import org.jetbrains.kotlin.ir.declarations.*
import org.jetbrains.kotlin.ir.expressions.*
import org.jetbrains.kotlin.ir.symbols.IrValueSymbol
import org.jetbrains.kotlin.ir.types.*
import org.jetbrains.kotlin.ir.util.*
import org.jetbrains.kotlin.ir.util.isNullable
import org.jetbrains.kotlin.ir.visitors.IrVisitorVoid
import org.jetbrains.kotlin.ir.visitors.acceptChildrenVoid
import org.jetbrains.kotlin.ir.visitors.acceptVoid
import org.jetbrains.kotlin.name.FqName

/*
 * The words for mutable objects that the ownership check, the translators and the thread checks share: how a function uses a parameter,
 * which place a name stands for, and what a function may change. Who decides all this is the ownership check, in korrekt-ownership.
 */

/** How a function uses a parameter: an immutable value, borrowed for reading, borrowed for changing, or handed over. */
enum class Mode { VALUE, READ, CHANGE, TAKE }

fun IrValueParameter.isReceiver() = kind == IrParameterKind.DispatchReceiver || kind == IrParameterKind.ExtensionReceiver

fun Core.mode(f: IrFunction, p: IrValueParameter): Mode {
    fun has(annotation: FqName) = p.hasAnnotation(annotation) || p.isReceiver() && f.hasAnnotation(annotation)
    return when {
        !isMutable(p.type) -> Mode.VALUE
        f is IrConstructor || has(UNIQUE) -> Mode.TAKE
        has(EXCLUSIVE) -> Mode.CHANGE
        else -> Mode.READ
    }
}

/** Every mutable parameter needs exactly one annotation, and nothing else can have one. */
fun Core.checkModes(f: IrFunction) {
    fun marks(e: IrDeclaration) = listOf(BORROW, EXCLUSIVE, UNIQUE).filter { e.hasAnnotation(it) }
    val receiver = f.parameters.firstOrNull { it.isReceiver() }
    if (marks(f).isNotEmpty() && receiver == null) fail(f, "@${marks(f)[0].shortName()} on a function describes 'this', but ${f.name} has none; annotate a parameter instead. An object that a function returns always belongs to the caller")
    for (p in f.parameters) {
        val all = marks(p) + if (p == receiver) marks(f) else emptyList(); val at: IrDeclaration = if (p == receiver) f else p
        if (!isMutable(p.type)) { if (all.isNotEmpty()) fail(at, "@${all[0].shortName()} is only for mutable objects, and ${p.type.render()} is immutable"); continue }
        if (all.size > 1) fail(at, "@${all[0].shortName()} and @${all[1].shortName()} exclude each other")
        val getter = (f as? IrSimpleFunction)?.correspondingPropertySymbol != null // can only look
        if (all.isEmpty() && !getter) fail(at, "say what ${f.name} does with '${if (p == receiver) "this" else p.name}': @Borrow looks at it, @Exclusive changes it and gives it back, @Unique takes it over")
    }
}

/** A variable of the generated code that holds an object. */
data class Root(val key: Any)

data class Place(val root: Root, val path: List<String> = emptyList()) {
    operator fun plus(field: String) = Place(root, path + field)
    fun covers(o: Place) = root == o.root && o.path.size >= path.size && o.path.subList(0, path.size) == path
    fun overlaps(o: Place) = covers(o) || o.covers(this)
}

/** Something at [place] is assigned, or [callee] gets [place] as an argument that it may change. */
data class Write(val place: Place, val callee: IrFunction? = null, val parameter: Int = 0)

/** What the translator needs to know about the objects in one function. */
class Flow {
    /** For each use of a variable the place it stands for. For assignments the object that is changed, for borrowed arguments the object. */
    val place = HashMap<IrElement, Place>()
    /** `val`s that are only a name for a place. */
    val names = HashSet<IrVariable>()
    val writes = LinkedHashSet<Write>()
    val loopWrites = HashMap<IrLoop, MutableSet<Write>>()
    var endReachable = false
}

/** The property that a call reads or writes directly, without code of its own. */
fun Core.property(e: IrCall): IrProperty? = e.symbol.owner.correspondingPropertySymbol?.owner?.takeIf { e.symbol.owner !in functions && it.parent in classes }
fun Core.isSetter(e: IrCall) = property(e)?.let { it.setter == e.symbol.owner } == true

private fun diverges(e: IrElement): Boolean = when (e) {
    is IrReturn, is IrThrow, is IrBreakContinue -> true
    is IrContainerExpression -> e.statements.lastOrNull()?.let { diverges(it) } ?: false
    is IrExpression -> e.type.isNothing()
    else -> false
}
private fun isLogic(e: IrWhen) = e.origin == IrStatementOrigin.ANDAND || e.origin == IrStatementOrigin.OROR
/** The only branch that produces a value, as in `x ?: return`. */
fun IrWhen.live(): IrExpression? = if (isLogic(this)) null else branches.map { it.result }.filter { !diverges(it) }.singleOrNull()

/** Does this expression stand for an object that is part of something, as opposed to a new object or a choice between several? */
fun Core.isPlace(e: IrExpression): Boolean = isMutable(e.type) && when (e) {
    is IrGetValue -> true
    is IrTypeOperatorCall -> e.operator == IrTypeOperator.IMPLICIT_CAST && isPlace(e.argument)
    is IrCall -> if (e.fq() == NOT_NULL) isPlace(e.arguments[0]!!) else property(e) != null && !isSetter(e) && isPlace(e.arguments[0]!!)
    is IrContainerExpression -> (e.statements.lastOrNull() as? IrExpression)?.let { isPlace(it) } ?: false
    is IrWhen -> e.live()?.let { isPlace(it) } ?: false
    else -> false
}

/** The clauses at the start of a loop body, also for `for` loops, where the compiler puts the loop variable first. */
fun IrLoop.clauses(): List<IrCall> {
    val found = mutableListOf<IrCall>()
    body?.acceptVoid(object : IrVisitorVoid() {
        override fun visitElement(element: IrElement) {
            if (element is IrCall && element.specCall() != null) { found += element; return }
            if (element is IrLoop || element is IrFunctionExpression) return
            element.acceptChildrenVoid(this)
        }
    })
    return found
}

/** Which parts of its lent arguments each function may change, including the functions it calls. */
class Effects(private val core: Core, private val flows: Map<IrFunction, Flow>) {
    /** Longer paths are cut off, which claims less: everything below the cut may have changed. */
    private val depth = 4
    private val changes = HashMap<IrFunction, Array<Set<List<String>>>>()

    init {
        for (f in flows.keys) changes[f] = Array(f.parameters.size) { emptySet() }
        do {
            var more = false
            for ((f, flow) in flows) for ((i, p) in f.parameters.withIndex()) {
                val now = of(Root(p.symbol), flow.writes)
                if (now != changes.getValue(f)[i]) { changes.getValue(f)[i] = now; more = true }
            }
        } while (more)
    }

    fun of(root: Root, writes: Collection<Write>): Set<List<String>> = writes.filter { it.place.root == root }.flatMap { w ->
        if (w.callee == null) listOf(w.place.path) else changes[w.callee]!![w.parameter].map { w.place.path + it }
    }.map { it.take(depth) }.toSet()

    fun of(f: IrFunction, parameter: Int): Set<List<String>> = changes.getValue(f)[parameter]

    /** The parts of an object of type [t] that [written] leaves alone. */
    fun unchanged(t: IrType, written: Set<List<String>>): List<List<String>> {
        if (emptyList<String>() in written) return emptyList()
        return core.fields(t.nonNull().classOrNull!!.owner).flatMap { (f, type) ->
            val inside = written.filter { it.first() == f }.map { it.drop(1) }.toSet()
            when {
                inside.isEmpty() -> listOf(listOf(f))
                type.isNullable() || emptyList<String>() in inside -> emptyList()
                else -> unchanged(type, inside).map { listOf(f) + it }
            }
        }
    }
}
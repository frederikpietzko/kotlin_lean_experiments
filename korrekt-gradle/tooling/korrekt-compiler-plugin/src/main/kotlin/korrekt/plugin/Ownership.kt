package korrekt.plugin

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
 * Mutable objects have an identity in Kotlin and none in Lean, where they are plain values. That is only correct if a change
 * can never be seen through a second reference. The FlowChecker proves this for one function. Nothing is inferred: the source
 * says where an object is borrowed, and without a marker it is handed over.
 *
 *  1. Every object has one owner: a variable, a parameter, or a property of another object. Whoever stores, returns or passes on
 *     an object without a marker hands it over. Its old place is empty until it is filled again.
 *  2. `@Borrow` looks at an object where it is, `@Exclusive` may also change it there. Neither can hand it over.
 *  3. Whoever uses the original in a way that does not go together with a borrow ends the borrow: for `@Borrow` this is any
 *     change, for `@Exclusive` any use at all. A borrow that has ended cannot be used any more.
 *  4. For a call, all borrowed arguments are borrowed until it returns. What a function may change cannot overlap with anything else that it gets.
 *
 * At every point the checker knows which *place* each name stands for, for example `list.head.next`. The translator uses this:
 * a name for a place is translated to that place.
 */

/** How a function uses a parameter: an immutable value, borrowed for reading, borrowed for changing, or handed over. */
enum class Mode { VALUE, READ, CHANGE, TAKE }

private fun IrValueParameter.isReceiver() = kind == IrParameterKind.DispatchReceiver || kind == IrParameterKind.ExtensionReceiver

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

class FlowChecker(private val core: Core, private val file: IrFile, private val fn: IrFunction, private val markers: Markers) {
    private val flow = Flow()

    private enum class Right { LOOK, CHANGE, OWN }
    /** The borrow that is called [name] keeps the original at [place] as it is, or for itself if it is [exclusive]. */
    private data class Borrowed(val name: Any, val place: Place, val exclusive: Boolean)
    /**
     * What may be done under the name [key]. [chain] are all borrows that lead to it, including itself: `x` borrows `b`, `y` borrows `x.item`.
     * It is empty for variables and parameters with an object of their own, which nobody can end. [base]: only what is inside of it can be handed over.
     */
    private data class Access(val key: Any, val right: Right, val base: Place?, val chain: Set<Borrowed> = emptySet()) {
        /** The exclusive borrows through which this one changes something. They stay as they are. */
        val leadsTo get() = chain.filter { it.exclusive }.map { it.name }
    }

    private sealed interface Ref
    /** A name for [place]. Some borrows have a copy of the object in Lean instead: then the original is a part of [copyOf]. */
    private data class Live(val place: Place, val access: Access, val copyOf: Set<Place>? = null) : Ref {
        val origins get() = copyOf ?: setOf(place)
        operator fun plus(field: String) = copy(place = place + field)
    }
    private class Dead(val why: String) : Ref { override fun equals(other: Any?) = other is Dead; override fun hashCode() = 0 }

    /** Who took an object over, and where. */
    private class Gone(val line: String, val to: To)
    /** Where an object goes. [variable]: into a local variable. [only]: this has to be a new object, because of this. */
    private class To(val variable: String? = null, val only: String? = null)
    private data class State(val refs: Map<Any, Ref>, val empty: Map<Place, Gone>) {
        fun sameAs(o: State) = refs == o.refs && empty.keys == o.empty.keys
    }
    /** Null: this point cannot be reached. */
    private var state: State? = null
    private class LoopEnds { val breaks = mutableListOf<State>(); val continues = mutableListOf<State>() }
    private val loops = LinkedHashMap<IrLoop, LoopEnds>()
    private var inClause = false

    fun run(): Flow { if (fn is IrConstructor) constructor() else function(); return flow }

    private fun mode(p: IrValueParameter) = core.mode(fn, p)
    private fun fileOf(e: IrElement) = core.origin[e] ?: file
    private fun line(e: IrElement) = fileOf(e).let { f -> "${f.fileEntry.getLineNumber(e.startOffset) + 1}" + if (f == file) "" else " of ${f.name}" }
    private fun mutable(t: IrType) = core.isMutable(t)
    private fun owner(key: Any) = Live(Place(Root(key)), Access(key, Right.OWN, null))

    private fun start() {
        state = State(fn.parameters.filter { mutable(it.type) }.associate { p ->
            val place = Place(Root(p.symbol))
            p.symbol to when (mode(p)) {
                Mode.READ -> Live(place, Access(p.symbol, Right.LOOK, place))
                Mode.CHANGE -> Live(place, Access(p.symbol, Right.CHANGE, place))
                else -> owner(p.symbol)
            }
        }, emptyMap())
    }

    private fun function() {
        core.checkModes(fn)
        start()
        val statements = (fn.body as? IrBlockBody)?.statements ?: fail(fn, "no body")
        val clauses = statements.takeWhile { it.specCall() != null }.map { it.specCall()!! }
        for (c in clauses) {
            val saved = state!!
            // `ensures` talks about the moment of the return: what was handed over is gone then.
            if (c.fq() == DSL + "ensures") fn.parameters.filter { mode(it) == Mode.TAKE }.forEach { p ->
                state = state!!.copy(refs = state!!.refs + (p.symbol to Dead("${name(p.symbol)} was handed over to ${fn.name}, so 'ensures' can only talk about old(${name(p.symbol)})")))
            }
            clause(c, old = c.fq() == DSL + "ensures"); state = saved
        }
        statements.drop(clauses.size).forEach { visit(it) }
        flow.endReachable = state != null
        if (state != null) leave(statements.lastOrNull() ?: fn)
    }

    /** The initial values of the properties: an argument may end up in one of them only. */
    private fun constructor() {
        start()
        val c = fn.parentAsClass; val self = c.thisReceiver!!.symbol
        state = state!!.let { it.copy(refs = it.refs + (self to owner(self))) }
        inClause = true; core.requirements(c).forEach { visit(it) }; inClause = false
        for (p in core.properties(c)) p.backingField?.initializer?.expression?.let {
            if (mutable(p.backingField!!.type)) eval(it, To()) else visit(it)
            if (state?.empty?.keys?.any { e -> e.root == Root(self) } == true) fail(it, "a property cannot start with a mutable object that another property already has")
        }
    }

    // ---------------------------------------------------------------- names in messages

    private fun name(key: Any): String = when {
        key is IrValueSymbol && key.owner.name.asString() == "<this>" -> "this"
        key is IrValueSymbol -> key.owner.name.asString()
        else -> "this object"
    }
    /** Variables that are not in the source, for example for `?.` and `?:`. They are no borrows, but stand for the expression that they are made from. */
    private fun invented(key: Any) = key !is IrValueSymbol || (key.owner as? IrVariable)?.origin == IrDeclarationOrigin.IR_TEMPORARY_VARIABLE
    private fun name(p: Place) = "'" + (listOf(name(p.root.key)) + p.path).joinToString(".") + "'"
    /** The name in the source, for messages about [key], which stands for [r]. */
    private fun name(key: Any, r: Live) = if (!invented(key)) "'${name(key)}'" else if (!invented(r.place.root.key)) name(r.place) else "this object"

    // ---------------------------------------------------------------- places

    private fun resolve(key: Any, at: IrElement): Live = when (val r = state!!.refs[key]) {
        is Live -> r
        is Dead -> fail(at, r.why)
        null -> fail(at, "a mutable object that this function neither created nor got as an argument")
    }

    private fun gone(p: Place, g: Gone) = if (g.to.variable == null) "${name(p)} was handed over in line ${g.line}"
        else "'${g.to.variable}' took ${name(p)} over in line ${g.line} ('@Borrow' in front of '${g.to.variable}' would only look at it)"
    /** There is an object at [p], possibly with empty places inside. */
    private fun present(p: Place, at: IrElement) { state!!.empty.entries.firstOrNull { it.key.covers(p) }?.let { fail(at, "${gone(it.key, it.value)}, so it cannot be used any more") } }
    private fun complete(p: Place, at: IrElement) {
        present(p, at)
        state!!.empty.entries.firstOrNull { p.covers(it.key) }?.let { fail(at, "${name(p)} is incomplete here: ${gone(it.key, it.value)}, and nothing has replaced it") }
    }

    /** What to write instead, if the owner of the right [a] should be allowed to do more. */
    private fun advice(a: Access, wanted: String): String {
        val p = fn.parameters.firstOrNull { it.symbol == a.key }
        return when {
            p != null && p.isReceiver() -> "annotate the function with @$wanted if it should"
            p != null -> "declare it as '@$wanted ${p.name}' if ${fn.name} should do this"
            wanted == "Unique" -> "leave out the marker in front of '${name(a.key)}' if it should take the object over"
            else -> "write '@$wanted' in front of '${name(a.key)}' if it should"
        }
    }
    private val onlyLook = "this object can only be looked at here, because it comes from a choice or a chain of '?.'; go step by step, for example '@Exclusive val x = …' and then 'if (x != null) …'"
    private fun changeable(r: Live, at: IrElement) {
        if (inClause) fail(at, "a contract can only look at objects, not change them")
        if (r.access.right == Right.LOOK) fail(at, if (invented(r.access.key)) onlyLook else "'${name(r.access.key)}' is only borrowed for looking, so ${if (r.place == r.access.base || r.copyOf != null) "it" else name(r.place)} cannot be changed; ${advice(r.access, "Exclusive")}")
    }

    /** [by] uses or changes what is in [places]. This ends all borrows that do not go together with it, except for those that [by] itself was borrowed from. */
    private fun touch(by: Access, places: Set<Place>, write: Boolean, at: IrElement, what: String, logged: Boolean = true) {
        if (inClause) return
        if (logged) logs.forEach { l -> places.forEach { l += Use(it, write, at) } }
        fun ends(b: Borrowed) = (write || b.exclusive) && b.name !in by.leadsTo && places.any { it.overlaps(b.place) }
        state = state!!.let { s -> s.copy(refs = s.refs.mapValues { (k, r) ->
            val b = (r as? Live)?.access?.chain?.firstOrNull { ends(it) }
            when {
                b == null -> r
                invented(k) -> Dead("${name(k, r)} is still needed here, but in line ${line(at)}, $what")
                else -> Dead("'${name(k)}' was borrowed from ${name(r.access.chain.lastOrNull { it.name == k && ends(it) }?.place ?: r.access.chain.last().place)}, and this ended in line ${line(at)}, where $what")
            }
        }) }
    }
    /** The objects in the places that are [covered] are not there any more. */
    private fun replaced(covered: (Place) -> Boolean, except: Any?, at: IrElement, what: String = "replaced") {
        state = state!!.let { s -> s.copy(refs = s.refs.mapValues { (k, r) -> if (r is Live && k != except && covered(r.place)) Dead("${name(k, r)} was $what in line ${line(at)}, while it is still needed; do this in two steps") else r }) }
    }
    private fun write(w: Write) { flow.writes += w; for (l in loops.keys) flow.loopWrites.getOrPut(l) { LinkedHashSet() } += w }

    /** The object that [r] stands for gets a new owner. */
    private fun take(r: Live, at: IrElement, to: To) {
        if (inClause) fail(at, "a contract cannot create or hand over mutable objects")
        val a = r.access; val whole = r.place == a.base
        if (to.only != null && !invented(r.place.root.key)) fail(at, to.only)
        if (a.right == Right.LOOK || a.right == Right.CHANGE && whole) {
            val what = if (whole || r.copyOf != null) "it" else name(r.place)
            fail(at, if (invented(a.key)) onlyLook else "'${name(a.key)}' is only borrowed, so $what cannot be stored, returned or handed over; " +
                (if (to.variable != null) "write '@Borrow' in front of '${to.variable}' if it should only look at it" else advice(a, "Unique")))
        }
        complete(r.place, at)
        touch(a, setOf(r.place), true, at, "${name(r.place)} was handed over")
        replaced({ r.place.covers(it) }, r.place.root.key.takeIf { r.place.path.isEmpty() }, at, "handed over")
        state = state!!.let { it.copy(empty = it.empty + (r.place to Gone(line(at), to))) }
    }

    /** [target] gets a new object or value. */
    private fun fill(by: Access, target: Place, at: IrElement, except: Any?) {
        touch(by, setOf(target), true, at, "${name(target)} got a new value")
        replaced({ target.covers(it) }, except, at)
        state = state!!.let { s -> s.copy(empty = s.empty.filterKeys { !target.covers(it) }) }
        write(Write(target))
    }

    /** Every object that is only borrowed has to be complete when its owner gets it back. */
    private fun leave(at: IrElement) {
        val s = state ?: return
        for (p in fn.parameters) if (mode(p) == Mode.CHANGE) s.empty.entries.firstOrNull { it.key.root == Root(p.symbol) }?.let {
            fail(at, "'${name(p.symbol)}' goes back to the caller here, but ${gone(it.key, it.value)}, and nothing has replaced it")
        }
    }

    // ---------------------------------------------------------------- joining paths

    private fun join(a: State?, b: State?): State? {
        if (a == null) return b; if (b == null) return a
        return State(a.refs.filterKeys { it in b.refs }.mapValues { (k, r) -> join(k, r, b.refs.getValue(k)) }, b.empty + a.empty)
    }
    private fun join(key: Any, a: Ref, b: Ref): Ref = when {
        a == b || a is Dead -> a
        b is Dead -> b
        a is Live && b is Live && a.copyOf != null && b.copyOf != null && a.place == b.place -> Live(a.place, a.access.copy(chain = a.access.chain + b.access.chain), a.copyOf + b.copyOf)
        else -> Dead("what '${name(key)}' stands for depends on the way through the code before this line")
    }

    /** Nothing outside of [e] can use the variables in it. */
    private fun outside(e: IrElement, s: State?): State? {
        if (s == null) return null
        val inner = HashSet<Any>()
        e.acceptVoid(object : IrVisitorVoid() { override fun visitElement(element: IrElement) { if (element is IrVariable) inner += element.symbol; element.acceptChildrenVoid(this) } })
        return State(s.refs.filterKeys { it !in inner }.mapValues { (k, r) -> if (r is Live && (r.origins + r.place).any { it.root.key in inner }) Dead("${name(k, r)} was borrowed from a variable that only exists in a block before this line") else r }, s.empty.filterKeys { it.root.key !in inner })
    }
    private fun block(e: IrElement, body: () -> Unit) { body(); state = outside(e, state) }

    private fun branches(bs: List<IrBranch>, result: (IrExpression) -> Unit) {
        val ends = mutableListOf<State?>()
        for (b in bs) {
            if (b.condition.isTrue()) { result(b.result); ends += state; state = null; break }
            visit(b.condition); val before = state
            result(b.result); ends += state; state = before
        }
        state = ends.fold(state) { a, b -> join(a, b) }
    }

    private fun loop(l: IrLoop) {
        var head = state ?: return
        while (true) {
            val ends = LoopEnds(); loops[l] = ends
            state = head
            for (c in l.clauses()) clause(c, old = true)
            visit(l.condition); val done = state
            l.body?.let { visit(it) }
            loops.remove(l)
            val next = (ends.continues + state).fold(head as State?) { a, b -> join(a, l.body?.let { outside(it, b) } ?: b) }!!
            if (next.sameAs(head)) { state = ends.breaks.fold(done) { a, b -> join(a, l.body?.let { outside(it, b) } ?: b) }; return }
            head = next
        }
    }

    /** Contracts only look, and they do not exist when the program runs. So nothing in them has to be marked, and they end no borrows. */
    private fun clause(c: IrCall, old: Boolean) {
        val saved = state; inClause = true; oldAllowed = old
        val e = c.lambda().single()
        // the result, about which `ensures` talks
        c.lambda().parameters.filter { mutable(it.type) }.forEach { p -> state = state?.let { it.copy(refs = it.refs + (p.symbol to owner(p.symbol))) } }
        if (mutable(e.type)) eval(e, null) else visit(e)
        inClause = false; state = saved
    }
    private var oldAllowed = false

    // ---------------------------------------------------------------- two threads

    private class Use(val place: Place, val write: Boolean, val at: IrElement)
    /** What the halves of `parallel` around this point have used so far. */
    private val logs = ArrayList<MutableList<Use>>()
    private val firstHalves = HashMap<Halves, List<Use>>()
    private val inHalf = HashSet<IrElement>()

    /** Runs [body], the check of [e]. If this is the second half of a `parallel`, it must not touch what the first one changes, and the other way round. */
    private fun half(e: IrElement, body: () -> Unit) {
        val (both, i) = core.halves[e]?.takeIf { e !in inHalf } ?: return body()
        val log = ArrayList<Use>(); logs += log; inHalf += e
        try { body() } finally { logs.removeLast(); inHalf -= e }
        if (i == 0) { firstHalves[both] = log; return }
        val first = firstHalves.getValue(both)
        for (b in log) first.firstOrNull { a -> (a.write || b.write) && a.place.overlaps(b.place) }?.let { a ->
            val (w, o) = if (b.write) b to a else a to b
            fail(b.at, "both halves of 'parallel' use ${name(if (w.place.covers(o.place)) o.place else w.place)}: ${if (a.write) "the first one changes it" else "the first one reads it"} in line ${line(a.at)}, and ${if (b.write) "the second one changes it" else "the second one reads it"} here. They may run at the same time")
        }
        // Variables with immutable values are no places, and neither is what a borrowing variable looks at, but both can change as well.
        val parts = core.halves.entries.filter { it.value.first === both }.sortedBy { it.value.second }.map { elements(it.key) }
        val (reads, writes) = parts.map { p -> val own = p.filterIsInstance<IrVariable>().map { it.symbol }.toSet<Any>()
            fun used(s: IrValueSymbol) = s !in own && (s.owner as? IrVariable)?.isVar == true && (!mutable(s.owner.type) || (s.owner as IrVariable).hasAnnotation(BORROW))
            p.filterIsInstance<IrGetValue>().filter { used(it.symbol) }.associateBy { it.symbol } to p.filterIsInstance<IrSetValue>().filter { used(it.symbol) }.associateBy { it.symbol } }.unzip()
        for (k in 0..1) for ((v, w) in writes[k]) (writes[1 - k][v] ?: reads[1 - k][v])?.let { o -> fail(w, "both halves of 'parallel' use '${name(v)}', which changes here, and the other one uses it in line ${line(o)}. They may run at the same time") }
    }
    /** What is behind a chain of `val`s, starting with a variable that never changes. Any thread can read it at any time. */
    private fun isFixed(e: IrExpression): Boolean = when (e) {
        is IrGetValue -> (e.symbol.owner as? IrVariable)?.isVar != true
        is IrTypeOperatorCall -> isFixed(e.argument)
        is IrCall -> e.fq() == NOT_NULL && isFixed(e.arguments[0]!!) || core.property(e)?.isVar == false && isFixed(e.arguments[0]!!)
        else -> false
    }

    // ---------------------------------------------------------------- code

    /** Evaluates something whose value is not a mutable object, or is not needed. */
    private fun visit(e: IrElement) = half(e) { visitCode(e) }
    private fun visitCode(e: IrElement) {
        if (state == null) return
        when {
            e is IrVariable -> declare(e, null)
            e is IrSetValue -> if (mutable(e.symbol.owner.type)) assign(e) else visit(e.value)
            e is IrReturn -> {
                if (e.returnTargetSymbol != fn.symbol) return
                if (mutable(fn.returnType)) eval(e.value, To()) else visit(e.value)
                if (state != null) leave(e)
                state = null
            }
            e is IrBreakContinue -> { loops[e.loop]?.let { (if (e is IrBreak) it.breaks else it.continues) += state!! }; state = null }
            e is IrLoop -> loop(e)
            e is IrWhen -> branches(e.branches) { b -> block(b) { visit(b) } }
            e is IrFunctionExpression -> {}
            e is IrExpression && mutable(e.type) -> if (core.isPlace(e)) refer(e, null)?.let { touch(it.access, it.origins, false, e, "${name(it.place)} was used", logged = !isFixed(e)) } else eval(e, null)
            e is IrConstructorCall -> arguments(e, e.symbol.owner)
            e is IrCall -> call(e)
            else -> e.acceptChildrenVoid(object : IrVisitorVoid() { override fun visitElement(element: IrElement) = visit(element) })
        }
        if (e is IrThrow || e is IrExpression && e.type.isNothing() && e !is IrGetValue) state = null
    }

    private fun put(key: Any, r: Ref) { state = state!!.let { it.copy(refs = it.refs + (key to r)) } }

    /** What a borrow looks at: parts of [from], by way of the borrows [chain]. A new object is a part of nothing. */
    private class Seen(val from: Set<Place>, val chain: Set<Borrowed>)
    private val nothing = Seen(emptySet(), emptySet())
    private fun copied(v: IrValueSymbol, s: Seen) = Live(Place(Root(v)), Access(v, Right.LOOK, null, s.chain + s.from.map { Borrowed(v, it, false) }), s.from)
    private fun named(v: IrValueSymbol, r: Live, right: Right) = Live(r.place, Access(v, right, r.place, r.access.chain + Borrowed(v, r.place, right == Right.CHANGE)))

    /** [to]: for variables that are not in the source, where the value of the whole expression goes. */
    private fun declare(v: IrVariable, to: To?) = half(v) { declaration(v, to) }
    private fun declaration(v: IrVariable, to: To?) {
        val passed = core.passed[v] // to an inline function
        val borrow = v.hasAnnotation(BORROW) || passed?.mode == Mode.READ; val exclusive = v.hasAnnotation(EXCLUSIVE) || passed?.mode == Mode.CHANGE; val x = v.name
        val init = v.initializer ?: return
        passed?.let { marked(it.function, it.parameter, it.argument, it.mode) }
        if (!mutable(v.type)) { if (borrow || exclusive) fail(v, "only mutable objects are borrowed, and ${v.type.render()} is immutable; leave out the marker"); return visit(init) }
        if (borrow && exclusive) fail(v, "@Borrow and @Exclusive exclude each other")
        val place = core.isPlace(init) && !v.isVar
        when {
            invented(v.symbol) -> if (place) { val r = refer(init, to) ?: return; flow.names += v; put(v.symbol, r); return } else {
                val s = eval(init, to); if (state == null) return
                put(v.symbol, if (to == null && s.from.isNotEmpty()) copied(v.symbol, s) else owner(v.symbol))
            }
            exclusive -> {
                if (v.isVar) fail(v, "'$x' is borrowed for changing, which only a 'val' can do; a 'var' can be borrowed with '@Borrow'")
                if (!place) fail(v, "@Exclusive needs exactly one existing object, but this is a new object or a choice; ${if (x.asString().isEmpty()) "" else "leave out the marker if '$x' should own it, or check for null first"}")
                val r = refer(init, null) ?: return
                changeable(r, init); complete(r.place, init)
                touch(r.access, setOf(r.place), true, v, "'$x' borrowed ${name(r.place)} for changing")
                flow.names += v
                put(v.symbol, named(v.symbol, r, Right.CHANGE))
                return
            }
            borrow -> {
                val r = if (place) refer(init, null) ?: return else null
                if (r != null && r.copyOf == null) {
                    complete(r.place, init); touch(r.access, r.origins, false, v, "'$x' borrowed ${name(r.place)}")
                    flow.names += v
                    put(v.symbol, named(v.symbol, r, Right.LOOK))
                    return
                }
                val s = eval(init, null); if (state == null) return
                put(v.symbol, copied(v.symbol, s))
            }
            else -> { eval(init, To(variable = x.asString().takeIf { passed == null })); if (state == null) return; put(v.symbol, owner(v.symbol)) }
        }
    }

    private fun assign(e: IrSetValue) {
        val x = e.symbol
        if (x.owner.hasAnnotation(BORROW)) {
            val s = eval(e.value, null); if (state == null) return
            replaced({ it.root == Root(x) }, x, e); write(Write(Place(Root(x))))
            put(x, copied(x, s))
        } else {
            eval(e.value, To(variable = name(x))); if (state == null) return
            val own = owner(x); fill(own.access, own.place, e, except = x); put(x, own)
        }
    }

    /** Evaluates an expression for a place, up to but not including the use of the object. Null if it never gets that far. */
    private fun refer(e: IrExpression, to: To?): Live? {
        if (state == null) return null
        val r = when (e) {
            is IrGetValue -> resolve(e.symbol, e).also { flow.place[e] = it.place }
            is IrTypeOperatorCall -> refer(e.argument, to)
            is IrCall -> { val inner = refer(e.arguments[0]!!, to); if (e.fq() == NOT_NULL) inner else inner?.plus(core.property(e)!!.name.asString()) }
            is IrContainerExpression -> { before(e, to); refer(e.statements.last() as IrExpression, to) }
            is IrWhen -> { var found: Live? = null; val live = e.live(); branches(e.branches) { if (it === live) found = refer(it, to) else visit(it) }; found }
            else -> fail(e, "internal error: ${e::class.simpleName} is not a place")
        }
        if (state == null || r == null) return null
        present(r.place, e)
        return r
    }
    /** All statements of [e] but the last one, which is its value. */
    private fun before(e: IrContainerExpression, to: To?) = e.statements.dropLast(1).forEach { s: IrStatement -> if (state != null) { if (s is IrVariable) declare(s, to) else visit(s) } }

    /** Evaluates an expression for an object, which then goes [to] somewhere, or is only looked at if this is null. */
    private fun eval(e: IrExpression, to: To?): Seen {
        if (state == null) return nothing
        if (core.isPlace(e)) {
            val r = refer(e, to) ?: return nothing
            if (to != null) {
                markers.of(fileOf(e), e)?.let { m -> fail(e, "this object is handed over here, not borrowed; " + if (to.variable != null) "write '@${m.name.shortName()}' in front of '${to.variable}' instead" else "leave out '@${m.name.shortName()}'") }
                take(r, e, to); return nothing
            }
            complete(r.place, e); touch(r.access, r.origins, false, e, "${name(r.place)} was used")
            return Seen(r.origins, r.access.chain)
        }
        return when {
            e is IrConst -> nothing
            e is IrWhen -> { val from = LinkedHashSet<Place>(); val chain = LinkedHashSet<Borrowed>(); branches(e.branches) { b -> block(b) { eval(b, to).let { from.addAll(it.from); chain.addAll(it.chain) } } }; Seen(from, chain) }
            e is IrContainerExpression -> { before(e, to); eval(e.statements.last() as? IrExpression ?: fail(e, "block without a value"), to) }
            e is IrTypeOperatorCall -> eval(e.argument, to)
            e is IrConstructorCall -> { if (inClause) fail(e, "a contract cannot create or hand over mutable objects"); arguments(e, e.symbol.owner); nothing }
            e is IrCall && e.fq() == NOT_NULL -> eval(e.arguments[0]!!, to)
            e is IrCall && core.property(e) != null -> eval(e.arguments[0]!!, to) // a part of a new object
            e is IrCall -> { call(e); nothing }
            e.type.isNothing() -> { visit(e); nothing }
            else -> fail(e, "${e::class.simpleName} is not supported for mutable objects")
        }
    }

    private fun call(e: IrCall) {
        val f = e.symbol.owner; val property = core.property(e)
        when {
            e.specCall() != null -> {} // checked where the loop or function starts
            e.fq() == OLD -> {
                if (!inClause || !oldAllowed) fail(e, "old() is only meant for 'ensures' and 'invariant'")
                e.arguments[0]!!.acceptVoid(object : IrVisitorVoid() { override fun visitElement(element: IrElement) {
                    if (element is IrGetValue && element.symbol.owner !in fn.parameters) fail(element, "old() is the value when the function was called, and ${element.symbol.owner.name} did not exist then")
                    if (element is IrCall && element.fq() == OLD && element !== e) fail(element, "old() inside of old()")
                    element.acceptChildrenVoid(this)
                } })
                readOnly(e.arguments[0]!!)
            }
            property != null && core.isSetter(e) -> set(e, property)
            property != null && mutable(e.arguments[0]!!.type) -> {
                val object_ = e.arguments[0]!!
                if (core.isPlace(object_)) refer(object_, null)?.let { it + property.name.asString() }?.let { touch(it.access, it.origins, false, e, "${name(it.place)} was used", logged = !isFixed(e)) } else eval(object_, null)
            }
            e.fq() == EQUALS -> {
                val (a, b) = e.arguments.map { it!! }
                if (!a.isNull() && !b.isNull()) listOf(a, b).firstOrNull { core.hasFunctions(it.type) }?.let { fail(it, "functions cannot be compared, and there is one in ${it.type.render()}") }
                if (!a.isNull() && !b.isNull()) listOf(a, b).firstOrNull { mutable(it.type) }?.let { x ->
                    if (!core.isComparable(x.type)) fail(e, "'==' asks whether this is the same object of ${x.type.render()}, which the core cannot know; compare properties instead")
                    if (a.type.nonNull() != b.type.nonNull()) fail(e, "comparison of different types")
                    eval(a, null); eval(b, null); return
                }
                visit(a); visit(b)
            }
            f.name.asString() == "copy" && f.parent in core.classes && f.origin == IrDeclarationOrigin.GENERATED_DATA_CLASS_MEMBER && mutable(e.type) -> {
                core.fields(f.parentAsClass).firstOrNull { mutable(it.second) }?.let { fail(e, "copy() would share the mutable object '${it.first}' between the original and the copy; create the new object with its constructor") }
                eval(e.arguments[0]!!, null); e.arguments.drop(1).forEach { a -> a?.let { visit(it) } }
            }
            f in core.functions -> arguments(e, f)
            else -> e.arguments.forEach { a -> a?.let { visit(it) } }
        }
    }
    /** The state before the call is not tracked, but calls in it have to be harmless as well. */
    private fun readOnly(e: IrExpression) = e.calls().forEach { c -> if (c.symbol.owner in core.functions) lookOnly(c.symbol.owner, c) }
    private fun lookOnly(f: IrFunction, at: IrElement) { f.parameters.firstOrNull { p -> core.mode(f, p).let { it == Mode.CHANGE || it == Mode.TAKE } }?.let { fail(at, "a contract can only look at objects, and ${f.name} may change or keep '${name(it.symbol)}'") } }

    private fun set(e: IrCall, property: IrProperty) {
        val (target, value) = e.arguments.map { it!! }
        if (!core.isPlace(target)) fail(e, "this object is changed, but not stored anywhere; give it a name first")
        // Kotlin finds the object first, and then calculates the new value.
        put(e, refer(target, null) ?: return)
        if (mutable(property.backingField!!.type)) eval(value, To()) else visit(value)
        if (state == null) return
        val r = resolve(e, e); state = state!!.let { it.copy(refs = it.refs - e) }
        flow.place[e] = r.place
        changeable(r, e); present(r.place, e)
        fill(r.access, r.place + property.name.asString(), e, except = null)
    }

    // ---------------------------------------------------------------- calls

    private class Lent(val argument: IrExpression, val index: Int, val mode: Mode, val source: Access)

    /** Evaluates the arguments in order. What is borrowed must stay as it is until the call starts, and only then may the function change it. */
    private fun arguments(e: IrFunctionAccessExpression, f: IrFunction) {
        if (inClause) lookOnly(f, e)
        val all = mutableListOf<Lent>()
        for ((i, p) in f.parameters.withIndex()) {
            val a = e.arguments[i] ?: continue
            val m = if (f in core.functions || f is IrConstructor && f.parentAsClass in core.classes) core.mode(f, p) else Mode.VALUE
            marked(f, p, a, m)
            when {
                m == Mode.VALUE -> visit(a)
                m == Mode.TAKE -> eval(a, To())
                core.isPlace(a) -> {
                    val r = refer(a, null) ?: return
                    if (m == Mode.CHANGE) changeable(r, a)
                    complete(r.place, a); touch(r.access, r.origins, false, a, "${f.name} borrowed ${name(r.place)}")
                    flow.place[a] = r.place
                    put(a, Live(r.place, Access(a, Right.LOOK, r.place, r.access.chain + r.origins.map { Borrowed(a, it, false) }), r.copyOf)); all += Lent(a, i, m, r.access)
                }
                inClause -> eval(a, null)
                else -> eval(a, To(only = "${f.name} only borrows this object, and here it could be one of several; decide first, for example with '@Borrow val x = …' or with an 'if' around the call"))
            }
            if (state == null) return
        }
        val places = all.map { it to resolve(it.argument, it.argument) }
        state = state!!.let { s -> s.copy(refs = s.refs - all.map { it.argument }.toSet()) }
        val changed = places.filter { it.first.mode == Mode.CHANGE }
        for ((c, r) in changed) for ((o, q) in places) if (o !== c) q.access.chain.lastOrNull { it.name !in c.source.leadsTo && it.place.overlaps(r.place) }?.let { b ->
            fail(e.arguments[maxOf(c.index, o.index)]!!, "${f.name} may change ${name(r.place)}, but also gets " + when {
                !invented(b.name) -> "${name(q.place)} by way of '${name(b.name)}', which borrows ${name(b.place)}"
                b.place == r.place -> "it as another argument"
                else -> "${name(b.place)}, which is not separate from it"
            })
        }
        for ((c, r) in changed) {
            touch(c.source, setOf(r.place), true, e, "${f.name} may have changed ${name(r.place)}")
            replaced({ r.place.covers(it) && it != r.place }, null, e)
            write(Write(r.place, f, c.index))
        }
    }

    /** The marker in front of an argument has to say what the function does with it. `this` needs none: the dot only allows one object. */
    private fun marked(f: IrFunction, p: IrValueParameter, a: IrExpression, m: Mode) {
        if (p.isReceiver()) return
        val marker = markers.of(fileOf(a), a); val written = marker?.let { "@${it.name.shortName()}" }
        val wanted = when (m) { Mode.READ -> BORROW; Mode.CHANGE -> EXCLUSIVE; else -> null }
        when {
            inClause -> if (marker != null) fail(a, "a contract only looks at objects, so nothing is marked in it; leave out '$written'")
            marker == null -> if (wanted != null && core.isPlace(a)) fail(a, "${f.name} borrows this object${if (m == Mode.CHANGE) " and may change it" else ""}: write '@${wanted.shortName()}' in front of it")
            m == Mode.VALUE -> fail(a, "only mutable objects are borrowed, and ${p.type.render()} is immutable; leave out '$written'")
            wanted == null -> fail(a, "${if (f is IrConstructor) "the new ${f.parentAsClass.name}" else f.name.asString()} takes this object over, so it is not borrowed; leave out '$written'")
            marker.name != wanted -> fail(a, "${f.name} ${if (m == Mode.CHANGE) "may change" else "only looks at"} '${p.name}': write '@${wanted.shortName()}' instead of '$written'")
            !markers.covers(marker, a) -> fail(a, "'$written' only belongs to the first part of this argument; give the object a name first")
            !core.isPlace(a) -> fail(a, "a new object is not borrowed from anybody; leave out '$written'")
        }
    }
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

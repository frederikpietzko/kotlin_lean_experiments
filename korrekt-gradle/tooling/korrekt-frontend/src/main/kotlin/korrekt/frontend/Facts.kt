package korrekt.frontend

import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.descriptors.ClassKind
import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.ir.declarations.*
import org.jetbrains.kotlin.ir.expressions.IrConst
import org.jetbrains.kotlin.ir.expressions.impl.IrAnnotationImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrConstImpl
import org.jetbrains.kotlin.ir.expressions.impl.fromSymbolOwner
import org.jetbrains.kotlin.ir.types.*
import org.jetbrains.kotlin.ir.util.*
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.FqName

private val VERIFIED = FqName("korrekt.Verified")
private val MUTABLE_CORE = FqName("korrekt.MutableCore")
val PORTABLE = FqName("korrekt.Portable")
val TRUSTED = FqName("korrekt.Trusted")
val GUARDED = FqName("korrekt.Guarded")
const val PARALLEL = DSL + "parallel"

/** Several threads can use objects of these types, as long as they can use what is inside. */
private val threadSafe = listOf("java.util.concurrent", "kotlin.concurrent.atomics", "kotlinx.coroutines", "kotlinx.atomicfu", "org.slf4j")
/** Nothing changes in these. The read-only collections are a compromise: nobody notices if somebody still changes one as a `MutableList`. */
private val immutable = ("kotlin.Pair kotlin.Triple kotlin.Lazy kotlin.UByte kotlin.UShort kotlin.UInt kotlin.ULong kotlin.collections.Iterable kotlin.collections.Collection kotlin.collections.List " +
    "kotlin.collections.Set kotlin.collections.Map kotlin.ranges.IntRange kotlin.ranges.LongRange kotlin.ranges.CharRange kotlin.ranges.ClosedRange kotlin.time.Duration kotlin.time.Instant " +
    "kotlin.uuid.Uuid kotlin.text.Regex java.math.BigDecimal java.math.BigInteger java.util.UUID java.util.Locale java.net.URI java.nio.file.Path java.nio.charset.Charset").split(' ').toSet()

fun IrType.isPortable() = annotations.any { it.symbol.owner.parentAsClass.fqNameWhenAvailable == PORTABLE }
fun IrType.arguments(): List<IrType?> = (this as? IrSimpleType)?.arguments.orEmpty().map { it.typeOrNull }
/** This type seen as its supertype [target]: an `ArrayList<Int>` is a `Collection<Int>`. */
fun IrType.asSuper(target: IrClass): IrType? {
    val c = classOrNull?.owner ?: return (classifierOrNull?.owner as? IrTypeParameter)?.superTypes?.firstNotNullOfOrNull { it.asSuper(target) }
    if (c == target) return this
    val known = c.typeParameters.zip(arguments()).mapNotNull { (p, a) -> a?.let { p.symbol to it } }.toMap()
    return c.superTypes.firstNotNullOfOrNull { it.substitute(known).asSuper(target) }
}

/** What the rest of the program has to know about a core: from its code, or, if it is in another module, from the notes that the plugin left there. */
class Facts(private val core: Core?) {
    private fun note(d: IrAnnotationContainer): Map<String, String>? = (d.annotations.firstOrNull { it.symbol.owner.parentAsClass.fqNameWhenAvailable == VERIFIED }?.arguments?.get(0) as? IrConst)?.value
        ?.toString()?.split("; ")?.associate { it.substringBefore('=') to it.substringAfter('=', "") }

    private fun own(c: IrClass) = core != null && c in core.classes
    fun isCore(c: IrClass) = own(c) || note(c) != null
    fun isMutable(c: IrClass) = if (own(c)) core!!.isMutable(c) else note(c)?.contains("mutable") == true
    fun isMutable(t: IrType) = t.nonNull().classOrNull?.owner?.let { isMutable(it) } == true
    /** A property with a function in it that is not `@Portable`, so other threads cannot get the object. */
    fun unportable(c: IrClass): String? = if (own(c)) function(c, emptySet()) else note(c)?.get("function")
    private fun function(c: IrClass, seen: Set<IrClass>): String? {
        val all = if (c.modality == Modality.SEALED) c.sealedSubclasses.map { it.owner } else listOf(c)
        for (k in all) for ((f, t) in core!!.fields(k)) {
            if (t.isFunctionType()) { if (!t.isPortable()) return "${k.name}.$f" else continue }
            val next = t.nonNull().classOrNull?.owner ?: continue
            if (next !in seen && next != c) (if (own(next)) function(next, seen + c) else unportable(next))?.let { return it }
        }
        return null
    }
    /** Does [p] keep its value for the whole life of the object? */
    fun isSteady(p: IrProperty): Boolean {
        val c = p.parent as? IrClass ?: return false
        if (own(c)) return !p.isVar && core!!.fields(c).any { it.first == p.name.asString() }
        return note(c)?.get("vals")?.split(',')?.contains(p.name.asString()) ?: false
    }

    /** Where the code of an inherited function is. */
    private fun real(f: IrFunction) = if (f is IrSimpleFunction && f.isFakeOverride) f.resolveFakeOverride() ?: f else f
    fun isCore(called: IrFunction): Boolean = real(called).let { f -> f is IrConstructor && isCore(f.parentAsClass) || core != null && (f in core.functions || f is IrSimpleFunction && f in core.templates) || note(f) != null ||
        ((f as? IrSimpleFunction)?.correspondingPropertySymbol?.owner?.parent as? IrClass)?.let { isCore(it) } == true }
    /** What a core function does with its argument [i]. */
    fun mode(called: IrFunction, i: Int): Mode {
        val f = real(called); val p = f.parameters[i]
        if (!isMutable(p.type)) return Mode.VALUE
        if (f is IrConstructor) return Mode.TAKE
        note(f)?.get("modes")?.let { return Mode.valueOf(it.split(',')[i]) }
        val property = (f as IrSimpleFunction).correspondingPropertySymbol?.owner
        if (property != null && !(core != null && f in core.functions)) return if (f == property.getter) Mode.READ else if (i == 0) Mode.CHANGE else Mode.TAKE
        return core!!.mode(f, p)
    }

    /** Leaves the notes for other modules in the compiled code. */
    fun export(context: IrPluginContext) {
        fun constructor(name: FqName) = context.finderForBuiltins().findConstructors(ClassId.topLevel(name)).singleOrNull()
        val verified = constructor(VERIFIED) ?: return; val mutable = constructor(MUTABLE_CORE)!!
        fun add(d: IrDeclaration, text: String?) = (if (text == null) mutable else verified).let { con ->
            context.metadataDeclarationRegistrar.addMetadataVisibleAnnotationsToElement(d, IrAnnotationImpl.fromSymbolOwner(con.owner.returnType, con).apply { if (text != null) arguments[0] = IrConstImpl.string(-1, -1, context.irBuiltIns.stringType, text) })
        }
        for (c in core!!.classes) {
            if (isMutable(c)) add(c, null)
            add(c, listOfNotNull(if (isMutable(c)) "mutable" else "immutable", unportable(c)?.let { "function=$it" }, "vals=" + core.properties(c).filter { isSteady(it) }.joinToString(",") { it.name.asString() }).joinToString("; "))
        }
        for (f in core.functions) if (f !in core.lambdas) add(f, "modes=" + f.parameters.indices.joinToString(",") { mode(f, it).name })
    }

    /** Why several threads cannot use a value of type [t] at the same time, or null if they can. [here] are the files of this module. */
    fun trouble(t: IrType, here: Set<IrFile>, seen: Set<IrClass> = emptySet()): String? {
        if (t.isFunctionType()) return if (t.isPortable()) null else "it is a function, and its type is not marked '@Portable'"
        if (t.isPrimitiveType() || t.isNullablePrimitiveType() || t.nonNull().isString() || t.isUnit() || t.isNothing() || t.isNullableNothing()) return null
        val c = t.classOrNull?.owner ?: return "its type is not known"
        if (c in seen) return null
        if (isMutable(c)) return CHANGES
        val name = c.fqNameWhenAvailable ?: c.name; val packages = c.packageFqName?.asString().orEmpty()
        if (name == GUARDED) return null
        if (isCore(c)) return unportable(c)?.let { "$it is a function, and its type is not marked '@Portable'" }
        fun inside() = t.arguments().firstNotNullOfOrNull { a -> if (a == null) "what is inside is not known" else if (a.isFunctionType()) "there are functions inside, and nobody knows what they use" else trouble(a, here, seen + c)?.let { "there is ${a.classFqName?.shortName() ?: a.render()} inside: $it" } }
        if (c.hasAnnotation(PORTABLE) || name.toString() in immutable || threadSafe.any { packages == it || packages.startsWith("$it.") } || packages == "java.time" || packages.startsWith("java.time.")) return inside()
        val unknown = "nobody knows if several threads can use ${c.name} at the same time. If they can, put it into a class that is marked '@Portable'"
        if (c.fileOrNull !in here) return if (c.kind == ClassKind.ENUM_CLASS) null else unknown
        if (c.kind != ClassKind.ENUM_CLASS && (c.modality == Modality.OPEN || c.modality == Modality.ABSTRACT)) return "${c.name} can have subclasses, and nobody knows if several threads can use them. If they can, mark ${c.name} with '@Portable'"
        val below = if (c.modality == Modality.SEALED) c.sealedSubclasses.map { it.owner } else c.declarations.mapNotNull { (it as? IrEnumEntry)?.correspondingClass }
        below.firstNotNullOfOrNull { trouble(it.defaultType, here, seen + c) }?.let { return it }
        // What it inherits is part of it, too.
        for (k in generateSequence(c) { it.superClass }.takeWhile { !it.defaultType.isAny() && it.fqNameWhenAvailable?.asString() != "kotlin.Enum" }) {
            if (k.fileOrNull !in here) return unknown
            for (p in k.declarations.filterIsInstance<IrProperty>()) {
                val field = p.backingField ?: continue
                if (p.isVar) return "its property '${p.name}' is a 'var'; mark ${c.name} with '@Portable' if several threads can use it anyway"
                trouble(field.type, here, seen + c)?.let { return "${k.name}.${p.name}: $it" }
            }
        }
        return inside()
    }

    companion object {
        const val CHANGES = "another thread could change it at the same time. Of a mutable object, only its 'val's can be used, because they never change; or put it into a 'Guarded'"
    }
}

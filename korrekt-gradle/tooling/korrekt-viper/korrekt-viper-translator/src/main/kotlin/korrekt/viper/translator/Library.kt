package korrekt.viper.translator

import korrekt.frontend.Core
import korrekt.frontend.MODULE
import korrekt.frontend.OLD
import korrekt.frontend.arguments
import korrekt.frontend.clauseNames
import korrekt.frontend.elements
import korrekt.frontend.error
import korrekt.frontend.fail
import korrekt.frontend.fq
import korrekt.frontend.guard
import korrekt.frontend.isFunctionType
import korrekt.frontend.isInvoke
import korrekt.frontend.property
import korrekt.pipeline.Run
import org.jetbrains.kotlin.backend.common.CommonBackendErrors
import org.jetbrains.kotlin.backend.common.actualizer.IrActualizationErrors
import org.jetbrains.kotlin.backend.common.diagnostics.SerializationErrors
import org.jetbrains.kotlin.backend.common.linkage.partial.PartialLinkageDiagnostics
import org.jetbrains.kotlin.backend.jvm.JvmBackendErrors
import org.jetbrains.kotlin.backend.konan.NativeBackendDiagnostics
import org.jetbrains.kotlin.backend.konan.checkers.NativeKlibErrors
import org.jetbrains.kotlin.backend.wasm.WasmBackendErrors
import org.jetbrains.kotlin.config.JvmTarget
import org.jetbrains.kotlin.contracts.description.KtCallsEffectDeclaration
import org.jetbrains.kotlin.descriptors.ClassKind
import org.jetbrains.kotlin.descriptors.DescriptorVisibilities
import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.diagnostics.KtDiagnosticsContainer
import org.jetbrains.kotlin.fir.analysis.collectors.AbstractDiagnosticCollector
import org.jetbrains.kotlin.fir.analysis.diagnostics.FIR_NON_SUPPRESSIBLE_ERROR_NAMES
import org.jetbrains.kotlin.fir.backend.FirMetadataSource
import org.jetbrains.kotlin.fir.contracts.FirResolvedContractDescription
import org.jetbrains.kotlin.fir.declarations.FirContractDescriptionOwner
import org.jetbrains.kotlin.fir.java.jvmTargetProvider
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.backend.js.checkers.JsKlibErrors
import org.jetbrains.kotlin.ir.backend.js.wasm.WasmKlibErrors
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrDeclaration
import org.jetbrains.kotlin.ir.declarations.IrDeclarationOrigin
import org.jetbrains.kotlin.ir.declarations.IrDeclarationWithName
import org.jetbrains.kotlin.ir.declarations.IrExternalPackageFragment
import org.jetbrains.kotlin.ir.declarations.IrField
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrLocalDelegatedProperty
import org.jetbrains.kotlin.ir.declarations.IrMutableAnnotationContainer
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.IrTypeParameter
import org.jetbrains.kotlin.ir.declarations.IrValueDeclaration
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.declarations.path
import org.jetbrains.kotlin.ir.expressions.IrCall
import org.jetbrains.kotlin.ir.expressions.IrCallableReference
import org.jetbrains.kotlin.ir.expressions.IrClassReference
import org.jetbrains.kotlin.ir.expressions.IrConstructorCall
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.expressions.IrFunctionAccessExpression
import org.jetbrains.kotlin.ir.expressions.IrGetEnumValue
import org.jetbrains.kotlin.ir.expressions.IrGetObjectValue
import org.jetbrains.kotlin.ir.expressions.IrMemberAccessExpression
import org.jetbrains.kotlin.ir.expressions.IrRichFunctionReference
import org.jetbrains.kotlin.ir.expressions.IrRichPropertyReference
import org.jetbrains.kotlin.ir.expressions.IrTypeOperatorCall
import org.jetbrains.kotlin.ir.expressions.IrValueAccessExpression
import org.jetbrains.kotlin.ir.inline.diagnostics.IrInlinerErrors
import org.jetbrains.kotlin.ir.types.IrSimpleType
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.classOrNull
import org.jetbrains.kotlin.ir.types.isBoolean
import org.jetbrains.kotlin.ir.types.isInt
import org.jetbrains.kotlin.ir.types.isLong
import org.jetbrains.kotlin.ir.types.isMarkedNullable
import org.jetbrains.kotlin.ir.types.isUnit
import org.jetbrains.kotlin.ir.types.typeOrNull
import org.jetbrains.kotlin.ir.util.fqNameWhenAvailable
import org.jetbrains.kotlin.ir.util.isFromJava
import org.jetbrains.kotlin.ir.util.parentAsClass
import org.jetbrains.kotlin.ir.util.render
import org.jetbrains.kotlin.ir.validation.IrValidationDiagnostics
import org.jetbrains.kotlin.lexer.KotlinLexer
import org.jetbrains.kotlin.lexer.KtKeywordToken
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.library.metadata.KlibDeserializedContainerSource
import org.jetbrains.kotlin.load.kotlin.JvmPackagePartSource
import org.jetbrains.kotlin.load.kotlin.KotlinJvmBinarySourceElement
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.platform.jvm.isJvm

/**
 * Where a declaration of a library is declared: its package, `/`, and its names inside of the package, such as `kotlin/Int.plus` or
 * `kotlin.ranges/until`. Null for a declaration of the sources that are compiled now, and for a local one.
 *
 * The full name of a declaration does not say this. `object kotlin { fun run(block: () -> Int) = 42 }` in the root package has a
 * member with the full name `kotlin.run`, which is also the full name of the function `run` of the package `kotlin`.
 */
fun IrDeclaration.library(): String? {
    val names = ArrayList<String>(); var at = this
    while (true) {
        names += (at as? IrDeclarationWithName ?: return null).name.asString()
        when (val parent = at.parent) {
            is IrClass -> at = parent
            is IrExternalPackageFragment -> return parent.packageFqName.asString() + "/" + names.asReversed().joinToString(".")
            else -> return null
        }
    }
}

/** Packages whose names mean something to the translation, or to the stages before it. */
private val meaningful = listOf("kotlin" to "Kotlin's library", "korrekt" to "korrekt")

/**
 * For each of these packages, a class of its library that is written into every compiled core: the annotation that the compiler
 * puts on every class, and the exception that the plugin puts around every call of a function value. Where its class file is, the
 * library is.
 */
private val anchors = mapOf("kotlin" to "kotlin.Metadata", "korrekt" to "korrekt.BrokenPromise")

/**
 * The place on the class path of the class file that declares this declaration of a library: the jar, or the directory with the
 * classes. Null if no class file declares it: for what the compiler has built in (`kotlin.Int`, `kotlin.internal.ir.EQEQ`) and for
 * a declaration of the sources.
 *
 * Where the target is no JVM, nothing has a class file: a library is a klib there, and a declaration that the compiler
 * read from one names it. The place is that klib then.
 */
private fun IrDeclaration.place(): String? {
    var top = this
    while (true) top = top.parent as? IrClass ?: break
    val klib = when (top) {
        is IrClass -> top.source as? KlibDeserializedContainerSource
        is IrSimpleFunction -> (top.containerSource ?: top.correspondingPropertySymbol?.owner?.containerSource) as? KlibDeserializedContainerSource
        is IrProperty -> top.containerSource as? KlibDeserializedContainerSource
        else -> null
    }
    if (klib != null) return klib.klib.canonicalPath.toString()
    val file = when (top) {
        is IrClass -> (top.source as? KotlinJvmBinarySourceElement)?.binaryClass
        is IrSimpleFunction -> ((top.containerSource ?: top.correspondingPropertySymbol?.owner?.containerSource) as? JvmPackagePartSource)?.knownJvmBinaryClass
        is IrProperty -> (top.containerSource as? JvmPackagePartSource)?.knownJvmBinaryClass
        else -> null
    } ?: return null
    val inside = file.classId.let { id -> (id.packageFqName.pathSegments().map { it.asString() } + id.relativeClassName.asString().replace('.', '$')).joinToString("/") + ".class" }
    return file.location.removeSuffix(inside).removeSuffix("/").removeSuffix("!")
}

/**
 * Where the libraries of [meaningful] are, by their packages, and what is wrong with a declaration that is somewhere else.
 *
 * A package says nothing about who wrote a declaration. Another module of the build, or any jar, can declare a function in the
 * package `korrekt`, and with `-Xallow-kotlin-package` one in the package `kotlin`. For the compiler that is a library like Kotlin's:
 * it takes `korrekt.parallel(first, second, combine, again)` of such a module for a call `parallel(a, b, c, 0)`, and a
 * `kotlin.let` for a receiver that is an `Int` in front of Kotlin's own, which is for every type. The frontend knew both by their
 * full names and put its meaning of the real ones in their place; the code of the others ran the first half, and the lambda, twice.
 * `r == 1` was proved for a function that returns 2, and `r == x + 1` for one that returns x + 2. (The Lean backend proves both.)
 *
 * So a declaration with such a name has to come from the place where the [anchors] class of its package is. What this does not
 * see: a jar that has that class too and stands in front of the library on the class path (it is the library then, for the
 * compiler and for the JVM). On a target that is no JVM the place is the klib that the declaration was read from.
 */
private class Places(run: Run) {
    // `kotlin.Metadata` is a class of the JVM. On another target the library of Kotlin is known by `kotlin.Unit`, which is a class of its klib there
    // (on the JVM the compiler has it built in, and it has no place).
    private val names = anchors.mapValues { (pack, name) -> if (pack == "kotlin" && run[MODULE].context.platform.let { it != null && !it.isJvm() }) "kotlin.Unit" else name }
    private val real = names.mapValues { (_, name) -> run[MODULE].context.finderForBuiltins().findClass(ClassId.topLevel(FqName(name)))?.owner?.place() }

    /** For a declaration of a library in the package [pack] (or in one inside of it) that has its class file somewhere else: where it is, and where the library is. */
    fun elsewhere(d: IrDeclaration, pack: String): String? {
        val place = d.place() ?: return null; val library = real.getValue(pack)
        return if (place == library) null else "it is declared in $place, and ${if (library == null) "no class path has ${names.getValue(pack)}" else "${names.getValue(pack)} is in $library"}"
    }
}

/**
 * Refuses every call in the core that only looks like a call of Kotlin's library or of korrekt.
 *
 * The frontend and the translation recognise what they know by the full name of what is called (`kotlin.run`, `kotlin.require`,
 * `korrekt.parallel`, `kotlin.internal.ir.EQEQ`), and the call of a function value by the name `invoke` with a function as the first
 * argument. A program can give these names to declarations of its own: an object named `kotlin` in the root package, or a function
 * `invoke(f: (Int) -> Int, x: Int)`. Such a call was once taken for the real one, its code was never looked at, and a false claim was
 * proved (the Lean backend proves them). So before anything is expanded or translated, a call whose
 * full name begins with one of these packages has to call a declaration that a library declares in a package of that name.
 *
 * After this, a full name that begins with `kotlin.` or `korrekt.` can be believed. It has to be compared as a whole, though: a part
 * of a name (how it ends, what it contains, the name without its package) is also the part of a name of the program.
 */
fun libraryNamesAreReal(core: Core, run: Run) {
    val places = Places(run)
    for (file in core.files) for (call in elements(file).filterIsInstance<IrCall>()) run.guard(core, file) {
        val name = call.fq(); val declared = call.symbol.owner.library()?.substringBefore('/')
        fun inside(pack: String) = declared == pack || declared?.startsWith("$pack.") == true
        // A declaration of Java is none of these libraries, whatever its package is called: where the translation knows them by a name,
        // they are written in Kotlin. A Java class `ranges` of the program in a package `kotlin` stands where a library stands, outside
        // of the sources that are translated, and its static methods have the full names `kotlin.ranges.until` and
        // `kotlin.ranges.contains`. `R.contains(R.until(a, b), x)` over such a class was once taken for the test of Kotlin's range,
        // and a comparison `kotlin.internal.ir.less(long, int)` of Java for the one of the compiler: two false claims were proved.
        if (call.symbol.owner.isFromJava()) meaningful.firstOrNull { (pack, _) -> name.startsWith("$pack.") }?.let { (_, whose) ->
            fail(call, "$name here is not the one of $whose: a declaration that only has that name is not supported")
        }
        meaningful.firstOrNull { (pack, _) -> name.startsWith("$pack.") && !inside(pack) }?.let { (_, whose) ->
            fail(call, "$name here is not the one of $whose: a declaration that only has that name is not supported")
        }
        // And it is that library, not another one with a package of that name.
        meaningful.firstOrNull { (pack, _) -> name.startsWith("$pack.") }?.let { (pack, whose) ->
            places.elsewhere(call.symbol.owner, pack)?.let { fail(call, "$name here is not the one of $whose: $it; a declaration that only has that name is not supported") }
        }
        if (call.isInvoke() && !inside("kotlin")) fail(call, "a function named invoke whose first argument is a function is not supported: it looks like the call of that function")
    }
    // The same for what the core names without calling it. One error for each such declaration of a file, where the file names it
    // first. A file with a call of such a declaration is left out when an error was reported above: the error is at the call then,
    // and the build has failed.
    for (file in core.files) {
        val all = elements(file); val told = HashSet<IrDeclaration>()
        if (run.failed && all.any { it is IrCall && it.symbol.owner.pretends(places) != null }) continue
        for (e in all) for (d in named(e)) if (d !in told) d.pretends(places)?.let { (name, whose) ->
            told += d; run.guard(core, file) { fail(e, "$name here is not the one of $whose: a declaration that only has that name is not supported") }
        }
    }
}

// ---------------------------------------------------------------- names where nothing is called

/**
 * The declarations that [e] names without calling them: the classes of its types and of their arguments, the supertypes of a class,
 * the class of a constructor, of an object and of an enum constant, the classes of annotations, and what stands behind `::`.
 *
 * The guard for calls does not see these, and a name is trusted here too: the compiler's own tests for the types of functions go by
 * the name of a class and its package (`kotlin.Function1`, and so every class of a package `kotlin` whose name begins with
 * `Function`), so a Java class `kotlin.Functional<A, R>` of the program is a function type for the frontend and for the model of the
 * types; the stages for objects and threads know `korrekt.Exclusive`, `korrekt.Portable` and `korrekt.Guarded` by their full names.
 * The compiler's tests for `Unit`, `String` and the other types of the core take a Java class of the program in a package `kotlin`
 * for that type too. With a Java class `kotlin.Unit` whose static initializer throws, every function without a result had that
 * class as its type, `r == 1` was proved for a function that calls one, and the call threw on the JVM. (A class `Int` inside of an
 * object `kotlin` is no number for these tests; the model refused it as a type that is not of the core.)
 */
private fun named(e: IrElement): List<IrDeclaration> {
    val out = ArrayList<IrDeclaration>()
    fun type(t: IrType?) {
        if (t !is IrSimpleType) return
        (t.classifier.owner as? IrClass)?.let { out += it }
        for (a in t.annotations) out += a.symbol.owner.parentAsClass
        for (a in t.arguments) type(a.typeOrNull)
    }
    if (e is IrMutableAnnotationContainer) for (a in e.annotations) out += a.symbol.owner.parentAsClass
    when (e) {
        is IrClass -> e.superTypes.forEach { type(it) }
        is IrTypeParameter -> e.superTypes.forEach { type(it) }
        is IrFunction -> type(e.returnType)
        is IrValueDeclaration -> type(e.type)
        is IrField -> type(e.type)
        is IrTypeOperatorCall -> type(e.typeOperand)
        is IrConstructorCall -> out += e.symbol.owner.parentAsClass
        is IrGetObjectValue -> out += e.symbol.owner
        is IrGetEnumValue -> out += e.symbol.owner.parentAsClass
        is IrClassReference -> type(e.classType)
        is IrCallableReference<*> -> (e.symbol.owner as? IrDeclaration)?.let { out += it }
        is IrRichFunctionReference -> (e.reflectionTargetSymbol?.owner as? IrDeclaration)?.let { out += it }
        is IrRichPropertyReference -> (e.reflectionTargetSymbol?.owner as? IrDeclaration)?.let { out += it }
        else -> {}
    }
    if (e is IrExpression) type(e.type)
    if (e is IrMemberAccessExpression<*>) for (t in e.typeArguments) type(t)
    return out
}

/**
 * For a declaration whose full name begins with a package that means something, and that no library declares in a package of that
 * name, or that Java declares, or that another library declares than the one of that package ([Places]): its full name, and whose it
 * only seems to be. Null for every other declaration.
 */
private fun IrDeclaration.pretends(places: Places): Pair<String, String>? {
    val name = (this as? IrDeclarationWithName)?.fqNameWhenAvailable?.asString() ?: return null
    val declared = library()?.substringBefore('/')
    return meaningful.firstOrNull { (pack, _) -> name.startsWith("$pack.") && (isFromJava() || !(declared == pack || declared?.startsWith("$pack.") == true) || places.elsewhere(this, pack) != null) }?.let { (_, whose) -> name to whose }
}

// ---------------------------------------------------------------- errors of the compiler that the program switches off

/**
 * Refuses a core file that switches off an error of the compiler.
 *
 * `@Suppress("VAL_REASSIGNMENT")` at a file, a declaration or a single statement lets the compiler go on where it would have
 * stopped, with a warning that what it does then is not specified. Every translation relies on what these errors keep out: that a
 * `val` gets its value once, that an argument has the type of its parameter, that a final function has one body. With
 * `VAL_REASSIGNMENT`, `ARGUMENT_TYPE_MISMATCH` and `OVERRIDING_FINAL_MEMBER` switched off, three functions were proved that throw on
 * the JVM: a NullPointerException behind a null check that was remembered for the old value, a ClassCastException, and an
 * IncompatibleClassChangeError when the class is loaded. (The Lean backend proves them.)
 *
 * The annotations are read from the text of the file. No tree has all of them when the translation runs: the compiler forgets an
 * annotation in front of a statement or an expression after its first phase, and takes the code out of the tree of that phase. The
 * text does not say which annotation is `Suppress` (it can have another name, by an import or a typealias), so the rule is about
 * every annotation of a core file. The compiler takes a name for suppressed if the argument is a string after it has computed the
 * constants, in any case of the letters. So an argument of an annotation is refused
 *  - if it is a string that the compiler's own list has as an error, or that a later phase of the compiler can report (with
 *    `CONFLICTING_JVM_DECLARATIONS` switched off, the class of a file had two methods `f(I)I`, both proved, and the JVM did not
 *    load it), or "errors", which stands for all of them;
 *  - if it has to be computed: a constant by its name, strings that are put together, a template. `@Suppress(NAME)` and
 *    `@Suppress("VAL_" + "REASSIGNMENT")` switch the error off just as well, and nobody sees the name here.
 * What stays possible: strings that are written out, numbers, class literals like in `@OptIn(X::class)`, and lists of these, also
 * with the name of the parameter. The ten errors that the compiler lets a program suppress on purpose (`OPT_IN_USAGE_ERROR`,
 * `DEPRECATION_ERROR` and others about what may be named) are not in its list, and so are all warnings.
 *
 * One kind of annotation is not read like this: one that the compiler's tree still has, which are those of a
 * declaration and of the file. The tree says which class such an annotation is, whatever it is called in the text, and the
 * compiler switches off errors for `kotlin.Suppress` and for nothing else: its first phase and its later ones both ask for that
 * class by its full name, so an annotation class `app.Suppress` of the program with the name of an error switches nothing off
 * (tried with a clash of two JVM signatures, an error of a later phase: it stands). So an annotation that stands in the tree at
 * exactly the place of the text, and is another class, can have any arguments:
 * `@Deprecated("", ReplaceWith("f"), DeprecationLevel.WARNING)` and `@file:JvmName("errors")` were refused before, with a message
 * about `@Suppress` in a file that has none. What the tree does not have is read as before, and the message says that nobody can
 * tell what it is: an annotation in front of an expression, a statement or a type, and one in a list.
 */
fun compilerErrorsStand(core: Core, run: Run) {
    for (file in core.files) {
        fun error(offset: Int, text: String) = run.error(file.path, file.fileEntry.getLineNumber(offset) + 1, file.fileEntry.getColumnNumber(offset) + 1, "outside the strict core: $text")
        // The compiler counts with `\n` for every end of a line.
        val text = runCatching { java.io.File(file.path).readText().replace("\r\n", "\n").replace('\r', '\n') }.getOrNull()
        if (text == null) { error(0, "internal error: the text of this file cannot be read, so nobody can see which errors of the compiler it suppresses"); continue }
        // The annotations that the tree has, with their places in the text. One of them is in the tree several times (that of a property of a constructor), at one place.
        // One whose class the tree cannot name is not in this list: the text decides about it then, as if no tree had it.
        val inTree = (elements(file).filterIsInstance<IrMutableAnnotationContainer>() + file).flatMap { it.annotations }.filter { it.startOffset >= 0 && it.endOffset > it.startOffset }
            .mapNotNull { a -> runCatching { a.symbol.owner.parentAsClass.fqNameWhenAvailable?.asString() }.getOrNull()?.let { Written(a.startOffset, a.endOffset, it == "kotlin.Suppress") } }
        for (found in suppressedErrors(text, inTree)) {
            val name = found.name; val what = "what is read as the annotation @${found.annotation} here"
            val unknown = "the text does not say which annotation this is (by an import @Suppress can have any name), and nothing else here knows an annotation in front of an expression, a statement or a type, or in a list"
            when {
                name == null && found.suppress -> error(found.offset, "an argument of an annotation that has to be computed: @Suppress with a computed name can switch off an error of the compiler, and a proof relies on what the compiler checks; in a core file an annotation can have strings that are written out, numbers, class literals and lists of them")
                name == null -> error(found.offset, "an argument that has to be computed in $what: $unknown. @Suppress with a computed name can switch off an error of the compiler, and a proof relies on what the compiler checks; so such an annotation can have strings that are written out, numbers, class literals and lists of them in a core file. (A label directly in front of a call, like 'name@f(x)', is read as an annotation too: write a space behind its '@'.)")
                found.suppress -> error(found.offset, "\"$name\" in an annotation: @Suppress with this name switches off ${if (name == AbstractDiagnosticCollector.SUPPRESS_ALL_ERRORS) "every error" else "an error"} of the compiler, and a proof relies on what the compiler checks; this is not supported in a core file")
                else -> error(found.offset, "\"$name\" in $what: $unknown. @Suppress with this name switches off ${if (name == AbstractDiagnosticCollector.SUPPRESS_ALL_ERRORS) "every error" else "an error"} of the compiler, and a proof relies on what the compiler checks; this is not supported in a core file")
            }
        }
    }
}

/** An annotation of the compiler's tree: where it is written, and whether it is `kotlin.Suppress`. */
internal class Written(val start: Int, val end: Int, val suppress: Boolean)
/**
 * Something in the arguments of an annotation that can switch off an error of the compiler: at [offset], the [name] of an error, or
 * null for something that has to be computed. [annotation]: the name that the annotation has in the text. [suppress]: it is
 * `kotlin.Suppress` by the tree, or has that name in the text; otherwise nobody knows what it is.
 */
internal class Suppressed(val offset: Int, val name: String?, val annotation: String, val suppress: Boolean)

/**
 * What the arguments of the annotations of a Kotlin [text] have that can switch off an error of the compiler, each with its place:
 * a string that names an error, or (with null) something that has to be computed.
 *
 * An annotation is `@` with a name or `[` directly behind it, where the name can have a target with `:` in front. Then comes a
 * list in `[ ]`, or the name, type arguments or none, and arguments in `( )` or none. Not an annotation is `@` behind `return`,
 * `break`, `continue`, `this` and `super`, which the compiler reads as a label there, and `@` with space behind it, which ends the
 * name of a label. Space and comments between the other parts are passed over, also where the compiler would end the annotation:
 * that takes more for an annotation than is one, and never less. So a label that is written directly in front of a call,
 * like `name@f(..)`, is read as an annotation with the arguments `(..)`. One case is left out as the compiler leaves it out:
 * brackets with space in front and `->` behind them are the parameters of a function type with an annotation, as in
 * `@Portable (Int) -> Int`. Where no type stands, the compiler takes such brackets for arguments and then ends with a syntax
 * error at the arrow, and a syntax error cannot be switched off.
 *
 * `@` directly in front of `for` or `while` is no annotation either: `loop@for (..)` and `loop@while (..)` are loops
 * with a label, which were read as annotations with the arguments `(..)`. These two words are never the name of an annotation:
 * the compiler keeps them for itself, so `@for(..)` that is no label is a syntax error, and a syntax error cannot be switched
 * off. (An annotation can be called `for` with backticks, which is another token, and is read as before.)
 *
 * [inTree]: the annotations that the compiler's tree has for this text. One that is written at exactly the place of an annotation
 * of the text, from its `@` or its name to the bracket that closes its arguments, says what that annotation is: if it is not
 * `kotlin.Suppress`, nothing of it is reported. A list in `[ ]` is never looked up there.
 */
internal fun suppressedErrors(text: String, inTree: List<Written> = emptyList()): List<Suppressed> {
    class Token(val type: Any?, val start: Int, val text: String, val spaceBefore: Boolean)
    val tokens = ArrayList<Token>(); val lexer = KotlinLexer(); lexer.start(text)
    var space = false
    while (true) {
        val type = lexer.tokenType ?: break
        if (KtTokens.WHITE_SPACE_OR_COMMENT_BIT_SET.contains(type)) space = true else { tokens += Token(type, lexer.tokenStart, lexer.tokenText, space); space = false }
        lexer.advance()
    }
    fun type(i: Int) = tokens.getOrNull(i)?.type
    fun word(i: Int) = type(i).let { it == KtTokens.IDENTIFIER || it is KtKeywordToken }
    val labels = setOf<Any?>(KtTokens.RETURN_KEYWORD, KtTokens.BREAK_KEYWORD, KtTokens.CONTINUE_KEYWORD, KtTokens.THIS_KEYWORD, KtTokens.SUPER_KEYWORD)
    val found = ArrayList<Suppressed>()

    // The brackets that open the arguments of an annotation, or its list, each with the name of the annotation as it is written, and whether that is known to be `Suppress`.
    val opens = HashSet<Int>(); val names = HashMap<Int, String>(); val suppress = HashSet<Int>()
    for (at in tokens.indices) if (type(at) == KtTokens.AT) {
        if (at + 1 >= tokens.size || tokens[at + 1].spaceBefore) continue
        if (!tokens[at].spaceBefore && type(at - 1) in labels) continue
        // `loop@for (..)`, `loop@while (..)`: a loop with a label.
        if (type(at + 1) == KtTokens.FOR_KEYWORD || type(at + 1) == KtTokens.WHILE_KEYWORD) continue
        var i = at + 1
        if (word(i) && type(i + 1) == KtTokens.COLON) i += 2
        if (type(i) == KtTokens.LBRACKET) {
            // A list is not looked up one by one. If the tree has a `Suppress` inside of its brackets, the list has one.
            var end = i; var depth = 0
            do { if (type(end) == KtTokens.LBRACKET) depth++ else if (type(end) == KtTokens.RBRACKET) depth--; end++ } while (depth > 0 && end < tokens.size)
            opens += i; names[i] = "[..]"
            if (depth == 0 && inTree.any { it.suppress && it.start >= tokens[i].start && it.end <= tokens[end - 1].start }) suppress += i
            continue
        }
        if (!word(i)) continue
        val first = i
        i++
        while (type(i) == KtTokens.DOT && word(i + 1)) i += 2
        val name = (first until i).joinToString("") { tokens[it].text }
        if (type(i) == KtTokens.LT) {
            var depth = 0
            do { if (type(i) == KtTokens.LT) depth++ else if (type(i) == KtTokens.GT) depth--; i++ } while (depth > 0 && i < tokens.size)
        }
        if (type(i) != KtTokens.LPAR) continue
        // `@Portable (Int) -> Int`: with space in front and an arrow behind, the brackets are the parameters of a function type.
        var close = i; var depth = 0
        do { if (type(close) == KtTokens.LPAR) depth++ else if (type(close) == KtTokens.RPAR) depth--; close++ } while (depth > 0 && close < tokens.size)
        if (tokens[i].spaceBefore && type(close) == KtTokens.ARROW) continue
        // What the tree has at this place. The brackets are closed (`depth`), so `close - 1` is the bracket that ends the arguments.
        val same = if (depth != 0) emptyList() else inTree.filter { it.end == tokens[close - 1].start + 1 && (it.start == tokens[at].start || it.start == tokens[at + 1].start || it.start == tokens[first].start) }
        if (same.isNotEmpty() && same.none { it.suppress }) continue
        opens += i; names[i] = name
        if (same.isNotEmpty() || name == "Suppress" || name == "kotlin.Suppress") suppress += i
    }

    // What is written out. In a list of annotations, the names of the annotations stand between their arguments.
    val plain = setOf<Any?>(KtTokens.COMMA, KtTokens.LBRACKET, KtTokens.RBRACKET, KtTokens.LPAR, KtTokens.RPAR, KtTokens.MUL, KtTokens.INTEGER_LITERAL, KtTokens.FLOAT_LITERAL,
        KtTokens.CHARACTER_LITERAL, KtTokens.TRUE_KEYWORD, KtTokens.FALSE_KEYWORD, KtTokens.NULL_KEYWORD, KtTokens.OPEN_QUOTE, KtTokens.CLOSING_QUOTE, KtTokens.REGULAR_STRING_PART,
        KtTokens.ESCAPE_SEQUENCE, KtTokens.INTERPOLATION_PREFIX)
    fun computed(open: Int) {
        val list = type(open) == KtTokens.LBRACKET
        var depth = 0; var i = open
        while (i < tokens.size) {
            val t = type(i)
            if (t == KtTokens.LPAR || t == KtTokens.LBRACKET) depth++
            if (t == KtTokens.RPAR || t == KtTokens.RBRACKET) { depth--; if (depth == 0) return }
            when {
                t in plain -> i++
                // The name of an annotation in a list, with its type arguments: `@[A B<T>("x")]`.
                list && depth == 1 && (word(i) || t == KtTokens.DOT) -> i++
                list && depth == 1 && t == KtTokens.LT -> { var d = 0; do { if (type(i) == KtTokens.LT) d++ else if (type(i) == KtTokens.GT) d--; i++ } while (d > 0 && i < tokens.size) }
                // The name of a parameter: `names = ..`.
                t == KtTokens.IDENTIFIER && type(i + 1) == KtTokens.EQ && (type(i - 1) == KtTokens.LPAR || type(i - 1) == KtTokens.COMMA) -> i += 2
                word(i) -> {
                    // A class literal: `a.b.C::class`.
                    var j = i + 1
                    while (type(j) == KtTokens.DOT && word(j + 1)) j += 2
                    if (type(j) == KtTokens.COLONCOLON && type(j + 1) == KtTokens.CLASS_KEYWORD) i = j + 2 else { found += Suppressed(tokens[i].start, null, names.getValue(open), open in suppress); return }
                }
                else -> { found += Suppressed(tokens[i].start, null, names.getValue(open), open in suppress); return }
            }
        }
    }
    for (open in opens.sorted()) computed(open)

    // For every bracket that is open, the annotation that it is inside of (its own bracket; null: none); and for every string that is open, what it says so far (null: it has a template in it, and is no name).
    val inside = ArrayList<Int?>(); val strings = ArrayList<Pair<Int, StringBuilder?>>()
    for ((i, t) in tokens.withIndex()) when (t.type) {
        KtTokens.LPAR, KtTokens.LBRACKET, KtTokens.LBRACE -> inside += (if (i in opens) i else inside.lastOrNull())
        KtTokens.LONG_TEMPLATE_ENTRY_START -> { inside += inside.lastOrNull(); strings.lastOrNull()?.let { strings[strings.lastIndex] = it.first to null } }
        KtTokens.RPAR, KtTokens.RBRACKET, KtTokens.RBRACE, KtTokens.LONG_TEMPLATE_ENTRY_END -> if (inside.isNotEmpty()) inside.removeAt(inside.lastIndex)
        KtTokens.OPEN_QUOTE -> strings += t.start to StringBuilder()
        KtTokens.SHORT_TEMPLATE_ENTRY_START -> strings.lastOrNull()?.let { strings[strings.lastIndex] = it.first to null }
        KtTokens.REGULAR_STRING_PART -> strings.lastOrNull()?.second?.append(t.text)
        KtTokens.ESCAPE_SEQUENCE -> strings.lastOrNull()?.second?.append(unescaped(t.text))
        KtTokens.CLOSING_QUOTE -> if (strings.isNotEmpty()) {
            val (start, said) = strings.removeAt(strings.lastIndex)
            val name = said?.toString()?.let { if (it == AbstractDiagnosticCollector.SUPPRESS_ALL_ERRORS) it else it.uppercase() }
            val open = inside.lastOrNull()
            if (open != null && name != null && (name == AbstractDiagnosticCollector.SUPPRESS_ALL_ERRORS || name in errorNames)) found += Suppressed(start, name, names.getValue(open), open in suppress)
        }
        else -> {}
    }
    return found.sortedBy { it.offset }
}

/**
 * The names that switch off an error. For its first phase the compiler has a list. The later phases have none: they report that
 * two functions get one name on the JVM, or that a constant cannot be computed, and take any `@Suppress` of a declaration or a file
 * with the name of what they report. So all that they can report is taken, a warning among it too. A phase that this compiler
 * cannot load reports nothing here.
 */
private val errorNames: Set<String> by lazy {
    val later = listOf<() -> KtDiagnosticsContainer>({ JvmBackendErrors }, { CommonBackendErrors }, { IrActualizationErrors }, { SerializationErrors }, { IrValidationDiagnostics }, { IrInlinerErrors },
        { PartialLinkageDiagnostics }, { JsKlibErrors }, { WasmKlibErrors }, { WasmBackendErrors }, { NativeBackendDiagnostics }, { NativeKlibErrors })
    FIR_NON_SUPPRESSIBLE_ERROR_NAMES + later.flatMap { container -> runCatching { container().getRendererFactory().MAP.factories.map { it.name.uppercase() } }.getOrDefault(emptyList()) }
}

/** What an escape in a string stands for. One that Kotlin does not know stands for a sign that is in no name. */
private fun unescaped(escape: String): String = when {
    escape.startsWith("\\u") -> escape.drop(2).toIntOrNull(16)?.toChar()?.toString() ?: "\u0000"
    else -> when (escape) { "\\t" -> "\t"; "\\b" -> "\b"; "\\n" -> "\n"; "\\r" -> "\r"; "\\'" -> "'"; "\\\"" -> "\""; "\\\\" -> "\\"; "\\$" -> "$"; else -> "\u0000" }
}

// ---------------------------------------------------------------- who keeps a sealed hierarchy closed

/**
 * Refuses a sealed class or interface in a core that is compiled for a JVM before 17.
 *
 * Every proof about a sealed hierarchy takes its cases for all there are. The compiler keeps other Kotlin code from adding one, but
 * not a Java class of the same module, not a file that switches that error off, and nothing that is compiled apart. Only from
 * target 17 on the list of the cases is in the class file, and the JVM itself refuses to load a class that is not in it. With
 * target 11, a Java class that implements a sealed interface of the core made a `when` over it, which was proved, throw
 * NoWhenBranchMatchedException. (The Lean backend proves it.)
 *
 * The target is asked from the session of the compiler's first tree, where the compiler keeps it for its own checks: the platform
 * that a plugin is told has no version in it. A core for the JVM where no target is found is refused too, as nobody knows it
 * then. For another platform nothing is said here: there is no such list there, and only the JVM has been compared with the proofs.
 */
fun sealedStaysClosed(core: Core, run: Run) {
    if (run[MODULE].context.platform.let { it != null && !it.isJvm() }) return
    fun all(k: IrClass): List<IrClass> = listOf(k) + k.declarations.filterIsInstance<IrClass>().flatMap(::all)
    for (file in core.files) {
        val target = (file.metadata as? FirMetadataSource.File)?.fir?.moduleData?.session?.jvmTargetProvider?.jvmTarget
        if (target != null && target.majorVersion >= JvmTarget.JVM_17.majorVersion) continue
        for (k in file.declarations.filterIsInstance<IrClass>().flatMap(::all)) if (k.modality == Modality.SEALED)
            run.error(file, k, "outside the strict core: the sealed ${if (k.kind == ClassKind.INTERFACE) "interface" else "class"} ${k.name} in a core needs the JVM target 17 or higher (this one is ${target?.description ?: "not known"}): before 17 the JVM lets any class be one more case of it, and a proof takes the cases for all there are")
    }
}

// ---------------------------------------------------------------- classes in the place of other classes

/**
 * Refuses a module whose own sources put a class where a proof takes another one to be.
 *
 * A proof is about the classes that the compiler makes for the core, and it takes Kotlin's library and korrekt's for what they are.
 * Which class the JVM loads for a name is decided by the class path, and there the classes of a module stand in front of its
 * libraries. No tree names a Java class `kotlin.jvm.internal.Intrinsics` of the program: the compiled code of `a == b` calls its
 * `areEqual`, and `r == (a.v == b.v)` was proved for a function that returned false for two equal values. A Java class
 * `bank.core.CoreKt` stood where the class of the file `Core.kt` was expected, and a function that was proved to return 1
 * returned 2. (The Lean backend proves both.)
 *
 * So no source of the module is in a package `kotlin...` or `korrekt...`, neither a Kotlin file (for `kotlin` the compiler wants an
 * option) nor a Java file, and no Java file is in the package of a core file. The Java compiler writes a class for every class of a
 * file, whatever the file is called, so any Java file of such a package can make the class of a Kotlin file of the core, or the
 * table that a `when` over an enum reads (`CoreKt$WhenMappings`). Its package is the one that the file declares: that is what
 * the Java compiler goes by, wherever the file lies.
 *
 * And no Java file is in a package whose classes the thread check takes for safe to share by the name of the package alone
 * ([safeByPackage]). That check reads the Kotlin files of the module and no Java file: two threads changed one counter of the core
 * through a Java class `org.slf4j.Holder` of the program, and it said nothing. (No proof of this backend: it has no mutable objects
 * yet. The stages that both backends share accept the program.)
 *
 * And with `boundary=total` the module has no Java file at all. The build then says that the code of the module
 * outside of the core cannot break what was proved, and the check behind that sentence visits the Kotlin files: a Java class kept
 * a counter of the core in a field, another one made the counter itself, a third took it out of a `Guarded`, each let two
 * threads change it, and two million steps counted 1009361. (No proof of this backend: the check is in a stage that both
 * backends share, and it accepts the four programs.) A module with `check=users` has no translation, so nothing is said there.
 *
 * The Java files are those that the compiler was given ([Compilation]). Silent after another error, like the second part of
 * [libraryNamesAreReal]: a class of such a package that the core names has its error there. Not seen from here: Java files that
 * only the Java compiler gets, a library of the build with such a class, a Kotlin file outside of the core that switches off
 * errors of the compiler to give its class another name on the JVM, and the class path that the program is started with.
 */
fun classesStandAlone(core: Core, run: Run) {
    if (run.failed) return
    val module = run[MODULE]
    fun whose(pack: String) = meaningful.firstOrNull { (p, _) -> pack == p || pack.startsWith("$p.") }?.second
    val taken = "a class of the program that the JVM loads in the place of one of them is checked by nobody"
    for (file in module.files) whose(file.packageFqName.asString())?.let {
        run.error(file, null, "outside the strict core: this file is in the package ${file.packageFqName}, where the classes of $it are: $taken")
    }
    if (module.context.platform.let { it != null && !it.isJvm() }) return
    val sources = compilation(run)
    val unread = "so its classes could take the place of classes of the core or of Kotlin's library"
    // Without the list nothing can be said, and a build of which nothing can be said has not been checked.
    if (sources == null) return run.error(core.files[0], null, "outside the strict core: internal error: the Viper translator was not told which Java files this module has (its CompilationRegistrar did not run), so one of them could take the place of a class of the core or of Kotlin's library")
    val given = sources.javaFiles() ?: return run.error(core.files[0], null, "outside the strict core: the Java files of this module cannot be listed (a directory of them cannot be read to its end), so one of them could take the place of a class of the core or of Kotlin's library")
    val ofCore = core.files.map { it.packageFqName.asString() }.toSet()
    for (file in given) {
        fun error(text: String) = run.error(file.path, 1, 1, "outside the strict core: $text")
        // Strictly as UTF-8: in another encoding the declaration could stand where it is not seen here.
        val text = runCatching { Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(file.readBytes())).toString() }.getOrNull()
        val pack = text?.let { javaPackage(it) }
        when {
            text == null -> error("this Java file cannot be read as text in UTF-8: its package is not known here, $unread")
            pack == null -> error("the package of this Java file cannot be read here (a declaration that is not written out in plain letters), $unread")
            whose(pack) != null -> error("this Java file is in the package $pack, where the classes of ${whose(pack)} are: $taken")
            safeByPackage.any { pack == it || pack.startsWith("$it.") } -> error("this Java file is in the package $pack: the check of what threads share takes every class of this package for safe by its name, and it reads no Java file, so put it into a package of its own")
            pack in ofCore -> error("this Java file is in ${if (pack.isEmpty()) "no package, like a file of the core" else "the package $pack of the core"}: the JVM can load a class of a Java file in the place of a class that the compiler makes for the core, so put it into a package of its own")
            // With `boundary=total` the build says that the other code of this module keeps every object of the core to one thread.
            run.settings.totalBoundary -> error("this module has a Java file, and its boundary is 'total': that says that the code of this module outside of the core cannot break what was proved, and the check of that code (what it does with an object of the core that can change, and which threads reach it) reads the Kotlin files of the module and no Java file. Java code of the module can keep such an object in a field, hand it to two threads or take it out of a Guarded, and nothing is said. Put the Java code into a module of its own, which this build then says nothing about, or leave out 'boundary=total'")
        }
    }
}

/** What the compiler was told ([Compilation]), found through a file of the module. Null if nobody has left it there. */
private fun compilation(run: Run): Compilation? = run[MODULE].files.firstNotNullOfOrNull { (it.metadata as? FirMetadataSource.File)?.fir?.moduleData?.session?.compilation }

/**
 * The packages whose classes the thread check takes for safe to share because of the name of the package (`threadSafe` in Facts.kt
 * of the frontend, which is private there), as far as a program can have classes in them. Not here: `java...`, where the JVM loads
 * no class of a program, and `kotlin...`, where [classesStandAlone] refuses every source.
 */
internal val safeByPackage = listOf("kotlinx.coroutines", "kotlinx.atomicfu", "org.slf4j")

/**
 * The package that a Java [text] declares; empty if it declares none, null if the declaration cannot be read with certainty.
 *
 * `package` is a word that Java keeps for this one use, so wherever it stands in the code, the name behind it is the package.
 * Java reads `\u0070ackage` as that word too, so the escapes are taken first, and what a comment or a string says is no code.
 * Java also passes over some characters inside of a word, which nobody sees (`Character.isIdentifierIgnorable`): code that has one
 * is not read here. What is a letter of a name is asked from Java itself.
 */
internal fun javaPackage(text: String): String? {
    // An escape is a backslash, one `u` or more, and four digits, where the number of backslashes in front of it is even.
    val plain = StringBuilder(); var i = 0
    while (i < text.length) {
        if (text[i] == '\\' && i + 1 < text.length && text[i + 1] == 'u') {
            var j = i + 1; while (j < text.length && text[j] == 'u') j++
            val digits = text.substring(j, minOf(j + 4, text.length)).takeIf { d -> d.length == 4 && d.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' } } ?: return null
            plain.append(digits.toInt(16).toChar()); i = j + 4
        } else if (text[i] == '\\' && i + 1 < text.length) { plain.append(text, i, i + 2); i += 2 } else plain.append(text[i++])
    }
    val code = StringBuilder(); i = 0
    fun at(s: String) = plain.startsWith(s, i)
    while (i < plain.length) when {
        at("//") -> { while (i < plain.length && plain[i] != '\n' && plain[i] != '\r') i++ }
        at("/*") -> { i = plain.indexOf("*/", i + 2).let { if (it < 0) return null else it + 2 }; code.append(' ') }
        at("\"\"\"") -> { i += 3; while (!at("\"\"\"")) { if (i >= plain.length) return null; i += if (plain[i] == '\\') 2 else 1 }; i += 3; code.append(' ') }
        plain[i] == '"' || plain[i] == '\'' -> { val quote = plain[i++]; while (i < plain.length && plain[i] != quote) { if (plain[i] == '\n' || plain[i] == '\r') return null; i += if (plain[i] == '\\') 2 else 1 }; if (i >= plain.length) return null; i++; code.append(' ') }
        else -> code.append(plain[i++])
    }
    if (code.codePoints().anyMatch { Character.isIdentifierIgnorable(it) }) return null
    // The word alone, not a part of a longer name.
    val word = "package"; var found = code.indexOf(word)
    while (found >= 0 && (found > 0 && Character.isJavaIdentifierPart(code.codePointBefore(found)) || found + word.length < code.length && Character.isJavaIdentifierPart(code.codePointAt(found + word.length)))) found = code.indexOf(word, found + 1)
    if (found < 0) return ""
    val end = code.indexOf(";", found).takeIf { it >= 0 } ?: return null
    val name = code.substring(found + word.length, end).filterNot { it.isWhitespace() }
    val names = name.split('.').all { part -> part.isNotEmpty() && Character.isJavaIdentifierStart(part.codePointAt(0)) && part.codePoints().allMatch { Character.isJavaIdentifierPart(it) } }
    return name.takeIf { names }
}

// ---------------------------------------------------------------- declarations inside of a function

/**
 * Says that a class, an object and a delegated property cannot be declared inside of a function of the core.
 *
 * No proof was ever in danger: for each of them the stage that expands lambdas ends with an exception of the compiler (`Parent of
 * element ... is not initialized`), with either backend. But an exception tells the writer of the program nothing. This runs in
 * the stage before that one, so the build ends here with a message. (With the Lean backend the exception stays.)
 */
fun insideOfFunctionsIsCode(core: Core, run: Run) {
    for (file in core.files) for (e in elements(file)) when {
        e is IrLocalDelegatedProperty -> run.error(file, e, "outside the strict core: a property with 'by' inside of a function is outside the core subset")
        e is IrClass && e.visibility == DescriptorVisibilities.LOCAL && (e.parent as? IrClass)?.visibility != DescriptorVisibilities.LOCAL ->
            run.error(file, e, "outside the strict core: ${if (e.name.isSpecial) "an object that is made in place ('object { }')" else "a class that is declared inside of a function"} is outside the core subset")
    }
}

// ---------------------------------------------------------------- who makes the values of a value class

/**
 * Refuses a function with `@JvmName` that takes a value of a value class.
 *
 * A proof takes every value of a class for one that its `init` conditions hold for: nobody gets a value past the constructor. On
 * the JVM a value class is the value inside of it, and a function that takes one takes that value. The compiler gives such a
 * function a name that Java cannot write (`depth-a1b2c3`), so only Kotlin code calls it, and Kotlin code makes the value with the
 * constructor. With `@JvmName` the function has the name that the program gives it, and Java calls it with any number:
 * `@JvmName("depth") fun depth(m: Meters): Int` was proved to return no negative number, and `CoreKt.depth(-5)` was -5. (The Lean
 * backend proves it.)
 *
 * Refused whatever the class checks: a value class without a condition can hold one that has some, and that one is unpacked too.
 * `JvmName` is the annotation of Kotlin's library ([library]); on a file it names the class of the file and changes no function.
 * Not closed by this, and by nothing here: a caller that is no source can write any name (reflection, a class file that was not
 * made by a compiler for Kotlin or Java).
 */
fun valuesComeFromConstructors(core: Core, run: Run) {
    for (file in core.files) for (f in elements(file).filterIsInstance<IrSimpleFunction>()) {
        if (f.annotations.none { it.symbol.owner.parentAsClass.library() == "kotlin.jvm/JvmName" }) continue
        val of = f.parameters.firstNotNullOfOrNull { p -> p.type.classOrNull?.owner?.takeIf { it.isValue } } ?: continue
        val name = f.correspondingPropertySymbol?.owner?.name ?: f.name
        run.error(file, f, "outside the strict core: $name has '@JvmName' and takes a value of the value class ${of.name}: Java can then call it by that name with a value that the constructor of ${of.name} never saw, and a proof takes every value for one that the 'init' conditions hold for. This is not supported in a core; without '@JvmName' only Kotlin code can call the function")
    }
}

// ---------------------------------------------------------------- who keeps null out

/**
 * Refuses a core that is compiled without the checks of its parameters (`-Xno-param-assertions`).
 *
 * A proof takes a parameter for what its type says, and a type without `?` has no null. Kotlin code cannot hand one over. Java
 * can, and the compiled function throws at once, because the compiler writes a check in front of its code. With the option it
 * writes none: `fun isNull(b: Box): Boolean { val x: Box? = b; return x == null }` was proved to return false, and
 * `CoreKt.isNull(null)` was true. (The Lean backend proves it.) A private function has no such check in any case; nobody outside
 * of its file can call it.
 *
 * Says nothing if nobody has left the options of the compiler ([compilation]): [classesStandAlone] reports that.
 *
 * Two more ways for a null to get in, past every check that the compiler writes:
 *
 *  - The result of a `@Trusted` function. What a function value returns is an `Object` for the JVM, and the compiled call casts it;
 *    a cast lets null through. `fun kind(@Trusted f: (Int) -> Sh): Int` was proved to return 1 or 2 for the two cases of `Sh`, and
 *    with a lambda of Java that returns null it returned 3; a property of the result was read, and the NullPointerException left
 *    verified code as it was. (The Lean backend proves both.) A function that returns null does return, and always with the same
 *    result, which is all that `@Trusted` asks of it. A result that is an `Int`, a `Long`, a `Boolean` or a value class is taken out
 *    of its box at the call, inside of the `try` that the plugin writes around it, so a null there ends as a `BrokenPromise`; a
 *    result `Unit` is never looked at; and a type with `?` says that there can be a null. Every other result is refused. (The place
 *    for a check of the result is that `try`, in the stage that both backends share.) A function value that is not `@Trusted` comes
 *    from the core, or the build says with `boundary=total` that it must not come from outside.
 *  - A `var` with `@JvmField`. It is a public field of the class then, and Java assigns it without the setter: a null where the
 *    type has none (`b.name = null`, and `b.name.s` was proved and threw), and a value that an `init` condition forbids, also when
 *    the setter is `internal` or `private` (`p.n = -1`, and `r >= 0` was proved for a function that returned -1). (The Lean backend
 *    proves both.) A `val` with `@JvmField` is a final field, which nobody assigns.
 *
 * Not closed by this, and by nothing in this backend: what is `internal` in a core is public in its class file, so Java calls an
 * `internal` function with arguments that its `requires` forbids, and an `internal` setter (as `setN$main`) next to an `init`
 * condition. The stage that checks the boundary takes `internal` for inside, and tells people to write `internal set`; only
 * `@JvmSynthetic` hides such a declaration from the Java compiler.
 */
fun nullStaysOutside(core: Core, run: Run) {
    if (run[MODULE].context.platform.let { it != null && !it.isJvm() }) return
    if (compilation(run)?.checksParameters == false) run.error(core.files[0], null, "outside the strict core: this core is compiled with -Xno-param-assertions: its functions then do not check that Java hands over no null where the type has none, and a proof takes every parameter for what its type says. This is not supported for a core")
    fun IrDeclaration.has(annotation: String) = annotations.any { it.symbol.owner.parentAsClass.library() == annotation }
    for (file in core.files) for (e in elements(file)) when {
        e is IrValueParameter && e.has("korrekt/Trusted") && e.type.isFunctionType() -> {
            val result = e.type.arguments().lastOrNull()
            if (result == null || !(result.isMarkedNullable() || result.isInt() || result.isLong() || result.isBoolean() || result.isUnit() || result.classOrNull?.owner?.isValue == true))
                run.error(file, e, "outside the strict core: the '@Trusted' function ${e.name} returns ${result?.render() ?: "a type that is not known"}: a function that is not written in Kotlin (a lambda of Java) can return null there although the type has none, nothing checks its result, and a proof takes the result for what its type says. This is not supported in a core yet; the result of a '@Trusted' function can be an Int, a Long, a Boolean, a value class, Unit, or a type with '?'")
        }
        e is IrProperty && e.isVar && (e.has("kotlin.jvm/JvmField") || e.backingField?.has("kotlin.jvm/JvmField") == true) ->
            run.error(file, e, "outside the strict core: the 'var' ${e.name} has '@JvmField': it is a public field of its class then, which Java assigns without the setter, so a null where the type has none, or a value that an 'init' condition forbids, gets into the object whatever the setter allows, and a proof takes every object for one that only the core has changed. This is not supported in a core; without '@JvmField' only the setter assigns it")
    }
}

// ---------------------------------------------------------------- the constants of an enum class as a list (C22 of the known errors)

/**
 * Refuses `Color.entries`, the list of the constants of an enum class of the core.
 *
 * Kotlin declares it in the enum class as a property that is read without an object in front. No proof was ever in danger: the check
 * of ownership, which every backend shares, takes the call for the read of a property of an object of the core, asks for the object,
 * and ends the compilation with an exception (`Index 0 out of bounds for length 0`). But an exception tells the writer of the
 * program nothing. This runs in a stage before that one, so the build ends here with a message. (With the Lean backend the
 * exception stays.)
 */
fun everyPropertyHasItsObject(core: Core, run: Run) {
    for (file in core.files) for (e in elements(file)) if (e is IrCall && e.arguments.isEmpty()) core.property(e)?.let { p ->
        val c = p.parent as IrClass
        run.error(file, e, "outside the strict core: ${c.name}.${p.name} is outside the core subset" + if (c.kind == ClassKind.ENUM_CLASS) ": the constants of an enum class as a list are no value of the core" else "")
    }
}

// ---------------------------------------------------------------- what a function tells the compiler about itself

/**
 * Refuses a function of the core that has a `contract { }` of Kotlin.
 *
 * The compiler believes such a contract without a check, in every function that calls the one that has it, and a proof reads the
 * code as the compiler left it. With `returns(true) implies (s is Circle)` it writes a cast behind the call, with
 * `returns(true) implies (x == null)` it takes `x!!` and `x ?: return 7` for expressions that never have a value, and with
 * `callsInPlace(block, EXACTLY_ONCE)` it takes the code behind `f { return x }` for code that no run reaches. Where the contract
 * says more than the function does, the JVM runs something that no proof spoke about. Functions behind such a contract were
 * proved that throw a ClassCastException, a KotlinNothingValueException or a NullPointerException on the JVM, each found at
 * another place: a cast in code and in a clause, `!!` in code and in a clause, a value of the type Nothing. Each of these places
 * has a check of its own in the translation of a function (`smart cast`, `a value that cannot exist`, `null check`, a clause that
 * is undefined), and they stay: the compiler knows such things from a test in the code as well. The last one had none: the end
 * of a function that is reached without a `return`, where the JVM returns null for a type that has no null. This is the root.
 *
 * The contract is not in the tree that a translation reads: the compiler takes it out of the code of the function. It is in the
 * declaration of the compiler's first tree, which every function of the sources still names. Every contract is refused, also one
 * that is true: nobody here proves a contract of Kotlin, so nobody can tell which one is true.
 *
 * The functions of Kotlin's library keep their contracts (`let`, `run`, `require`): they are no functions of a core,
 * [libraryNamesAreReal] makes sure that they are the real ones, and what they say is taken for true like the rest of that library.
 * korrekt's own functions have none. Every other function that is declared outside of the core, in this module, in another one
 * or in a library, is no function of the core: its call in a core is refused where the code is read (`call to .., which is not a
 * core function`), whatever it tells the compiler.
 */
fun onlyProofsAreBelieved(core: Core, run: Run) {
    for (file in core.files) for (f in elements(file).filterIsInstance<IrFunction>()) {
        val name = ((f as? IrSimpleFunction)?.correspondingPropertySymbol?.owner?.name ?: f.name).let { if (it.isSpecial) "this function" else it.asString() }
        val declared = f.declared()
        // Without the declaration nobody knows what the compiler was told. What the compiler writes itself has none: the functions of a data class, an accessor
        // without code, and the function that it makes for `::f`, which has the name of `f` and the origin of a lambda. (A lambda cannot have a contract.)
        if (declared == null) {
            if (f.origin == IrDeclarationOrigin.DEFINED || f.origin == IrDeclarationOrigin.LOCAL_FUNCTION)
                run.error(file, f, "outside the strict core: internal error: the declaration of $name as the compiler read it is not to be found, so nobody can see whether it has a 'contract { }' of Kotlin, which the compiler believes without a check")
            continue
        }
        val contract = declared.contractDescription ?: continue
        val effects = (contract as? FirResolvedContractDescription)?.takeIf { it.unresolvedEffects.isEmpty() }?.effects?.map { it.effect }
        // `contract { }` with nothing in it says nothing. (The compiler refuses that today.)
        if (effects != null && effects.isEmpty()) continue
        val inPlace = effects != null && effects.all { it is KtCallsEffectDeclaration<*, *> }
        val instead = if (inPlace) "Leave it out (an 'inline' function of the core is verified where it is used, with the lambda in its place), and give a 'val' its value where it is declared"
            else "Say it as an 'ensures { }' of $name, which is proved, and test the value again in the code that calls $name ('if (x != null)', 'if (s is Circle)')"
        val at = contract.source?.startOffset?.takeIf { it >= 0 } ?: f.startOffset.coerceAtLeast(0)
        run.error(file.path, file.fileEntry.getLineNumber(at) + 1, file.fileEntry.getColumnNumber(at) + 1, "outside the strict core: $name has a 'contract { }' of Kotlin, which the compiler believes without a check, and the proof reads the code as the compiler left it. $instead")
    }
}

/** The declaration of a function of the sources in the compiler's first tree, which has what the function tells the compiler about itself. Null if the tree names none. */
private fun IrFunction.declared(): FirContractDescriptionOwner? {
    ((metadata as? FirMetadataSource.Function)?.fir as? FirContractDescriptionOwner)?.let { return it }
    val property = (this as? IrSimpleFunction)?.correspondingPropertySymbol?.owner ?: return null
    val read = (property.metadata as? FirMetadataSource.Property)?.fir ?: return null
    return if (this == property.getter) read.getter else read.setter
}

// ---------------------------------------------------------------- a line that only looks like a clause

/** The names by which a reader knows a clause of a contract, and `old` inside of one, each with the function of korrekt that it is. */
private val clauseWords: Map<String, String> = (clauseNames + OLD).associateBy { it.substringAfterLast('.') }

/**
 * Refuses a call in a core file that is named like a clause of a contract and is not korrekt's.
 *
 * `ensures { r -> r == 5 }` is a claim only if `ensures` is korrekt's. With a function `ensures` of the program, which an import
 * brings in without a word, the line claims nothing: a function that returns 6 under it was proved, rightly by the letter, and
 * whoever reads the code takes it for a proof of `r == 5`. So a function, a class and a function value with one of these names is not
 * called in a core file, and no import gives one of these names to something else. They stay possible as names of plain values.
 * `old` is a word of a clause only, so a function value `old` can be called in code.
 *
 * This is about a mistake, not about somebody who wants to deceive: there are other ways to write a line that reads as a clause.
 */
fun clausesAreKorrekts(core: Core, run: Run) {
    fun text(word: String) = "outside the strict core: '$word' here is not korrekt's ('${clauseWords.getValue(word)}'), so this line claims nothing. Give what is called here another name"
    for (file in core.files) {
        for (import in (file.metadata as? FirMetadataSource.File)?.fir?.imports.orEmpty()) {
            val word = import.aliasName?.asString()?.takeIf { it in clauseWords } ?: continue
            val at = import.source?.startOffset ?: 0
            if (import.importedFqName?.asString() != clauseWords[word]) run.error(file.path, file.fileEntry.getLineNumber(at) + 1, file.fileEntry.getColumnNumber(at) + 1, text(word))
        }
        // Without those that the compiler wrote itself, such as the constructor in the `copy` of a data class.
        val calls = elements(file).filterIsInstance<IrFunctionAccessExpression>().filter { it.startOffset >= 0 }
        val clauses = calls.filter { it is IrCall && it.fq() in clauseNames }.map { it.startOffset..it.endOffset }
        for (call in calls) {
            if (call is IrCall && call.isInvoke()) {
                var value = call.arguments.firstOrNull()
                while (value is IrTypeOperatorCall) value = value.argument
                val name = when (value) { is IrValueAccessExpression -> value.symbol.owner.name; is IrCall -> value.symbol.owner.correspondingPropertySymbol?.owner?.name; else -> null }?.asString()
                if (name in clauseWords && (name != "old" || clauses.any { call.startOffset in it })) run.error(file, call, text(name!!))
            } else {
                val name = (if (call is IrConstructorCall) call.symbol.owner.parentAsClass.name else call.symbol.owner.name).asString()
                if (name in clauseWords && (call as? IrCall)?.fq() != clauseWords[name]) run.error(file, call, text(name))
            }
        }
    }
}

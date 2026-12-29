package korrekt.plugin

import org.jetbrains.kotlin.backend.common.extensions.IrGenerationExtension
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageLocation
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSeverity
import org.jetbrains.kotlin.cli.common.messages.MessageCollector
import org.jetbrains.kotlin.compiler.plugin.AbstractCliOption
import org.jetbrains.kotlin.compiler.plugin.CliOption
import org.jetbrains.kotlin.compiler.plugin.CommandLineProcessor
import org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar
import org.jetbrains.kotlin.config.CommonConfigurationKeys
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.config.CompilerConfigurationKey
import org.jetbrains.kotlin.fir.extensions.FirExtensionRegistrarAdapter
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
import org.jetbrains.kotlin.ir.visitors.transformChildrenVoid
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.name.Name
import org.jetbrains.kotlin.ir.util.dump
import org.jetbrains.kotlin.ir.visitors.IrVisitorVoid
import org.jetbrains.kotlin.ir.visitors.acceptChildrenVoid
import java.io.File

const val PLUGIN_ID = "dev.korrekt"
private val OPTIONS = CompilerConfigurationKey<Map<String, String>>("korrekt options")

class KorrektCommandLineProcessor : CommandLineProcessor {
    override val pluginId = PLUGIN_ID
    override val pluginOptions = listOf(
        CliOption("lean", "<dir>", "Lean installation (the directory that contains bin/lean)"),
        CliOption("work", "<dir>", "directory for the generated Lean files"),
        CliOption("cache", "<dir>", "directory for the compiled Lean runtime and for finished proofs"),
        CliOption("package", "<a.b>", "a package to verify, with its subpackages; default: the whole module", required = false, allowMultipleOccurrences = true),
        CliOption("report", "<file>", "where to write how each function was proved", required = false),
        CliOption("boundary", "total|open", "total: code outside of the core cannot break what was proved: public functions have no preconditions, and other code of this module keeps mutable objects to one thread", required = false),
        CliOption("check", "core|users", "users: there is no core in this module, only code that uses one", required = false),
        CliOption("verify", "true|false", "false: translate and erase contracts without proving them", required = false),
        CliOption("timeout", "seconds", "how long the automatic proofs may take, 300 by default", required = false),
        CliOption("reuse", "true|false", "false: prove again even if exactly these claims were proved before", required = false),
        CliOption("dump", "<file>", "write the compiler's IR to a file", required = false),
    )

    override fun processOption(option: AbstractCliOption, value: String, configuration: CompilerConfiguration) {
        val old = configuration.get(OPTIONS) ?: emptyMap()
        val all = if (option.optionName == "package" && "package" in old) old.getValue("package") + "," + value else value
        configuration.put(OPTIONS, old + (option.optionName to all))
    }
}

class KorrektRegistrar : CompilerPluginRegistrar() {
    override val pluginId = PLUGIN_ID
    override val supportsK2 = true
    override fun ExtensionStorage.registerExtensions(configuration: CompilerConfiguration) {
        val options = configuration.get(OPTIONS) ?: return
        val messages = configuration.get(CommonConfigurationKeys.MESSAGE_COLLECTOR_KEY) ?: MessageCollector.NONE
        val markers = Markers()
        FirExtensionRegistrarAdapter.registerExtension(MarkerRegistrar(markers))
        IrGenerationExtension.registerExtension(KorrektExtension(Options(options), Reporter(messages), markers))
    }
}

class Options(private val o: Map<String, String>) {
    val lean = File(o.getValue("lean")).absoluteFile
    val work = File(o.getValue("work")).absoluteFile
    val cache = File(o.getValue("cache")).absoluteFile
    val packages = o["package"].orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }
    val report = o["report"]?.let { File(it).absoluteFile }
    val totalBoundary = o["boundary"] == "total"
    val verify = o["verify"] != "false"
    val onlyUsers = o["check"] == "users"
    val reuse = o["reuse"] != "false"
    val timeout = o["timeout"]?.toLong() ?: 300
    val dump = o["dump"]?.let { File(it) }
}

class Reporter(private val messages: MessageCollector) {
    fun info(text: String) = messages.report(CompilerMessageSeverity.LOGGING, "[korrekt] $text")
    fun warn(text: String) = messages.report(CompilerMessageSeverity.WARNING, "[korrekt] $text")
    fun error(text: String) = messages.report(CompilerMessageSeverity.ERROR, "[korrekt] $text")
    fun error(path: String, line: Int, column: Int, text: String) {
        val source = runCatching { File(path).useLines { it.elementAtOrNull(line - 1) } }.getOrNull()
        messages.report(CompilerMessageSeverity.ERROR, "[korrekt] $text", CompilerMessageLocation.create(path, line, column, source))
    }
    fun error(file: IrFile, element: IrElement?, text: String) {
        val offset = (element ?: file).startOffset.coerceAtLeast(0)
        error(file.path, file.fileEntry.getLineNumber(offset) + 1, file.fileEntry.getColumnNumber(offset) + 1, text)
    }
}

class KorrektExtension(private val options: Options, private val reporter: Reporter, private val markers: Markers) : IrGenerationExtension {
    override fun generate(moduleFragment: IrModuleFragment, pluginContext: IrPluginContext) {
        options.dump?.writeText(moduleFragment.dump())
        options.report?.apply { parentFile.mkdirs(); writeText("") }
        if (options.onlyUsers) { if (checkThreads(Facts(null), moduleFragment.files, emptyList())) options.report?.writeText("nothing to verify, one thread at a time uses the objects of the core\n"); return }
        val files = moduleFragment.files.filter { it.isVerified() }.sortedBy { it.path } // same order, same Lean text for every target
        for (p in options.packages) if (files.none { it.isIn(p) }) return reporter.error("package $p, configured for verification, has no source files in this compilation")
        if (files.isEmpty()) return

        val claims = Translation(files, moduleFragment.files - files.toSet(), options, reporter, markers, pluginContext).run() ?: return
        val facts = Facts(claims.core)
        if (!checkThreads(facts, moduleFragment.files, files)) return
        val report = if (options.verify) Verifier(claims, files, options, reporter).run() ?: return else {
            options.work.apply { mkdirs() }.resolve("Gen.lean").writeText(claims.definitions)
            "NOT VERIFIED: verification is switched off (${claims.contracts.size} functions)".also { reporter.warn(it) }
        }
        options.report?.writeText(report + "\n")
        reporter.info(report)
        // Reached only when nothing was reported as an error; an error stops the compiler before it writes any class file.
        files.forEach { it.accept(Eraser, null) }
        Promises(pluginContext).let { p -> files.forEach { it.transformChildrenVoid(p) } }
        facts.export(pluginContext)
    }

    /** The part that concerns all code: what goes to other threads, and what users of the core do with its mutable objects. */
    private fun checkThreads(facts: Facts, all: List<IrFile>, core: List<IrFile>): Boolean {
        val reported = HashSet<Pair<IrFile, Int>>()
        fun wrong(f: IrFile, e: IrElement, text: String) { if (reported.add(f to e.startOffset)) reporter.error(f, e, "not safe with several threads: $text") }
        PortableCheck(facts, all, core.toSet(), ::wrong).run()
        if (options.onlyUsers || options.totalBoundary) OutsideCheck(facts, all - core.toSet(), all.toSet(), ::wrong).run()
        return reported.isEmpty()
    }

    private fun IrFile.isIn(p: String) = packageFqName.asString().let { it == p || it.startsWith("$p.") }
    private fun IrFile.isVerified() = options.packages.isEmpty() || options.packages.any { isIn(it) }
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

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
import org.jetbrains.kotlin.ir.declarations.IrFile
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.declarations.path
import org.jetbrains.kotlin.ir.expressions.IrBlockBody
import org.jetbrains.kotlin.ir.expressions.IrContainerExpression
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
        CliOption("boundary", "total|open", "total: public functions must not have preconditions", required = false),
        CliOption("verify", "true|false", "false: translate and erase contracts without proving them", required = false),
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
    val reuse = o["reuse"] != "false"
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
        val files = moduleFragment.files.filter { it.isVerified() }.sortedBy { it.path } // same order, same Lean text for every target
        options.report?.apply { parentFile.mkdirs(); writeText("") }
        for (p in options.packages) if (files.none { it.isIn(p) }) return reporter.error("package $p, configured for verification, has no source files in this compilation")
        if (files.isEmpty()) return

        val claims = Translation(files, moduleFragment.files - files.toSet(), options, reporter, markers).run() ?: return
        val report = if (options.verify) Verifier(claims, files, options, reporter).run() ?: return else {
            options.work.apply { mkdirs() }.resolve("Gen.lean").writeText(claims.definitions)
            "NOT VERIFIED: verification is switched off (${claims.contracts.size} functions)".also { reporter.warn(it) }
        }
        options.report?.writeText(report + "\n")
        reporter.info(report)
        // Reached only when nothing was reported as an error; an error stops the compiler before it writes any class file.
        files.forEach { it.accept(Eraser, null) }
    }

    private fun IrFile.isIn(p: String) = packageFqName.asString().let { it == p || it.startsWith("$p.") }
    private fun IrFile.isVerified() = options.packages.isEmpty() || options.packages.any { isIn(it) }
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

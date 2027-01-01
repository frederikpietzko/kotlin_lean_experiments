package korrekt.plugin

import korrekt.frontend.MODULE
import korrekt.frontend.MarkerRegistrar
import korrekt.frontend.Markers
import korrekt.frontend.Module
import korrekt.pipeline.Message
import korrekt.pipeline.Messages
import korrekt.pipeline.Misconfigured
import korrekt.pipeline.Settings
import korrekt.pipeline.Severity
import org.jetbrains.kotlin.backend.common.extensions.IrGenerationExtension
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageLocation
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSeverity
import org.jetbrains.kotlin.cli.common.messages.MessageCollector
import org.jetbrains.kotlin.compiler.plugin.AbstractCliOption
import org.jetbrains.kotlin.compiler.plugin.CliOption
import org.jetbrains.kotlin.compiler.plugin.CliOptionProcessingException
import org.jetbrains.kotlin.compiler.plugin.CommandLineProcessor
import org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar
import org.jetbrains.kotlin.config.CommonConfigurationKeys
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.config.CompilerConfigurationKey
import org.jetbrains.kotlin.fir.extensions.FirExtensionRegistrarAdapter
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.util.dump
import java.io.File

/*
 * The entry point of the compiler plugin. It only reads the options and hands the program to the pipeline: what happens to it is in
 * Standard.kt, and every step of it is in a module of its own.
 */

const val PLUGIN_ID = "dev.korrekt"
private val OPTIONS = CompilerConfigurationKey<Map<String, String>>("korrekt options")

class KorrektCommandLineProcessor : CommandLineProcessor {
    override val pluginId = PLUGIN_ID
    override val pluginOptions = listOf(
        CliOption("lean", "<dir>", "Lean installation (the directory that contains bin/lean), for the checker 'lean'; default: the checker fetches Lean itself", required = false),
        CliOption("viper", "<dir>", "Viper tools (the directory that contains backends/viperserver.jar and z3/bin/z3), for the checker 'viper'; default: the checker fetches them itself", required = false),
        CliOption("tools", "<dir>", "directory for the tools that checkers fetch themselves, such as Lean, shared by all compilations on this machine; default: .korrekt in the home directory", required = false),
        CliOption("download", "true|false", "false: a checker does not fetch a tool that is missing, and says so instead", required = false),
        CliOption("work", "<dir>", "directory for what translators and checkers write, such as the generated Lean files"),
        CliOption("cache", "<dir>", "directory for what other compilations can use again, such as the compiled Lean runtime and finished proofs"),
        CliOption("package", "<a.b>", "a package to verify, with its subpackages; default: the whole module", required = false, allowMultipleOccurrences = true),
        CliOption("report", "<file>", "where to write how each function was proved", required = false),
        CliOption("boundary", "total|open", "total: code outside of the core cannot break what was proved: public functions have no preconditions, and other code of this module keeps mutable objects to one thread", required = false),
        CliOption("check", "core|users", "users: there is no core in this module, only code that uses one", required = false),
        CliOption("verify", "true|false", "false: translate and erase contracts without proving them", required = false),
        CliOption("timeout", "seconds", "how long the automatic proofs may take, 300 by default", required = false),
        CliOption("reuse", "true|false", "false: prove again even if exactly these claims were proved before", required = false),
        CliOption("dump", "<file>", "write the compiler's IR to a file", required = false),
        CliOption("translator", "<name>", "who writes the claims about the core for a checker; default: lean", required = false, allowMultipleOccurrences = true),
        CliOption("checker", "<name>", "who decides the claims; default: the checker that reads what the translator writes", required = false, allowMultipleOccurrences = true),
        CliOption("set", "<key>=<value>", "a setting that only one translator, checker or check knows", required = false, allowMultipleOccurrences = true),
        CliOption("parallel", "true|false", "false: what could run at the same time runs one after the other", required = false),
        CliOption("trace", "<file>", "write the steps of the build and how long each one took to a file", required = false),
    )

    /** The compiler cuts the value of an option at each comma. So what is a list is given several times, and arrives here one by one. */
    override fun processOption(option: AbstractCliOption, value: String, configuration: CompilerConfiguration) {
        val old = configuration.get(OPTIONS) ?: emptyMap()
        if (option.optionName == "set") {
            val key = value.substringBefore('=')
            if ('=' !in value || pluginOptions.any { it.optionName == key }) throw CliOptionProcessingException("korrekt: 'set' needs <key>=<value> with a key that is no option of the plugin itself, not '$value'")
            // The keys that were given, under the name of the option itself, which no key can have: the settings do not say which keys they
            // have, and so an implementation can see a key of its own that it does not know (`set=viper.limt=30`).
            return configuration.put(OPTIONS, old + (key to value.substringAfter('=')) + ("set" to (old["set"]?.let { "$it,$key" } ?: key)))
        }
        val all = if (option.allowMultipleOccurrences && option.optionName in old) old.getValue(option.optionName) + "," + value else value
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
        IrGenerationExtension.registerExtension(KorrektExtension(Settings(options), Reporter(messages), markers))
    }
}

/** Hands the messages of the build to the compiler. */
class Reporter(private val messages: MessageCollector) : Messages {
    override fun report(message: Message) {
        val text = "[korrekt] ${message.text}"; val path = message.path
        when (message.severity) {
            Severity.INFO -> messages.report(CompilerMessageSeverity.LOGGING, text)
            Severity.WARNING -> messages.report(CompilerMessageSeverity.WARNING, text)
            Severity.ERROR -> if (path == null) messages.report(CompilerMessageSeverity.ERROR, text) else {
                val source = runCatching { File(path).useLines { it.elementAtOrNull(message.line - 1) } }.getOrNull()
                messages.report(CompilerMessageSeverity.ERROR, text, CompilerMessageLocation.create(path, message.line, message.column, source))
            }
        }
    }
}

class KorrektExtension(private val settings: Settings, private val reporter: Reporter, private val markers: Markers) : IrGenerationExtension {
    override fun generate(moduleFragment: IrModuleFragment, pluginContext: IrPluginContext) {
        settings.dump?.writeText(moduleFragment.dump())
        settings.report?.apply { parentFile.mkdirs(); writeText("") }
        try {
            val pipeline = standardPipeline(settings, Parts.on(KorrektExtension::class.java.classLoader))
            // An error stops the compiler before it writes any class file, so the last stages change code only if everything is proved.
            pipeline.run(settings, reporter) { it[MODULE] = Module(moduleFragment.files, pluginContext, markers) }
        } catch (e: Misconfigured) {
            reporter.report(Message(Severity.ERROR, e.message!!))
        }
    }
}

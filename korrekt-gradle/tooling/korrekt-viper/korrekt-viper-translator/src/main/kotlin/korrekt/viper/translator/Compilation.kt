package korrekt.viper.translator

import org.jetbrains.kotlin.cli.common.CLIConfigurationKeys
import org.jetbrains.kotlin.cli.jvm.config.JavaSourceRoot
import org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.config.JVMConfigurationKeys
import org.jetbrains.kotlin.fir.FirSession
import org.jetbrains.kotlin.fir.extensions.FirExtensionRegistrar
import org.jetbrains.kotlin.fir.extensions.FirExtensionRegistrarAdapter
import org.jetbrains.kotlin.fir.extensions.FirExtensionSessionComponent
import java.io.File
import java.nio.file.FileVisitOption
import java.nio.file.Files

/*
 * What the compiler was told besides the Kotlin files of the module: its Java files, and its options. No tree has them, and a
 * translation hears of the compilation only through the tree and the options of korrekt. So this module asks at the one place
 * where a plugin gets the options of the compiler, and leaves them with the compiler's session, where the guards of Library.kt
 * find them through any file of the module. (With the options of the compiler in `korrekt.frontend.Module`
 * this file would not be needed.)
 */

/** Found by the compiler on the class path of the plugin, next to the registrar of korrekt itself. It changes nothing in the program. */
class CompilationRegistrar : CompilerPluginRegistrar() {
    override val pluginId = "dev.korrekt.viper.compilation"
    override val supportsK2 = true
    override fun ExtensionStorage.registerExtensions(configuration: CompilerConfiguration) {
        FirExtensionRegistrarAdapter.registerExtension(object : FirExtensionRegistrar() {
            override fun ExtensionRegistrarContext.configurePlugin() { +{ session: FirSession -> Compilation(session, configuration) } }
        })
    }
}

class Compilation(session: FirSession, private val configuration: CompilerConfiguration) : FirExtensionSessionComponent(session) {
    /**
     * Every Java file that the compiler was given, alone or in a directory, in a fixed order. Null if a directory cannot be read to
     * its end, for example because a link in it leads back into it: then nobody knows the files.
     */
    fun javaFiles(): List<File>? = runCatching {
        configuration.getList(CLIConfigurationKeys.CONTENT_ROOTS).filterIsInstance<JavaSourceRoot>().flatMap { root ->
            if (!root.file.isDirectory) listOf(root.file).filter { it.extension == "java" }
            else Files.walk(root.file.toPath(), FileVisitOption.FOLLOW_LINKS).use { all -> all.filter { Files.isRegularFile(it) && it.fileName.toString().endsWith(".java") }.map { it.toFile() }.toList() }
        }.distinctBy { it.absoluteFile.normalize() }.sortedBy { it.path }
    }.getOrNull()

    /** False with `-Xno-param-assertions`: a compiled function then does not look whether a parameter is null where its type has no null. */
    val checksParameters: Boolean get() = !configuration.getBoolean(JVMConfigurationKeys.DISABLE_PARAM_ASSERTIONS)
}

val FirSession.compilation: Compilation? by FirSession.nullableSessionComponentAccessor()

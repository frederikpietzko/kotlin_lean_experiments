package korrekt.frontend

import korrekt.pipeline.Key
import korrekt.pipeline.Run
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.declarations.IrConstructor
import org.jetbrains.kotlin.ir.declarations.IrFile
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.path
import org.jetbrains.kotlin.ir.util.parentAsClass

/*
 * What the steps that read the program hand to each other, in the order in which it comes into being:
 * MODULE (from the compiler) -> CORE (select) -> LOWERED (lower) -> FLOWS (ownership) -> PROGRAM (plan) -> the problems of the translators.
 */

/** What the compiler hands to the plugin: all files of the module that is being compiled, the compiler's tools, and the markers found in the source. */
class Module(val files: List<IrFile>, val context: IrPluginContext, val markers: Markers)

val MODULE = Key<Module>("module")
/** The verified files and their declarations. It is there only if the module has a core. */
val CORE = Key<Core>("core")
val LOWERED = Key<Lowered>("lowered core")
/** For every function of the core, who owns which object in it. */
val FLOWS = Key<Map<IrFunction, Flow>>("ownership")
val PROGRAM = Key<Program>("program")

/** The files of the module that are not verified. */
fun Module.outside(core: Core): List<IrFile> = files - core.files.toSet()

/** An error at [element], or at the start of [file]. */
fun Run.error(file: IrFile, element: IrElement?, text: String) {
    val offset = (element ?: file).startOffset.coerceAtLeast(0)
    error(file.path, file.fileEntry.getLineNumber(offset) + 1, file.fileEntry.getColumnNumber(offset) + 1, text)
}

/**
 * Runs [body]. What it finds outside of the strict subset, with [fail], becomes an error in the file [f], and the result is null.
 * Everything that reads the core works like this: nothing is approximated, and one build shows all there is to fix.
 */
fun <T> Run.guard(core: Core, f: IrFile, of: IrFunction? = null, body: () -> T): T? =
    try { body() } catch (u: Unsupported) {
        // An inline function is checked where it is used, and may be wrong only there.
        val from = core.origin[u.element]; val user = if (from == null || of == null) "" else " (as it is used by ${if (of is IrConstructor) of.parentAsClass.name else of.name})"
        error(from ?: f, u.element, "outside the strict core: ${u.message}$user"); null
    }
/** The same for the code of the function [of]. */
fun <T> Run.guard(core: Core, of: IrFunction, body: () -> T): T? = guard(core, core.fileOf(of), of, body)

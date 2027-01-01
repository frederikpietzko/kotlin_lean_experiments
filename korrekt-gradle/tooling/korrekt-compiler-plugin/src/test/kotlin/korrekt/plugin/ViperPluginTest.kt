package korrekt.plugin

/**
 * The tests of PluginTest with the Viper backend: both backends say the same about a program, at the same places and about the same
 * functions. Where they do not, PluginTest says why: a proof that somebody wrote in Lean is not read, there is no counterexample, and
 * a module with a Java file has no total boundary.
 */
class ViperPluginTest : PluginTest() {
    override val backend = listOfNotNull("translator=viper", System.getenv("VIPER_HOME")?.takeIf { it.isNotEmpty() }?.let { "viper=$it" })
}

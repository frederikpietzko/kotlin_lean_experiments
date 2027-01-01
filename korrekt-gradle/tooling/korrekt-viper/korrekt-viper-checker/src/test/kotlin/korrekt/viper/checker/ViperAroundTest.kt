package korrekt.viper.checker

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * What is around a run of the Viper checker and can be wrong before Silicon starts: the lock of the work
 * directory, and settings that nobody knows. Both were silent or ended the build with an exception of Java.
 */
class ViperAroundTest {
    @TempDir lateinit var dir: File

    private val one = $$$"""
        method sanity$() {
          assert false   // sanity
        }
        method one$$proof() returns (r: Int)
        {
          r := 1
          var c$1: Bool
          if (c$1) { assert r == 1   // Core.kt:7:15 ensures of one
            inhale false }
        }
    """

    @Test fun `a work directory next to which no lock can be made is an error of the build`() {
        // The lock is a file next to the work directory. In a directory that cannot be written, Java ends with FileNotFoundException.
        val closed = File(dir, "closed").apply { mkdirs() }
        assumeTrue(closed.setWritable(false) && !runCatching { File(closed, "probe").createNewFile() }.getOrDefault(false), "this user writes into every directory")
        try {
            val c = check(closed, problem(one))
            assertFalse(c.proved); assertEquals("", c.report); assertEquals(1, c.errors.size, "${c.texts}")
            val lock = File(closed.canonicalFile, "work.lock").path
            assertTrue(c.texts[0].startsWith("the Viper checker cannot create or open its lock file $lock ("), c.texts[0])
            assertTrue(c.texts[0].endsWith("). It keeps the file next to its work directory, so that two builds never use that directory at the same time; without it nothing is checked. " +
                "Make the directory ${closed.canonicalFile.path} writable, or give the build another work directory"), c.texts[0])
            // Nothing was written, and nothing was run.
            assertFalse(File(closed, "work").exists())
        } finally { closed.setWritable(true) }
        // The same problem where the lock can be made.
        val c = check(dir, problem(one)); assertEquals(emptyList<String>(), c.texts); assertTrue(c.proved)
    }

    @Test fun `a setting of the Viper backend that nobody knows is an error`() {
        val all = "viper.limit, viper.check, viper.verifiers, viper.solver, viper.jvm, viper.def.limit, viper.chain, viper.smoke, viper.selfcheck"
        // The compiler plugin lists the keys that a build gave with `set` under the name `set`. `viper.limt` was taken without a word.
        val c = check(dir, problem(one), "set" to "viper.limt", "viper.limt" to "30")
        assertFalse(c.proved); assertEquals(listOf("the setting viper.limt is not known to the Viper backend, so nothing is checked with it. Its settings are: $all"), c.texts)
        val two = check(dir, problem(one), "set" to "viper.limt,other.key,viper.limit,viper.Smoke", "viper.limit" to "30")
        assertEquals(listOf("the settings viper.limt, viper.Smoke are not known to the Viper backend, so nothing is checked with them. Its settings are: $all"), two.texts)
        // Every setting that the backend has, and one of somebody else.
        val known = check(dir, problem(one), "set" to "viper.limit,viper.check,viper.verifiers,viper.solver,viper.jvm,viper.def.limit,viper.chain,viper.smoke,viper.selfcheck,other.key", "viper.limit" to "30",
            "viper.check" to "100", "viper.verifiers" to "1", "viper.solver" to "smt.arith.solver=6", "viper.jvm" to "", "viper.def.limit" to "10000", "viper.chain" to "true", "viper.smoke" to "false", "viper.selfcheck" to "false")
        assertEquals(emptyList<String>(), known.texts); assertTrue(known.proved)
        // A key is meant for this backend in any case of its letters, and with or without the dot. `Viper.smoke=true` was taken without a word.
        val capital = check(dir, problem(one), "set" to "Viper.smoke,VIPERlimit,vipers", "Viper.smoke" to "true", "VIPERlimit" to "3", "vipers" to "1")
        assertEquals(listOf("the settings Viper.smoke, VIPERlimit, vipers are not known to the Viper backend, so nothing is checked with them. Its settings are: $all"), capital.texts)
        // The list of the keys has a key without the space around it; the settings have it as it was given, and nobody reads it there.
        val space = check(dir, problem(one), "set" to " viper.limit", " viper.limit" to "30")
        assertEquals(listOf("the setting viper.limit is given with space around its name, so nobody reads it and nothing is checked with it. Write it as 'set=viper.limit=<value>'"), space.texts)
    }
}

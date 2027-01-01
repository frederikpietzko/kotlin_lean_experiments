package korrekt.viper.checker

import korrekt.pipeline.Archive
import korrekt.viper.VIPER_VERSION
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.FileSystems
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Where the checker takes Silicon and Z3 from, and what it makes of a Silicon that does not behave. For the second part there is a
 * directory that looks like the Viper tools: its Z3 only says a version, and its Silicon writes the text that a test gives it. What the
 * checker makes of two attempts is in [ViperAttemptsTest].
 */
class ViperToolsTest {
    @TempDir lateinit var dir: File

    private val a = "a\$\$proof"; private val b = "b\$\$proof"; private val c = "c\$\$proof"
    private val asked = problem($$$"""
        method sanity$() {
          assert false   // sanity
        }
        method a$$proof(x: Int)
          requires x > 4
        {
          assert x > 1   // Core.kt:5:5 ensures of a
        }
        method b$$proof(x: Int)
          requires x > 4
        {
          assert x > 2   // Core.kt:15:5 ensures of b
          assert x > 3   // Core.kt:16:5 overflow
        }
        method c$$proof(x: Int)
          requires x > 4
        {
          assert x > 4   // Core.kt:25:5 ensures of c
        }
    """)
    private val gen get() = File(dir, "work/Gen.vpr")
    private val advice = "Unpack the Viper tools of the release v.26.08 (ViperToolsLinux.zip, ViperToolsMac.zip, ViperToolsMacARM.zip or ViperToolsWin.zip from " +
        "https://github.com/viperproject/viper-ide/releases/tag/v.26.08-release), or put backends/viperserver.jar of that release and Z3 4.16.0 as z3/bin/z3 into a directory, " +
        "and say where it is: with VIPER_HOME or the Gradle property korrekt.viperHome, or with the option 'viper' of the compiler plugin"

    // ---------------------------------------------------------------- tools that only look like the real ones

    private fun tools(name: String, z3: String? = "Z3 version 4.16.0 - 64 bit", silicon: Boolean = true) = fakeTools(dir, name, z3, silicon)
    private val fake by lazy { tools("fake") }

    private val banner = Said.banner
    private fun failed(method: String, vararg errors: Pair<Int, String>) = Said.failed(method, *errors)
    private fun ok(method: String) = Said.ok(method)
    private fun list(vararg errors: Pair<Int, String>) = Said.list(*errors)
    private val sanity = failed("sanity\$", 2 to "false")
    private val success = Said.success

    /** The checker with a Silicon that writes [said] and ends with [exit], or does not end. */
    private fun with(said: String, exit: Int = 1, stays: Boolean = false, vararg settings: Pair<String, String?>): Checked =
        played(dir, fake, asked, listOf(Played(said, exit, stays)), *settings)
    private fun internal(c: Checked, vararg errors: String) { assertEquals(errors.map { "$gen:$it" }, c.heads.map { it.replace(" internal error: the generated Viper does not check:", "") }); assertFalse(c.proved) }
    /** The errors of a run in which Silicon gave no verdict: they do not say that the generated Viper is wrong. */
    private fun none(c: Checked, vararg errors: String) { assertEquals(errors.map { "$gen:$it" }, c.heads.map { it.replace(" internal error: Silicon gave no verdict, so nothing is proved (what it wrote is in silicon.txt):", "") }); assertFalse(c.proved) }

    @Test fun `accepts what Silicon writes about a program in order`() {
        val fine = with(banner + sanity + ok(a) + ok(b) + ok(c) + list(2 to "false"))
        assertEquals(emptyList<String>(), fine.texts); assertTrue(fine.report.startsWith("3 functions proved (3 automatically, 0 by hand) in "), fine.report)
        // Failed checks: Silicon names one once for each path in what it says about a method, and once in its list.
        with(banner + sanity + ok(a) + failed(b, 13 to "x > 3", 12 to "x > 2", 13 to "x > 3") + ok(c) + list(2 to "false", 12 to "x > 2", 13 to "x > 3")).let {
            assertEquals(listOf("$CORE:15:5 cannot prove in b: ensures of b", "$CORE:16:5 cannot prove in b: overflow"), it.heads)
        }
    }

    /** Silicon writes how long it took in three forms. Which one, depends on the time only, so none of them is strange. */
    @Test fun `reads the result of a run of any length`() {
        for (time in listOf("0.98s", "02m:32s", "1h:02m:32s")) {
            val failures = with(banner + sanity + ok(a) + failed(b, 13 to "x > 3") + ok(c) + Said.list(2 to "false", 13 to "x > 3", time = time))
            assertEquals(listOf("$CORE:16:5 cannot prove in b: overflow"), failures.heads, time)
            val fine = with(banner + sanity + ok(a) + ok(b) + ok(c) + Said.list(2 to "false", time = time))
            assertEquals(emptyList<String>(), fine.texts, time); assertTrue(fine.proved, time)
        }
        // A result line that Silicon never writes is not taken for one, and then there is no result.
        none(with(banner + sanity + ok(a) + ok(b) + ok(c) + Said.list(2 to "false", time = "2 min")), "1:1 it wrote something that is no result: Silicon found 1 error in 2 min:")
    }

    @Test fun `does not believe a Silicon that contradicts itself`() {
        // No result for a function, or two.
        internal(with(banner + sanity + ok(a) + ok(c) + list(2 to "false")), "9:1 Silicon has no result for the method $b of bank.core.b")
        internal(with(banner + sanity + ok(a) + ok(a) + ok(b) + ok(c) + list(2 to "false")), "4:1 Silicon has 2 results for the method $a of bank.core.a")
        // An error of a method that is not in the list of all errors, and the other way round.
        internal(with(banner + sanity + ok(a) + failed(b, 13 to "x > 3") + ok(c) + list(2 to "false")), "9:1 Silicon reports errors in the lines [13] of the method $b, and its list of all errors has the lines [] of it")
        internal(with(banner + sanity + ok(a) + ok(b) + ok(c) + list(2 to "false", 13 to "x > 3")), "9:1 Silicon reports errors in the lines [] of the method $b, and its list of all errors has the lines [13] of it")
        // An error of a method in the lines of another one.
        internal(with(banner + sanity + ok(a) + failed(b, 18 to "x > 4") + ok(c) + list(2 to "false", 18 to "x > 4")),
            "18:10 in the method $b of bank.core.b: Assert might fail. Assertion x > 4 might not hold.", "15:1 Silicon reports errors in the lines [] of the method $c, and its list of all errors has the lines [18] of it")
        // An error that only the list has, or only what Silicon says about a member, outside of the methods of the functions.
        internal(with(banner + ok(a) + ok(b) + ok(c) + list(2 to "false")), "1:1 Silicon reports errors in the lines [] of the members of the program, and its list of all errors has the lines [2]")
        internal(with(banner + sanity + failed("helper", 20 to "x > 9") + ok(a) + ok(b) + ok(c) + list(2 to "false")), "1:1 Silicon reports errors in the lines [2, 20] of the members of the program, and its list of all errors has the lines [2]")
        // The exit code says something else than the text.
        internal(with(banner + sanity + ok(a) + ok(b) + ok(c) + list(2 to "false"), exit = 0), "1:1 Silicon stopped with exit code 0, and reported 1 errors")
        internal(with(banner + ok("sanity\$") + ok(a) + ok(b) + ok(c) + success, exit = 1), "1:1 Silicon stopped with exit code 1, and reported 0 errors")
        // A Silicon that is content, and whose check that must fail did not: with exit code 0 it is the program that is wrong.
        with(banner + ok("sanity\$") + ok(a) + ok(b) + ok(c) + success, exit = 0).let { assertEquals(listOf("$gen:2:1 internal error: the generated Viper is inconsistent (it proves false)"), it.heads) }
        with(banner + ok("sanity\$") + ok(a) + failed(b, 13 to "x > 3") + ok(c) + list(13 to "x > 3")).let { assertEquals(listOf("$gen:2:1 internal error: the generated Viper is inconsistent (it proves false)"), it.heads) }
    }

    @Test fun `a Silicon that breaks down is an internal error`() {
        // It ends without a result.
        none(with(banner + sanity + ok(a), exit = 3), "1:1 it stopped with exit code 3 and without a result")
        // An exception: what it wrote about it is reported, the short form first.
        val trace = "18:12:07.570 [ForkJoinPool-1-worker-1] ERROR viper.silicon.verifier.DefaultMainVerifier-00 - An exception was thrown while verifying method `sanity\$`.\n" +
            "Verification aborted exceptionally: java.util.concurrent.ExecutionException: viper.silicon.reporting.ProverInteractionFailed: Unexpected output of prover.\n" +
            "\tat java.base/java.util.concurrent.FutureTask.report(FutureTask.java:124)\n"
        val broken = with(banner + trace + "Silicon found 1 error in 1.79s:\n  [0] Interaction with prover (instance 01) failed: Unexpected output of prover.\n")
        none(broken, "1:1 its prover gave it no answer that it could use: Interaction with prover (instance 01) failed: Unexpected output of prover.", "1:1 it wrote something that is no result: " + trace.lines().first())
        assertEquals("internal error: Silicon gave no verdict, so nothing is proved (what it wrote is in silicon.txt): it wrote something that is no result: " + trace.trim(), broken.texts[1])
        // A JVM that does not start.
        val none = with("", 0, false, "viper.jvm" to "-XX:+NoSuchOption")
        assertEquals(1, none.errors.size); assertTrue(none.texts[0].startsWith("Silicon did not run (exit code 1): Unrecognized VM option 'NoSuchOption'"), none.texts[0])
        with("", exit = 0).let { assertEquals(listOf("Silicon did not run (exit code 0): it wrote nothing"), it.texts) }
    }

    @Test fun `another Silicon or another Z3 than the ones of the release is not used`() {
        with("Silicon 1.2 (other)\n" + sanity + ok(a) + ok(b) + ok(c) + list(2 to "false")).let {
            assertEquals(listOf("korrekt needs the Silicon of Viper $VIPER_VERSION, which is 'Silicon 1.1-SNAPSHOT (6b540aa4@(detached))', but $fake has: Silicon 1.2 (other)"), it.texts)
        }
        val old = tools("old", z3 = "Z3 version 4.8.7 - 64 bit")
        assertEquals(listOf("korrekt needs Z3 4.16.0, but $old has: Z3 version 4.8.7 - 64 bit"), check(dir, asked, "viper" to old.path).texts)
        val longer = tools("longer", z3 = "Z3 version 4.16.01 - 64 bit")
        assertEquals(listOf("korrekt needs Z3 4.16.0, but $longer has: Z3 version 4.16.01 - 64 bit"), check(dir, asked, "viper" to longer.path).texts)
    }

    @Test fun `reads what a stopped Silicon wrote before`() {
        val unfinished = "the proof was not finished after 2 s, so nobody knows if it is right; split the function, or make its contract shorter"
        fun stopped(said: String) = with(said, stays = true, settings = arrayOf("timeout" to "2")).also { assertFalse(it.proved) }
        // One function is proved, one has a failed check that Silicon names for two paths, and the message about the third one is cut off.
        val cut = failed(c, 18 to "x > 4").dropLast(40)
        assertEquals(listOf("$CORE:16:5 cannot prove in b: overflow", "$CORE:30:1 cannot prove c: $unfinished"), stopped(banner + sanity + ok(a) + failed(b, 13 to "x > 3", 13 to "x > 3") + cut).heads)
        // Nothing came at all.
        assertEquals(listOf("$CORE:10:1 cannot prove a: $unfinished", "$CORE:20:1 cannot prove b: $unfinished", "$CORE:30:1 cannot prove c: $unfinished"), stopped("").heads)
        // Everything is said, and Silicon does not end.
        assertEquals(listOf("Silicon did not come to an end within 2 s, so nothing is proved"), stopped(banner + sanity + ok(a) + ok(b) + ok(c) + list(2 to "false")).heads)
        // What a stopped Silicon wrote is read as strictly as the rest.
        none(stopped(banner + "a warning\n" + sanity + ok(a)), "1:1 it wrote something that is no result: a warning")
        internal(stopped(banner + sanity + failed(a, 12 to "x > 2")), "12:10 in the method $a of bank.core.a: Assert might fail. Assertion x > 2 might not hold.")
        assertEquals(0L, ProcessHandle.current().descendants().count())
    }

    // ---------------------------------------------------------------- where the tools come from

    @Test fun `a directory that somebody named has to be the tools`() {
        val empty = File(dir, "empty").apply { mkdirs() }
        assertEquals(listOf("no Viper tools at $empty (backends/viperserver.jar is missing)"), check(dir, asked, "viper" to empty.path).texts)
        val jar = tools("jar", z3 = null)
        assertEquals(listOf("no Viper tools at $jar (z3/bin/z3 is missing)"), check(dir, asked, "viper" to jar.path).texts)
        val locked = tools("locked").also { File(it, "z3/bin/z3").setExecutable(false) }
        assertEquals(listOf("the Viper tools at $locked cannot be used (z3/bin/z3 may not be executed)"), check(dir, asked, "viper" to locked.path).texts)
        // A directory that was named is never replaced by tools that were fetched.
        File(dir, "tools/${ViperRelease.name}").mkdirs()
        assertEquals(listOf("no Viper tools at $empty (backends/viperserver.jar is missing)"), check(dir, asked, "viper" to empty.path, "tools" to "$dir/tools").texts)
    }

    private fun sha256(file: File): String = MessageDigest.getInstance("SHA-256").let { digest ->
        file.inputStream().use { from -> val part = ByteArray(1 shl 16); while (true) { val n = from.read(part); if (n < 0) break; digest.update(part, 0, n) } }
        digest.digest().joinToString("") { "%02x".format(it) }
    }

    /** An archive with the parts of [tools] that the checker uses, with the rights of the files, as the archives of the release have them. */
    private fun archive(tools: File, name: String): File {
        val zip = File(dir, name)
        FileSystems.newFileSystem(zip.toPath(), mapOf("create" to "true", "enablePosixFileAttributes" to true, "noCompression" to true)).use { fs ->
            for (path in listOf("backends/viperserver.jar", "z3/bin/z3")) {
                val to = fs.getPath(path); Files.createDirectories(to.parent); Files.copy(File(tools, path).toPath(), to)
                Files.setPosixFilePermissions(to, PosixFilePermissions.fromString(if (path.endsWith("z3")) "rwxr-xr-x" else "rw-r--r--"))
            }
        }
        return zip
    }

    /** Nobody has to install the Viper tools. This is the whole way with the real ones, except that the archive is a file and not on GitHub. */
    @Test fun `fetches the tools that nobody named, once`() {
        assumeTrue(!System.getProperty("os.name").lowercase().startsWith("windows"), "the archive of this test has the file rights of other systems")
        val zip = archive(realTools(), "ViperTools.zip"); val tools = File(dir, "tools"); val checker = ViperChecker(Archive(zip.toURI().toString(), sha256(zip)))
        val first = check(dir, asked, "viper" to null, "tools" to tools.path, into = "first", checker = checker)
        assertEquals(emptyList<String>(), first.texts); assertTrue(first.report.startsWith("3 functions proved (3 automatically, 0 by hand) in "), first.report)
        val fetched = File(tools, ViperRelease.name)
        assertTrue(File(fetched, "backends/viperserver.jar").isFile); assertTrue(File(fetched, "z3/bin/z3").canExecute(), "Z3 cannot be executed")
        assertTrue("-cp $fetched/backends/viperserver.jar " in first.file("command.txt").readText() && " --z3Exe $fetched/z3/bin/z3 " in first.file("command.txt").readText(), first.file("command.txt").readText())
        assertEquals(listOf(ViperRelease.name, "${ViperRelease.name}.lock"), tools.list()!!.sorted(), "something of the download is left")
        // The next build finds them there, also when it could not fetch them.
        zip.delete()
        assertEquals(emptyList<String>(), check(dir, asked, "viper" to null, "tools" to tools.path, "reuse" to "false", into = "second", checker = checker).texts)
        assertEquals(emptyList<String>(), check(dir, asked, "viper" to null, "tools" to tools.path, "reuse" to "false", "download" to "false", into = "offline").texts)
    }

    @Test fun `an archive with other bytes is not unpacked`() {
        val zip = File(dir, "ViperTools.zip").apply { ZipOutputStream(outputStream()).use { for (file in listOf("backends/viperserver.jar", "z3/readme.txt")) { it.putNextEntry(ZipEntry(file)); it.write(1); it.closeEntry() } } }
        val expected = "0".repeat(64); val tools = File(dir, "tools"); val url = zip.toURI().toString()
        val c = check(dir, asked, "viper" to null, "tools" to tools.path, checker = ViperChecker(Archive(url, expected)))
        assertEquals(listOf("cannot fetch Viper 26.08 from $url to $tools: it is not the expected archive: its SHA-256 is ${sha256(zip)} and not $expected (IOException). $advice"), c.texts)
        assertEquals(listOf("${ViperRelease.name}.lock"), tools.list()!!.sorted()); assertFalse(c.proved)
        // The same archive with its own hash is unpacked, and then it is the tools that are not complete.
        val right = check(dir, asked, "viper" to null, "tools" to tools.path, checker = ViperChecker(Archive(url, sha256(zip))))
        assertEquals(listOf("no Viper tools at ${File(tools, ViperRelease.name)} (z3/bin/z3 is missing)"), right.texts)
    }

    @Test fun `a build that may not download says what is missing`() {
        val tools = File(dir, "tools")
        val offline = check(dir, asked, "viper" to null, "tools" to tools.path, "download" to "false")
        assertEquals(listOf("Viper 26.08 is not on this machine, and this build may not download it. $advice"), offline.texts)
        // A machine that the release has no archive for, such as Linux on ARM.
        val none = check(dir, asked, "viper" to null, "tools" to tools.path, checker = ViperChecker(null))
        assertEquals(listOf("Viper 26.08 is not on this machine, and there is no download of it for ${System.getProperty("os.name")} on ${System.getProperty("os.arch")}. $advice"), none.texts)
        assertFalse(tools.exists(), "something was fetched")
        // What is among the tools already is used in both cases.
        tools("tools/${ViperRelease.name}")
        val said = File(dir, "said.txt").apply { writeText(banner + sanity + ok(a) + ok(b) + ok(c) + list(2 to "false")) }
        for (checker in listOf(ViperChecker(), ViperChecker(null))) {
            val c = check(dir, asked, "viper" to null, "tools" to tools.path, "download" to "false", "reuse" to "false", "viper.jvm" to "-Dsaid=$said -Dexit=1", checker = checker)
            assertEquals(emptyList<String>(), c.texts); assertTrue(c.proved)
        }
    }

    @Test fun `knows the archive of the release for this machine`() {
        assertEquals("viper-26.08-${ViperRelease.machine}", ViperRelease.name)
        val known = mapOf("darwin_aarch64" to "MacARM", "darwin" to "Mac", "linux" to "Linux", "windows" to "Win")[ViperRelease.machine]
        if (known == null) assertEquals(null, ViperRelease.archive) else {
            assertEquals("https://github.com/viperproject/viper-ide/releases/download/v.26.08-release/ViperTools$known.zip", ViperRelease.archive!!.url)
            assertTrue(Regex("[0-9a-f]{64}").matches(ViperRelease.archive!!.sha256))
        }
    }
}

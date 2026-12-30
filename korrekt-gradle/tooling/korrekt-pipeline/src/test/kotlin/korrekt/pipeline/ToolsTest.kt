package korrekt.pipeline

import com.sun.net.httpserver.HttpServer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.FileSystems
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Tools that a checker fetches on its own. The web server is on this machine: `/moved/x` sends everybody on to `/x`. */
class ToolsTest {
    @TempDir lateinit var dir: File
    private val requests = AtomicInteger()
    private val served = ConcurrentHashMap<String, ByteArray>()
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/") { exchange ->
            requests.incrementAndGet()
            val path = exchange.requestURI.path; val bytes = served[path]
            when {
                path.startsWith("/moved/") -> { exchange.responseHeaders.add("Location", path.removePrefix("/moved")); exchange.sendResponseHeaders(302, -1) }
                bytes == null -> exchange.sendResponseHeaders(404, -1)
                else -> { exchange.sendResponseHeaders(200, bytes.size.toLong()); exchange.responseBody.use { it.write(bytes) } }
            }
            exchange.close()
        }
        start()
    }
    @AfterEach fun stop() = server.stop(0)

    private val tools get() = Tools(File(dir, "tools"))
    private fun url(path: String) = "http://127.0.0.1:${server.address.port}$path"
    private fun sha(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    private fun serve(path: String, bytes: ByteArray) = Archive(url(path), sha(bytes)).also { served[path] = bytes }

    /** A zip archive with these files. Those in a folder `bin` can be executed. */
    private fun zip(vararg files: Pair<String, String>): ByteArray {
        val file = File.createTempFile("made", ".zip", dir).apply { delete() }
        FileSystems.newFileSystem(file.toPath(), mapOf("create" to true, "enablePosixFileAttributes" to true)).use { archive ->
            for ((name, text) in files) {
                val entry = archive.getPath(name); entry.parent?.let { Files.createDirectories(it) }
                Files.writeString(entry, text)
                Files.setPosixFilePermissions(entry, PosixFilePermissions.fromString(if ("bin/" in name) "rwxr-xr-x" else "rw-r--r--"))
            }
        }
        return file.readBytes().also { file.delete() }
    }
    private fun left() = File(dir, "tools").list().orEmpty().sorted()

    @Test fun `fetches a tool once, and what could be executed still can be`() {
        val archive = serve("/tool.zip", zip("tool-1/bin/run" to "#!/bin/sh\necho ran\n", "tool-1/lib/data.txt" to "data"))
        val home = tools.get("tool-1-here", "Tool 1", archive)
        assertEquals(File(dir, "tools/tool-1-here"), home)
        assertEquals("data", File(home, "lib/data.txt").readText()) // the only folder at the top is the tool itself
        assertTrue(File(home, "bin/run").canExecute()); assertFalse(File(home, "lib/data.txt").canExecute())
        assertEquals("ran", ProcessBuilder(File(home, "bin/run").path).start().inputStream.bufferedReader().readText().trim())
        assertEquals(home, tools.get("tool-1-here", "Tool 1", archive)); assertEquals(1, requests.get())
        assertEquals(listOf("tool-1-here", "tool-1-here.lock"), left())
    }

    @Test fun `keeps an archive with several things at the top as it is, and follows one that has moved`() {
        val bytes = zip("bin/run" to "x", "lib/a.txt" to "a"); served["/tool.zip"] = bytes
        val home = tools.get("tool", "Tool", Archive(url("/moved/tool.zip"), sha(bytes)))
        assertEquals(listOf("bin", "lib"), home.list()!!.sorted()); assertEquals(2, requests.get())
    }

    @Test fun `several compilations at the same time fetch once`() {
        val archive = serve("/tool.zip", zip("tool/bin/run" to "x"))
        val homes = Workers().use { workers -> workers.map((1..8).toList()) { tools.get("tool", "Tool", archive) } }
        assertEquals(setOf(File(dir, "tools/tool")), homes.toSet()); assertEquals(1, requests.get())
    }

    @Test fun `refuses other bytes than the expected ones, and leaves nothing of them`() {
        val good = zip("tool/bin/run" to "good"); val archive = Archive(url("/tool.zip"), sha(good))
        served["/tool.zip"] = zip("tool/bin/run" to "evil")
        val message = assertThrows(NoTool::class.java) { tools.get("tool", "Tool 1", archive) }.message!!
        assertTrue(message.startsWith("cannot fetch Tool 1 from ${archive.url} to ${File(dir, "tools")}: it is not the expected archive: its SHA-256 is ") && message.endsWith("and not ${archive.sha256} (IOException)"), message)
        assertEquals(listOf("tool.lock"), left())
        served["/tool.zip"] = good // the next compilation tries again
        assertEquals("good", File(tools.get("tool", "Tool 1", archive), "bin/run").readText())
    }

    @Test fun `says why a tool is not there`() {
        fun message(archive: Archive?, from: Tools = tools) = assertThrows(NoTool::class.java) { from.get("tool", "Tool 1", archive) }.message!!
        assertTrue(message(null).startsWith("Tool 1 is not on this machine, and there is no download of it for "))
        assertEquals("Tool 1 is not on this machine, and this build may not download it", message(Archive(url("/tool.zip"), "00"), Tools(File(dir, "tools"), download = false)))
        assertEquals(0, requests.get())
        assertTrue(message(Archive(url("/gone.zip"), "00")).startsWith("cannot fetch Tool 1 from ${url("/gone.zip")} to "))
        server.stop(0) // nobody answers
        assertTrue(message(Archive(url("/tool.zip"), "00")).startsWith("cannot fetch Tool 1 from "))
        assertEquals(listOf("tool.lock"), left())
    }

    @Test fun `what is there needs no download`() {
        File(dir, "tools/tool/bin").mkdirs()
        assertEquals(File(dir, "tools/tool"), Tools(File(dir, "tools"), download = false).get("tool", "Tool", null))
        assertEquals(0, requests.get())
    }

    @Test fun `an archive cannot write outside of its directory`() {
        val bytes = ByteArrayOutputStream().also { out ->
            ZipOutputStream(out).use { zip -> for (name in listOf("fine.txt", "../../escaped.txt")) { zip.putNextEntry(ZipEntry(name)); zip.write("x".toByteArray()); zip.closeEntry() } }
        }.toByteArray()
        assertThrows(NoTool::class.java) { tools.get("tool", "Tool", serve("/tool.zip", bytes)) }
        assertFalse(dir.walk().any { it.name == "escaped.txt" } || File(dir.parentFile, "escaped.txt").exists()); assertEquals(listOf("tool.lock"), left())
    }

    @Test fun `replaces what an interrupted attempt has left`() {
        File(dir, "tools/tool.new/half").mkdirs(); File(dir, "tools/tool.zip").writeText("half")
        val home = tools.get("tool", "Tool", serve("/tool.zip", zip("tool/bin/run" to "x")))
        assertEquals(listOf("bin"), home.list()!!.toList()); assertEquals(listOf("tool", "tool.lock"), left())
    }

    /** Cleaning up must never reach what a link points to. */
    @Test fun `deletes a link and not what is behind it`() {
        val precious = File(dir, "precious/deep/kept.txt").apply { parentFile.mkdirs(); writeText("kept") }
        File(dir, "tree/inner").mkdirs(); File(dir, "tree/inner/file.txt").writeText("x")
        Files.createSymbolicLink(File(dir, "tree/inner/link").toPath(), File(dir, "precious").toPath())
        Files.createSymbolicLink(File(dir, "tree/to-file").toPath(), precious.toPath())
        remove(File(dir, "tree"))
        assertFalse(File(dir, "tree").exists()); assertEquals("kept", precious.readText())
        // A link itself, and what is not there.
        val link = Files.createSymbolicLink(File(dir, "link").toPath(), File(dir, "precious").toPath()).toFile()
        remove(link); remove(File(dir, "nothing"))
        assertFalse(Files.exists(link.toPath(), java.nio.file.LinkOption.NOFOLLOW_LINKS)); assertEquals("kept", precious.readText())
        // The same where a tool is fetched: something else is where the unpacked archive should go.
        File(dir, "tools").mkdirs(); Files.createSymbolicLink(File(dir, "tools/tool.new").toPath(), File(dir, "precious").toPath())
        tools.get("tool", "Tool", serve("/tool.zip", zip("tool/bin/run" to "x")))
        assertEquals("kept", precious.readText()); assertEquals(listOf("tool", "tool.lock"), left())
    }

    @Test fun `the tools of a build are in the home directory unless an option says where`() {
        assertEquals(File(System.getProperty("user.home"), ".korrekt"), Settings(emptyMap()).tools); assertTrue(Settings(emptyMap()).download)
        val settings = Settings(mapOf("tools" to "$dir/elsewhere", "download" to "false"))
        assertEquals(File(dir, "elsewhere"), settings.tools); assertFalse(settings.download)
        assertEquals(File(dir, "elsewhere"), settings.fetched.directory)
        assertEquals("Tool is not on this machine, and this build may not download it", assertThrows(NoTool::class.java) { settings.fetched.get("tool", "Tool", Archive(url("/tool.zip"), "00")) }.message)
    }
}

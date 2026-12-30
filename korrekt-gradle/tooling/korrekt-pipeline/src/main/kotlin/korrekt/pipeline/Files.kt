package korrekt.pipeline

import java.io.File
import java.io.RandomAccessFile
import java.nio.channels.FileLock
import java.nio.channels.OverlappingFileLockException
import java.security.MessageDigest

/** For checkers that keep results: a name for exactly these [parts]. */
fun sha256(parts: List<String>): String {
    val digest = MessageDigest.getInstance("SHA-256")
    for (p in parts) { val b = p.toByteArray(); digest.update("${b.size}:".toByteArray()); digest.update(b) }
    return digest.digest().joinToString("") { "%02x".format(it) }
}

/** Runs [body] while no other compilation, in this process or another one, holds the same lock. */
fun <T> locked(file: File, body: () -> T): T {
    file.parentFile.mkdirs()
    RandomAccessFile(file, "rw").use { f ->
        var lock = null as FileLock?
        while (lock == null) {
            lock = try { f.channel.tryLock() } catch (_: OverlappingFileLockException) { null } // null: another process, exception: this one
            if (lock == null) Thread.sleep(100)
        }
        try { return body() } finally { lock.release() }
    }
}

package app.gamenative.utils

import java.io.File
import java.io.IOException

/** A tree URI is not an OS mount. The Wine A: drive requires a readable physical directory. */
internal object LinkedGamePath {
    fun readableDirectory(path: String): File? {
        // Colons delimit Wine drive mappings. Never save a content URI or a relative path.
        if (!path.startsWith('/') || ':' in path || '\u0000' in path) return null
        return try {
            File(path).canonicalFile.takeIf { it.isDirectory && it.canRead() && it.list() != null }
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }

    /** Resolves a picker-relative directory without accepting traversal or cross-volume links. */
    fun below(root: String, relative: String): String? {
        if (relative.startsWith('/') || ':' in relative || '\u0000' in relative) return null
        if (relative.split('/').any { it == "." || it == ".." }) return null
        return try {
            val rootPath = File(root).canonicalFile
            val target = File(rootPath, relative).canonicalFile
            if (target != rootPath && !target.path.startsWith(rootPath.path.trimEnd('/') + "/")) {
                null
            } else {
                // Keep Android's original volume spelling until the actual File is verified.
                if (relative.isEmpty()) root else "${root.trimEnd('/')}/$relative"
            }
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }

    /** A linked game may launch only an executable inside the selected, readable A: mount. */
    fun relativeExecutable(root: File, path: String): String? {
        val normalized = path.replace('\\', '/')
        val relative = if (normalized.startsWith("A:/", ignoreCase = true)) normalized.drop(3) else normalized
        if (relative.isBlank() || relative.any { it == '"' || it == '\n' || it == '\r' }) return null
        val target = below(root.path, relative)?.let(::File) ?: return null
        return try {
            relative.takeIf { target.isFile && target.canRead() }
        } catch (_: SecurityException) {
            null
        }
    }

    fun freeId(path: String, taken: Set<Int>): Int {
        var id = (path.hashCode() and Int.MAX_VALUE).coerceAtLeast(1)
        while (id in taken) id = if (id == Int.MAX_VALUE) 1 else id + 1
        return id
    }
}

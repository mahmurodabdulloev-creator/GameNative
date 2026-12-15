package app.gamenative.utils

import java.io.File
import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LinkedGamePathTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun worksInAnExistingDirectoryWithoutCreatingGameFiles() {
        val root = temp.newFolder("Моя игра")
        val data = File(root, "large-game-data.bin").apply { writeBytes(ByteArray(1024 * 1024) { it.toByte() }) }
        val executable = File(root, "Game With Spaces.exe").apply { writeText("test fixture") }
        val before = data.readBytes()
        assertEquals(root.canonicalFile, LinkedGamePath.readableDirectory(root.path))
        assertEquals(executable.name, LinkedGamePath.relativeExecutable(root, "a:\\${executable.name}"))
        assertEquals(executable.name, LinkedGamePath.relativeExecutable(root, executable.name))
        assertArrayEquals(before, data.readBytes())
        assertEquals(setOf(data.name, executable.name), root.list()?.toSet())
    }

    @Test fun providerUrisAliasesAndMissingStorageDoNotBecomeLaunchTargets() {
        val root = temp.newFolder("Games")
        val outside = temp.newFile("outside.exe")
        val redirected = File(root, "redirected.exe")
        Files.createSymbolicLink(redirected.toPath(), outside.toPath())
        assertNull(LinkedGamePath.readableDirectory("content://example/folder"))
        assertNull(LinkedGamePath.readableDirectory(File(root, "unplugged").path))
        assertNull(LinkedGamePath.relativeExecutable(root, "C:\\outside.exe"))
        assertNull(LinkedGamePath.relativeExecutable(root, "../outside.exe"))
        assertNull(LinkedGamePath.relativeExecutable(root, "redirected.exe"))
    }

    @Test fun idAllocationDoesNotOverwriteExistingLinks() {
        val path = "/storage/emulated/0/Windows games/Example"
        val first = LinkedGamePath.freeId(path, emptySet())
        assertTrue(first > 0)
        assertEquals(first, LinkedGamePath.freeId(path, emptySet()))
        assertNotEquals(first, LinkedGamePath.freeId(path, setOf(first)))
    }
}

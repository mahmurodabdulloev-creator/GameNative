package app.gamenative.utils

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.gamenative.PrefManager
import app.gamenative.data.GameSource
import app.gamenative.service.DownloadService
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [29])
class CustomGameLinkIntegrationTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before fun init() {
        PrefManager.init(context)
        DownloadService.populateDownloadService(context)
        CustomGameScanner.invalidateCache()
    }

    @Test fun pickedFolderRemainsSourceAfterRescanAndUnlinkNeverDeletesIt() = runBlocking {
        // Old managed roots must not override explicit links, even on restore/rescan.
        val managedRoot = File(DownloadService.baseDataDirPath, "CustomGames")
        val game = File(managedRoot, "My Existing Game").apply { mkdirs() }
        val exe = File(game, "game.exe").apply { writeText("EXE") }
        val largeAsset = File(game, "content.pak").apply { writeText("game data") }
        GameMetadataManager.write(game, GameMetadata(appId = 987654))
        val filesBefore = game.walkTopDown().filter { it.isFile }
            .associate { it.relativeTo(game).path to it.readBytes().toList() }

        val linkedPath = CustomGameScanner.linkFolderInPlace(game.path)
        assertEquals(game.canonicalPath, linkedPath)
        assertEquals(987654, PrefManager.customGameLinkedFolders[linkedPath!!])
        val appId = "CUSTOM_GAME_987654"
        CustomGameScanner.invalidateCache()
        val item = CustomGameScanner.scanAsLibraryItems().single { it.appId == appId }
        assertEquals(GameSource.CUSTOM_GAME, item.gameSource)
        assertEquals(linkedPath, CustomGameScanner.getFolderPathFromAppId(item.appId))
        assertEquals(exe.name, LinkedGamePath.relativeExecutable(File(linkedPath), exe.name))
        assertEquals("game data", largeAsset.readText())
        assertFalse(CustomGameScanner.isManagedFolder(linkedPath))

        assertTrue(CustomGameScanner.unlinkFolder(appId))
        assertNull(CustomGameScanner.getFolderPathFromAppId(appId))
        assertFalse(CustomGameScanner.scanAsLibraryItems().any { it.appId == appId })
        assertEquals(filesBefore, game.walkTopDown().filter { it.isFile }
            .associate { it.relativeTo(game).path to it.readBytes().toList() })

        assertEquals(linkedPath, CustomGameScanner.linkFolderInPlace(linkedPath))
        assertEquals(linkedPath, CustomGameScanner.getFolderPathFromAppId(appId))
        val unplugged = File(game.parentFile, "Unplugged")
        assertTrue(game.renameTo(unplugged))
        assertNull(CustomGameScanner.accessibleLinkedPathForAppId(appId))
        assertNull(CustomGameScanner.getFolderPathFromAppId(appId))
    }
}

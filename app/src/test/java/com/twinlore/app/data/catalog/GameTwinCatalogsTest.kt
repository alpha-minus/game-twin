package com.twinlore.app.data.catalog

import android.content.Context
import android.content.res.AssetManager
import com.twinlore.app.data.GameNameSuggestionProvider
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.io.File

class GameTwinCatalogsTest {
    @get:Rule val folder = TemporaryFolder()

    @Test
    fun `valid remote game list replaces bundled data and a broken refresh retains the cache`() = runBlocking {
        val assets = mock<AssetManager>()
        val context = mock<Context>()
        val assetPath = GameNameSuggestionProvider.CSV_ASSET_PATH
        whenever(context.filesDir).thenReturn(folder.root)
        whenever(context.assets).thenReturn(assets)
        whenever(assets.open(assetPath)).thenAnswer { gameList("Bundled game").byteInputStream() }
        var remote = gameList("Published game")
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val isGameList = request.url.encodedPath == "/alpha-minus/game-twin/main/app/src/main/assets/$assetPath"
            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(if (isGameList) 200 else 404)
                .message("Test response")
                .body((if (isGameList) remote else "").toResponseBody())
                .build()
        }.build()

        val catalogs = GameTwinCatalogs(context, client)
        assertEquals(listOf("Bundled game"), catalogs.gameNames.get())
        catalogs.refreshIfDue()
        assertEquals(listOf("Published game"), catalogs.gameNames.get())
        assertEquals(1, catalogs.revision.value)

        val cache = File(folder.root, "game-twin-catalogs/$assetPath")
        cache.setLastModified(1L)
        remote = "<html>Invalid catalog</html>"
        val restarted = GameTwinCatalogs(context, client)
        restarted.refreshIfDue()
        assertEquals(listOf("Published game"), restarted.gameNames.get())
        assertEquals(0, restarted.revision.value)
    }

    private fun gameList(name: String) = "Console,Title,Genre\nNES,$name,Action\n"
}

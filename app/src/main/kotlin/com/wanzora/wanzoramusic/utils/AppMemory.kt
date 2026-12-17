// frees ui caches and asks active backend packs to release idle memory when hidden or low on ram

package com.wanzora.wanzoramusic.utils

import android.content.ComponentCallbacks2
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import coil3.SingletonImageLoader
import com.wanzora.wanzoramusic.backend.CanvasBackend
import com.wanzora.wanzoramusic.backend.CatalogBackend
import com.wanzora.wanzoramusic.backend.ServiceIntegrationBackend
import com.wanzora.wanzoramusic.lyrics.LyricsUtils
import com.wanzora.wanzoramusic.ui.component.BlurEffectCache
import com.wanzora.wanzoramusic.ui.component.GlFallbackEngine
import com.wanzora.wanzoramusic.ui.player.video.YouTubeVideoSessions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object AppMemory {
    private val listeners = java.util.concurrent.CopyOnWriteArrayList<(Int) -> Unit>()

    fun register(listener: (Int) -> Unit): () -> Unit {
        listeners.add(listener)
        return { listeners.remove(listener) }
    }

    @Suppress("DEPRECATION")
    fun onTrimMemory(context: Context, level: Int, scope: CoroutineScope) {
        val imageCache = SingletonImageLoader.get(context).memoryCache
        when {
            level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND -> {
                imageCache?.clear()
                GlFallbackEngine.trimMemory(releasePrograms = true)
                releaseHiddenUi(scope)
            }
            level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> {
                // keep a quarter of recent thumbnails warm so quick app switches avoid re-decoding visible grids
                imageCache?.trimToSize(imageCache.size / 4)
                GlFallbackEngine.trimMemory(releasePrograms = false)
                releaseHiddenUi(scope)
            }
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW -> {
                imageCache?.trimToSize(imageCache.size / 2)
                LyricsUtils.releaseKuromoji()
                scope.launch(Dispatchers.IO) {
                    runCatching { SQLiteDatabase.releaseMemory() }
                }
            }
        }
        listeners.forEach { runCatching { it(level) } }
    }

    fun onWindowHidden(context: Context, scope: CoroutineScope) {
        val imageCache = SingletonImageLoader.get(context).memoryCache
        imageCache?.trimToSize(imageCache.size / 2)
        releaseHiddenUi(scope)
        listeners.forEach { runCatching { it(ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) } }
    }

    // the engines and caches only the visible ui needs, freed once nothing is on screen
    private fun releaseHiddenUi(scope: CoroutineScope) {
        BlurEffectCache.clear()
        com.wanzora.wanzoramusic.ui.component.GlassState.discardAll()
        com.wanzora.wanzoramusic.ui.component.ModuleGlassShaderCache.clear()
        com.wanzora.wanzoramusic.ui.player.styles.SurfaceSession.trimMemory()
        GlFallbackEngine.trimMemory(releasePrograms = false)
        YouTubeVideoSessions.releaseIdle()
        LyricsUtils.releaseKuromoji()
        ArtistPageCache.clear()
        ArtistImageResolver.clearCache()
        SongVersions.trimMemory()
        com.wanzora.wanzoramusic.ui.player.info.SongAboutLoader.trimMemory()
        CanvasBackend.trimMemory()
        ServiceIntegrationBackend.trimMemory()
        com.wanzora.wanzoramusic.playback.YouTubePlayReporter.trimMemory()
        com.wanzora.wanzoramusic.ui.player.CanvasLookupStore.trimMemory()
        PlaybackLogManager.trimMemory()
        com.music.shazamkit.Shazam.clearCache()
        scope.launch(Dispatchers.Main) {
            CatalogBackend.releaseWebViews()
            com.wanzora.wanzoramusic.modules.pack.MochyPackManager.releaseOfficialPackWebViews()
        }
        scope.launch(Dispatchers.IO) {
            // closing idle tls sockets writes close_notify; keep socket/http teardown off the main thread
            runCatching { CatalogBackend.trimMemory() }
            runCatching { com.wanzora.wanzoramusic.modules.pack.MochyPackManager.trimOfficialPackCaches() }
            runCatching { AppProxy.connectionPool.evictAll() }
            runCatching { com.wanzora.wanzoramusic.modules.security.ModuleUrlGuard.trimMemory() }
            runCatching { com.wanzora.wanzoramusic.modules.pack.sandbox.PackSandbox.unbindIfIdle() }
            runCatching { SQLiteDatabase.releaseMemory() }
        }
    }
}

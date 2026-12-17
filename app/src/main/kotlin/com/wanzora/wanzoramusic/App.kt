// App.kt

package com.wanzora.wanzoramusic

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.datastore.preferences.core.edit
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.svg.SvgDecoder
import coil3.request.CachePolicy
import coil3.request.allowHardware
import coil3.request.allowRgb565
import coil3.request.crossfade
import com.wanzora.wanzoramusic.backend.CatalogBackend
import com.wanzora.wanzoramusic.module.catalog.CatalogLocale
import com.wanzora.wanzoramusic.module.catalog.IpVersion
import com.wanzora.wanzoramusic.module.catalog.extractBrandPageId
import com.wanzora.wanzoramusic.module.catalog.normalizeDataSyncId
import com.wanzora.wanzoramusic.constants.*
import com.wanzora.wanzoramusic.di.ApplicationScope
import com.wanzora.wanzoramusic.i18n.AppLanguage
import com.wanzora.wanzoramusic.extensions.toEnum
import com.wanzora.wanzoramusic.ui.theme.AppFonts
import com.wanzora.wanzoramusic.utils.CrashHandler
import com.wanzora.wanzoramusic.utils.PreferencesCache
import com.wanzora.wanzoramusic.utils.dataStore
import com.wanzora.wanzoramusic.utils.AppProxy
import com.wanzora.wanzoramusic.utils.isMainProcess
import com.wanzora.wanzoramusic.utils.reportException
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectIndexed
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import timber.log.Timber
import javax.inject.Inject
import com.wanzora.wanzoramusic.link.isLowRamDevice
import com.wanzora.wanzoramusic.link.isTelevision

// one character from each system fallback font titles commonly reach for: japanese, chinese, korean, emoji
private const val FallbackFontWarmup = "あ漢한😀"

@HiltAndroidApp
class App : Application(), SingletonImageLoader.Factory {

    @Inject
    @ApplicationScope
    lateinit var applicationScope: CoroutineScope

    @Inject
    lateinit var musicDatabase: dagger.Lazy<com.wanzora.wanzoramusic.db.MusicDatabase>

    // only built once a tv is paired, it pulls in the downloads
    @Inject
    lateinit var phoneLink: dagger.Lazy<com.wanzora.wanzoramusic.link.phone.PhoneLinkHost>

    @Inject
    lateinit var socials: dagger.Lazy<com.wanzora.wanzoramusic.social.Socials>

    @Inject
    lateinit var sharedPlaylists: dagger.Lazy<com.wanzora.wanzoramusic.social.SharedPlaylists>

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        // a profile switch moves the data folders, so it happens before any content provider or preference opens a file
        com.wanzora.wanzoramusic.profiles.ProfileSwap.applyPending(this)
    }

    override fun onCreate() {
        // the pack sandbox is a locked process with no files, so none of mochy's start-up can run in it
        if (com.wanzora.wanzoramusic.modules.pack.sandbox.PackSandbox.isSandboxProcess()) return
        // init random-key vault first so transfer restore and settings can use it right away
        com.wanzora.wanzoramusic.utils.SecretVault.init(this)
        com.wanzora.wanzoramusic.importer.transfer.TransferRestore.applyPending(this)
        // the folders a move to another drive left behind, cleared once nothing has them open
        com.wanzora.wanzoramusic.playback.StoragePlaces.cleanUpLeftovers(this)
        super.onCreate()

        AppLanguage.initialize(this)
        CrashHandler.install(this)

        if (BuildConfig.DEBUG || BuildConfig.BUILD_TYPE == "fast") {
            Timber.plant(Timber.DebugTree())
        }

        PreferencesCache.start(this, applicationScope)
        com.wanzora.wanzoramusic.profiles.ProfileIdentity.start(this, applicationScope)
        if (!isTelevision() && isMainProcess(this)) AppFonts.start(this, applicationScope)
        // tokens saved before the vault existed are sealed on the first start after the update
        applicationScope.launch(kotlinx.coroutines.Dispatchers.IO) { (dataStore as? com.wanzora.wanzoramusic.utils.SecretPreferences)?.sealLeftovers() }
        com.wanzora.wanzoramusic.utils.NotRecommended.init(this)
        com.wanzora.wanzoramusic.utils.AiMusicFilter.init(this)

        // defer one-time db cleanup and migrations until after launch intro so frame 1 skips sqlite contention
        applicationScope.launch(Dispatchers.IO) {
            com.wanzora.wanzoramusic.ui.launch.LaunchGate.awaitIntro()
            try {
                musicDatabase.get().query { purgeTimestampArtists() }
            } catch (e: Exception) {
                reportException(e)
            }
            try {
                val prefs = dataStore.data.first()
                if (prefs[CrossmixDefaultMovedKey] != true) {
                    dataStore.edit { p ->
                        if (p[CrossmixModeKey] == CrossmixMode.AUTO_CROSSFADE.name) p[CrossmixModeKey] = CrossmixMode.CROSSMIX.name
                        p[CrossmixDefaultMovedKey] = true
                    }
                }
                if ((prefs[LyricsCacheWipeKey] ?: 0) < LyricsCacheWipeGeneration) {
                    musicDatabase.get().clearFetchedLyrics(
                        keepProviders = listOf(
                            com.wanzora.wanzoramusic.viewmodels.LyricsMenuViewModel.USER_EDITED,
                            "Manual",
                        ),
                    )
                    dataStore.edit { it[LyricsCacheWipeKey] = LyricsCacheWipeGeneration }
                }
            } catch (e: Exception) {
                reportException(e)
            }
        }

        // observe settings once from a single collector instead of duplicating initial setup
        initializeStaticHooks()
        observeSettingsChanges()

        // potoken webview and innertubex both boot on demand when a song actually needs them, keeping ~80 mb of chromium and quackjs out of startup and background ram

        applicationScope.launch(Dispatchers.IO) {
            // only boot the background link service at process start when the user opted in and a paired tv needs it, otherwise the main activity brings the link up while on screen and tears it down wehn closed
            if (isTelevision() || !com.wanzora.wanzoramusic.link.phone.PhoneLinkHost.shouldStartInBackground(this@App)) return@launch
            com.wanzora.wanzoramusic.ui.launch.LaunchGate.awaitIntro()
            phoneLink.get().refresh()
            com.wanzora.wanzoramusic.link.phone.PhoneLinkService.start(this@App)
        }

        applicationScope.launch(Dispatchers.Main) {
            // the social profile's listening time follows along whenever mochy comes to the front, after the intro so it never shares the first frames
            com.wanzora.wanzoramusic.ui.launch.LaunchGate.awaitIntro()
            // shared playlists catch up at the same moment, and start sending your edits as you make them
            val push = {
                applicationScope.launch(Dispatchers.IO) {
                    socials.get().pushListeningTimeSoon()
                    sharedPlaylists.get().start()
                    sharedPlaylists.get().syncAllSoon()
                }
            }
            androidx.lifecycle.ProcessLifecycleOwner.get().lifecycle.addObserver(
                androidx.lifecycle.LifecycleEventObserver { _, event -> if (event == androidx.lifecycle.Lifecycle.Event.ON_START) push() },
            )
        }

        applicationScope.launch(Dispatchers.IO) {
            // local songs whose cover file was cleared away get it back from the song's own file, after the intro so it doesn't share the disk with the first frames
            com.wanzora.wanzoramusic.ui.launch.LaunchGate.awaitIntro()
            runCatching { com.wanzora.wanzoramusic.importer.LocalArtwork.repair(this@App, musicDatabase.get()) }
                .onFailure { Timber.w(it, "Repairing local covers failed") }
            // once: the cover every song of an album saved for itself becomes one shared file, and huge ones shrink
            runCatching { com.wanzora.wanzoramusic.importer.LocalArtwork.compact(this@App) }
                .onFailure { Timber.w(it, "Sharing out local covers failed") }
        }

        applicationScope.launch(Dispatchers.Default) {
            // the first japanese, korean or emoji title loaded its system font inside a scroll frame (6 ms on the avd); here it loads once, off the main thread
            com.wanzora.wanzoramusic.ui.launch.LaunchGate.awaitIntro()
            runCatching { android.graphics.Paint().measureText(FallbackFontWarmup) }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        AppLanguage.refreshApplicationResources(this)
    }

    private fun initializeStaticHooks() {
        com.wanzora.wanzoramusic.utils.DataSaver.attach(this)
        com.music.lastfm.Audioscrobbler.httpClient = AppProxy.sharedClient
        CatalogBackend.onPremiumDetected = { isPremium ->
            applicationScope.launch(Dispatchers.IO) {
                runCatching { dataStore.edit { it[YtAccountIsPremiumKey] = isPremium } }
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "updates",
                getString(R.string.update_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = getString(R.string.update_channel_desc)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    // one shared datastore collector replaces nine separate background coroutines watching the same preferences flow
    private fun observeSettingsChanges() {
        applicationScope.launch(Dispatchers.IO) {
            var initialized = false
            var lastOffline: Boolean? = null
            var lastVisitor: String? = null
            var lastDataSyncId: String? = null
            var lastAuthUser: String? = null
            var lastPageId: String? = null
            var lastUseLoginForBrowse: Boolean? = null
            var lastCookie: String? = null
            var lastPremium: Boolean? = null
            var lastLocaleKey: Pair<String?, String?>? = null
            var lastProxy: Any? = null
            var lastIpVersion: String? = null
            var lastStreamBackend: StreamBackend? = null

            dataStore.data.collect { prefs ->
                val offline = prefs[OfflineModeKey] ?: false
                if (!initialized || offline != lastOffline) {
                    lastOffline = offline
                    com.wanzora.wanzoramusic.utils.OfflineMode.set(offline)
                }

                val visitorData = prefs[VisitorDataKey]
                if (!initialized || visitorData != lastVisitor) {
                    lastVisitor = visitorData
                    val cleaned = visitorData?.takeIf { it != "null" && it.isNotBlank() }
                    if (cleaned != null) {
                        CatalogBackend.visitorData = cleaned
                    } else {
                        // fetch visitor data in its own coroutine so network stalls never block subsequent settings updates
                        applicationScope.launch(Dispatchers.IO) {
                            CatalogBackend.refreshVisitorData().getOrNull()?.let { newVisitorData ->
                                CatalogBackend.visitorData = newVisitorData
                                runCatching { dataStore.edit { settings -> settings[VisitorDataKey] = newVisitorData } }
                            }
                        }
                    }
                }

                val dataSyncId = prefs[DataSyncIdKey]
                val rawPageId = prefs[PageIdKey]
                if (!initialized || dataSyncId != lastDataSyncId || rawPageId != lastPageId) {
                    lastDataSyncId = dataSyncId
                    lastPageId = rawPageId
                    val resolvedPageId = extractBrandPageId(rawPageId, dataSyncId)
                    CatalogBackend.pageId = resolvedPageId
                    CatalogBackend.dataSyncId = resolvedPageId ?: normalizeDataSyncId(dataSyncId)
                }

                val authUser = prefs[AuthUserKey]
                if (!initialized || authUser != lastAuthUser) {
                    lastAuthUser = authUser
                    CatalogBackend.authUser = authUser?.trim()?.takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
                }

                val useLoginForBrowse = prefs[UseLoginForBrowse] ?: true
                if (!initialized || useLoginForBrowse != lastUseLoginForBrowse) {
                    lastUseLoginForBrowse = useLoginForBrowse
                    CatalogBackend.useLoginForBrowse = useLoginForBrowse
                }

                val cookie = prefs[InnerTubeCookieKey]
                if (!initialized || cookie != lastCookie) {
                    lastCookie = cookie
                    try {
                        CatalogBackend.cookie = cookie?.takeIf { it.isNotBlank() }
                    } catch (e: Exception) {
                        Timber.e(e, "Could not parse cookie. Clearing existing cookie.")
                        forgetAccount(this@App)
                    }
                }

                val isPremium = prefs[YtAccountIsPremiumKey]
                if (!initialized || isPremium != lastPremium) {
                    lastPremium = isPremium
                    CatalogBackend.accountIsPremium = isPremium
                }

                val localeKey = prefs[ContentCountryKey] to prefs[ContentLanguageKey]
                if (!initialized || localeKey != lastLocaleKey) {
                    lastLocaleKey = localeKey
                    val (contentCountry, contentLanguage) = localeKey
                    val systemLocale = AppLanguage.systemLocale(this@App)
                    CatalogBackend.locale = CatalogLocale(
                        gl = contentCountry?.takeIf { it != SYSTEM_DEFAULT }
                            ?: systemLocale.country.takeIf { it in CountryCodeToName }
                            ?: "US",
                        hl = contentLanguage?.takeIf { it != SYSTEM_DEFAULT }
                            ?: systemLocale.toLanguageTag().takeIf { it in LanguageCodeToName }
                            ?: systemLocale.language.takeIf { it in LanguageCodeToName }
                            ?: "en"
                    )
                }

                val proxyConfig = AppProxy.configFrom(prefs)
                if (!initialized || proxyConfig != lastProxy) {
                    lastProxy = proxyConfig
                    if (AppProxy.apply(proxyConfig) && CatalogBackend.cookie == null) CatalogBackend.clearGuestSession()
                }

                val ipVersion = prefs[IpVersionKey]
                if (!initialized || ipVersion != lastIpVersion) {
                    lastIpVersion = ipVersion
                    CatalogBackend.ipVersion = ipVersion?.toEnum(defaultValue = IpVersion.AUTO) ?: IpVersion.AUTO
                }

                val backend = prefs[StreamBackendKey]?.toEnum(defaultValue = StreamBackend.INNERTUBEX) ?: StreamBackend.INNERTUBEX
                if (!initialized || backend != lastStreamBackend) {
                    lastStreamBackend = backend
                    CatalogBackend.streamEngine = if (backend == StreamBackend.CLASSIC) "legacy" else "innertubex"
                }

                initialized = true
            }
        }
    }

    // frees ui-only caches, webviews, kuromoji and sqlite pages when hidden or short on ram while leaving playback and dac untouched
    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (!isMainProcess(this) || !::applicationScope.isInitialized) return
        com.wanzora.wanzoramusic.utils.AppMemory.onTrimMemory(this, level, applicationScope)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        val tv = isTelevision()
        val lowRam = tv || isLowRamDevice()
        val defaultDiskCacheMb = if (tv) 128 else 512
        return ImageLoader.Builder(this).apply {
            components {
                add(coil3.network.okhttp.OkHttpNetworkFetcherFactory(callFactory = { AppProxy.sharedClient }))
                add(SvgDecoder.Factory())
                add(com.wanzora.wanzoramusic.utils.ImageRetry)
            }
            crossfade(300)
            allowHardware(Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
            allowRgb565(true)

            memoryCache {
                val am = getSystemService(android.app.ActivityManager::class.java)
                val percent = when {
                    lowRam -> 0.08
                    (am?.memoryClass ?: 256) <= 256 -> 0.12
                    else -> 0.15
                }
                MemoryCache.Builder()
                    .maxSizePercent(context, percent)
                    .build()
            }
            // build disk cache lazily off the first ui image bind so folder checks never stall the main thread
            diskCache {
                val cacheSize = com.wanzora.wanzoramusic.utils.PreferencesCache.current(dataStore)[MaxImageCacheSizeKey] ?: defaultDiskCacheMb
                if (cacheSize == 0) {
                    null
                } else {
                    val coverDir = noBackupFilesDir.resolve("coil")
                    cacheDir.resolve("coil").let { old -> if (old.exists() && !coverDir.exists()) old.renameTo(coverDir) }
                    DiskCache.Builder()
                        .directory(coverDir)
                        .maxSizeBytes(cacheSize * 1024 * 1024L)
                        .build()
                }
            }
        }.build()
    }

    companion object {
        suspend fun forgetAccount(context: Context) {
            Timber.d("forgetAccount: Starting logout process")

            Timber.d("forgetAccount: Clearing DataStore preferences")
            context.dataStore.edit { settings ->
                settings.remove(InnerTubeCookieKey)
                settings.remove(VisitorDataKey)
                settings.remove(DataSyncIdKey)
                settings.remove(AuthUserKey)
                settings.remove(PageIdKey)
                settings.remove(AccountNameKey)
                settings.remove(AccountEmailKey)
                settings.remove(AccountChannelHandleKey)
                settings.remove(YtAccountIsPremiumKey)
                settings.remove(LastFullSyncKey)
                settings.remove(YtSyncHoldKey)
                settings.remove(SelectedYtmPlaylistsKey)
                settings.remove(YtSyncSourcesTaggedKey)
                settings.remove(YtHistoryLastSeenKey)
            }
            Timber.d("forgetAccount: DataStore preferences cleared")

            Timber.d("forgetAccount: Clearing YouTube object auth state")
            CatalogBackend.cookie = null
            CatalogBackend.visitorData = null
            CatalogBackend.dataSyncId = null
            CatalogBackend.authUser = null
            CatalogBackend.pageId = null
            CatalogBackend.accountIsPremium = null
            com.wanzora.wanzoramusic.importer.YouTubeLikesMemory.clear(context)
            com.wanzora.wanzoramusic.importer.PendingYouTubeLikes.clear(context)
            com.wanzora.wanzoramusic.importer.PendingYouTubePlaylists.clear(context)
            com.wanzora.wanzoramusic.importer.PlaylistAddedHere.clearAll(context)
            com.wanzora.wanzoramusic.importer.SyncUndo.clear(context)
            com.wanzora.wanzoramusic.playback.YouTubePlayReporter.clearSentPlays()

            Timber.d("forgetAccount: Clearing only YouTube/Google WebView session (preserving Spotify/Apple/Tidal)")
            withContext(Dispatchers.Main) {
                com.wanzora.wanzoramusic.ui.screens.settings.importsync.clearWebSession(
                    listOf(
                        "https://music.youtube.com",
                        "https://www.youtube.com",
                        "https://youtube.com",
                        "https://accounts.google.com",
                        "https://google.com",
                    ),
                )
            }
            Timber.d("forgetAccount: Logout process complete")
        }
    }
}

package com.wanzora.wanzoramusic.module.bridge

import com.wanzora.wanzoramusic.module.LibExpose
import com.wanzora.wanzoramusic.module.MochyModule
import com.wanzora.wanzoramusic.module.ModuleFeature
import com.wanzora.wanzoramusic.module.ModuleHost
import com.wanzora.wanzoramusic.module.ModuleInfo

class PlaylistPack : MochyModule, LibExpose.Provider {
    override val info = ModuleInfo("example", "Example", "1.0", "Playlist bridge test")
    override val adds = emptySet<ModuleFeature>()
    private lateinit var host: ModuleHost

    override fun attach(host: ModuleHost) {
        this.host = host
    }

    override fun onAppStart() {
        host.log((host as LibExpose.Host).playlists("list"))
    }
}

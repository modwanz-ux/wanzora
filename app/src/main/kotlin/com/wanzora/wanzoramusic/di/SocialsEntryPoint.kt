package com.wanzora.wanzoramusic.di

import com.wanzora.wanzoramusic.eq.AudioFxService
import com.wanzora.wanzoramusic.eq.AudioLabStore
import com.wanzora.wanzoramusic.social.SharedPlaylists
import com.wanzora.wanzoramusic.social.Socials
import com.wanzora.wanzoramusic.together.Together
import com.wanzora.wanzoramusic.together.TogetherServers
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

// for menus and sheets that aren't tied to a view model, like show in profile or listen together sheets
@EntryPoint
@InstallIn(SingletonComponent::class)
interface SocialsEntryPoint {
    fun socials(): Socials

    fun sharedPlaylists(): SharedPlaylists

    fun together(): Together

    fun togetherServers(): TogetherServers

    fun audioLab(): AudioLabStore

    fun audioFx(): AudioFxService
}

// YouTubeBrowseViewModel.kt

package com.wanzora.wanzoramusic.viewmodels

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wanzora.wanzoramusic.backend.CatalogBackend
import com.wanzora.wanzoramusic.module.catalog.BrowseResult
import com.wanzora.wanzoramusic.constants.HideExplicitKey
import com.wanzora.wanzoramusic.constants.HideVideoSongsKey
import com.wanzora.wanzoramusic.constants.HideYoutubeShortsKey
import com.wanzora.wanzoramusic.utils.dataStore
import com.wanzora.wanzoramusic.utils.get
import com.wanzora.wanzoramusic.utils.reportException
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class YouTubeBrowseViewModel
@Inject
constructor(
    @ApplicationContext val context: Context,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val browseId = savedStateHandle.get<String>("browseId")
    private val params = savedStateHandle.get<String>("params")

    val result = MutableStateFlow<BrowseResult?>(null)

    init {
        viewModelScope.launch {
            val id = browseId?.takeIf { it.isNotBlank() }
            if (id == null) {
                result.value = BrowseResult(title = null, items = emptyList())
                return@launch
            }
            val hideExplicit = context.dataStore.get(HideExplicitKey, false)
            val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
            val hideYoutubeShorts = context.dataStore.get(HideYoutubeShortsKey, true)
            CatalogBackend
                .browse(id, params)
                .onSuccess {
                    result.value = it
                        .filterExplicit(hideExplicit)
                        .filterVideoSongs(hideVideoSongs)
                        .filterYoutubeShorts(hideYoutubeShorts)
                }.onFailure {
                    reportException(it)
                    result.value = BrowseResult(title = null, items = emptyList())
                }
        }
    }
}

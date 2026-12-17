// ArtistListRecommendation.kt

package com.wanzora.wanzoramusic.models

import com.wanzora.wanzoramusic.module.catalog.CatalogItem

data class ArtistGroup(
    val artistName: String,
    val artistId: String?,
    val artistThumbnailUrl: String?,
    val items: List<CatalogItem>,
)

// SimilarRecommendation.kt

package com.wanzora.wanzoramusic.models

import com.wanzora.wanzoramusic.module.catalog.CatalogItem
import com.wanzora.wanzoramusic.db.entities.LocalItem

data class SimilarRecommendation(
    val title: LocalItem,
    val items: List<CatalogItem>,
)

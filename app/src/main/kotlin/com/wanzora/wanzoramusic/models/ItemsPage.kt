// ItemsPage.kt

package com.wanzora.wanzoramusic.models

import com.wanzora.wanzoramusic.module.catalog.CatalogItem

data class ItemsPage(
    val items: List<CatalogItem>,
    val continuation: String?,
)

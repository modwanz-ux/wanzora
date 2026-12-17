// ContextExt.kt

package com.wanzora.wanzoramusic.extensions

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.wanzora.wanzoramusic.module.catalog.hasYouTubeAuthCookie
import com.wanzora.wanzoramusic.constants.InnerTubeCookieKey
import com.wanzora.wanzoramusic.constants.YtmSyncKey
import com.wanzora.wanzoramusic.utils.dataStore
import com.wanzora.wanzoramusic.utils.get
import kotlinx.coroutines.runBlocking

fun Context.isSyncEnabled(): Boolean {
    return runBlocking {
        dataStore.get(YtmSyncKey, true) && isUserLoggedIn()
    }
}

fun Context.isUserLoggedIn(): Boolean {
    return runBlocking {
        val cookie = dataStore[InnerTubeCookieKey] ?: ""
        hasYouTubeAuthCookie(cookie) && isInternetConnected()
    }
}

fun Context.isInternetConnected(): Boolean {
    val connectivityManager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val networkCapabilities = connectivityManager.getNetworkCapabilities(connectivityManager.activeNetwork)
    return networkCapabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) ?: false
}

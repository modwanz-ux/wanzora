// proves to mochy's official server that this is an official build using the same native pass as the module store

package com.wanzora.wanzoramusic.social

import android.content.Context
import com.wanzora.wanzoramusic.constants.SimulateForkKey
import com.wanzora.wanzoramusic.modules.browser.StoreSignature
import com.wanzora.wanzoramusic.utils.dataStore
import com.wanzora.wanzoramusic.utils.get
import okhttp3.Request

internal object OfficialApp {
    const val UnofficialCode = "unofficial_build"

    fun isAllowed(context: Context): Boolean =
        StoreSignature.isOfficial(context) && !context.dataStore.get(SimulateForkKey, false)

    fun sign(context: Context, method: String, path: String, extra: String = ""): Pair<String, String>? {
        if (!isAllowed(context)) return null
        return StoreSignature.sign(context, method, path, extra)
    }

    // attaches the native time and hmac signature headers, or returns null when this build isn't official
    fun signRequest(context: Context, builder: Request.Builder, method: String, path: String, extra: String = ""): Request? {
        val (time, sig) = sign(context, method, path, extra) ?: return null
        return builder
            .header("X-Wanzora-Time", time)
            .header("X-Wanzora-Sign", sig)
            .build()
    }
}

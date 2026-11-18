package com.stint.app

import android.app.Application
import android.content.pm.ApplicationInfo
import com.stint.core.network.client.StintNetworkConfig
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class StintApplication : Application() {
    override fun onCreate() {
        super.onCreate()

        // OkHttp cache for provider responses (Cache-Control aware): saves quota and data.
        StintNetworkConfig.httpCacheDir = java.io.File(cacheDir, "http")

        // Cleartext dev relay (emulator host) is only reachable in debuggable builds, where the
        // debug-only network security config also permits it. Release builds never use it.
        StintNetworkConfig.allowLocalRelay =
            (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
    }
}

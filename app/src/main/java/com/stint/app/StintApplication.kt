package com.stint.app

import android.app.Application
import android.content.pm.ApplicationInfo
import com.stint.core.database.StintDatabase
import com.stint.core.network.client.StintNetworkConfig

class StintApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        StintDatabase.initialize(this)

        // Cleartext dev relay (emulator host) is only reachable in debuggable builds, where the
        // debug-only network security config also permits it. Release builds never use it.
        StintNetworkConfig.allowLocalRelay =
            (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
    }
}

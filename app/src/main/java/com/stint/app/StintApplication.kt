package com.stint.app

import android.app.Application
import com.stint.core.database.StintDatabase

class StintApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        StintDatabase.initialize(this)
    }
}

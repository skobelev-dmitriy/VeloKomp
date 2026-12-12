package com.velokomp

import android.app.Application
import com.velokomp.data.RideStore
import com.velokomp.data.Settings
import org.osmdroid.config.Configuration

class VeloApp : Application() {
    lateinit var store: RideStore
        private set
    lateinit var settings: Settings
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        store = RideStore(this)
        settings = Settings(this)
        Configuration.getInstance().apply {
            userAgentValue = packageName
            osmdroidBasePath = cacheDir.resolve("osmdroid")
            osmdroidTileCache = cacheDir.resolve("osmdroid/tiles")
        }
    }

    companion object {
        lateinit var instance: VeloApp
            private set
    }
}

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
            // Tiles live in filesDir, not cacheDir, so Android does not wipe them when storage is low.
            // Tiles of the usual road are downloaded once and then reused offline for a long time.
            osmdroidBasePath = filesDir.resolve("osmdroid")
            osmdroidTileCache = filesDir.resolve("osmdroid/tiles")
            expirationExtendedDuration = 60L * 24 * 3600 * 1000 // keep tiles 60 days longer than OSM asks
            tileFileSystemCacheMaxBytes = 300L * 1024 * 1024
            tileFileSystemCacheTrimBytes = 250L * 1024 * 1024
        }
        com.velokomp.service.RideService.recoverOrphan(this)
    }

    companion object {
        lateinit var instance: VeloApp
            private set
    }
}

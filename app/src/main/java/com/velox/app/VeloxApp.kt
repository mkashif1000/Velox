package com.velox.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.velox.app.data.LocalFolderScanner
import com.velox.app.data.MetadataCacheStore
import com.velox.app.data.MetadataSearchService
import com.velox.app.data.PreferencesRepository
import com.velox.app.data.VeloxDatabase
import com.velox.app.download.DownloadManagerEngine
import com.velox.app.download.LocalStreamProxy
import com.velox.app.update.AppUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class VeloxApp : Application() {

    companion object {
        const val CHANNEL_DOWNLOADS = "velox_downloads"
    }

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var database: VeloxDatabase
        private set

    lateinit var preferences: PreferencesRepository
        private set

    lateinit var okHttpClient: OkHttpClient
        private set

    lateinit var downloadEngine: DownloadManagerEngine
        private set

    lateinit var streamProxy: LocalStreamProxy
        private set

    lateinit var metadataService: MetadataSearchService
        private set

    lateinit var metadataCache: MetadataCacheStore
        private set

    lateinit var folderScanner: LocalFolderScanner
        private set

    lateinit var appUpdater: AppUpdater
        private set

    override fun onCreate() {
        super.onCreate()

        createNotificationChannels()

        // High-throughput OkHttp dispatcher (default maxRequestsPerHost is only 5)
        val dispatcher = Dispatcher().apply {
            maxRequests = 64
            maxRequestsPerHost = 16
        }

        okHttpClient = OkHttpClient.Builder()
            .dispatcher(dispatcher)
            .connectionPool(ConnectionPool(20, 5, TimeUnit.MINUTES))
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()

        database = VeloxDatabase.getInstance(this)
        preferences = PreferencesRepository(this)
        downloadEngine = DownloadManagerEngine(this, database.downloadDao(), okHttpClient)
        streamProxy = LocalStreamProxy(database.downloadDao(), downloadEngine, okHttpClient)
        streamProxy.start()
        metadataService = MetadataSearchService(okHttpClient)
        metadataCache = MetadataCacheStore(this)
        folderScanner = LocalFolderScanner(this, database.downloadDao(), metadataService)
        appUpdater = AppUpdater(this, okHttpClient)
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_DOWNLOADS,
                "Active Downloads",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Progress notifications for sequential video downloads"
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }
}

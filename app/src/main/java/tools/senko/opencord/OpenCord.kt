package tools.senko.opencord

import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.gif.AnimatedImageDecoder
import coil3.memory.MemoryCache
import coil3.request.crossfade
import okio.Path.Companion.toOkioPath

import android.app.Application
import tools.senko.opencord.util.CrashLog
import tools.senko.opencord.util.GatewayStats
import tools.senko.opencord.di.*
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class OpenCord : Application(), SingletonImageLoader.Factory {

    /** One image loader for the whole app, so every image shares the memory and disk caches */
    override fun newImageLoader(context: PlatformContext): ImageLoader {
        return ImageLoader.Builder(context)
            .components {
                add(AnimatedImageDecoder.Factory())
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache").toOkioPath())
                    .maxSizeBytes(256L * 1024 * 1024)
                    .build()
            }
            .crossfade(true)
            .build()
    }

    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
        GatewayStats.install(this)

        startKoin {
            androidContext(this@OpenCord)
            modules(
                gatewayModule,
                httpModule,
                managerModule,
                serviceModule,
                simpleAstModule,
                viewModelModule,
                loggerModule,
                providerModule,
                databaseModule,
                storeModule,
            )
        }
    }
}

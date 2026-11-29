package tools.senko.opencord

import android.app.Application
import tools.senko.opencord.di.*
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class OpenCord : Application() {

    override fun onCreate() {
        super.onCreate()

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

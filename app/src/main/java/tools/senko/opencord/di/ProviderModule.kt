package tools.senko.opencord.di

import tools.senko.opencord.provider.DeviceTelemetryProvider
import tools.senko.opencord.provider.PropertyProvider
import tools.senko.opencord.provider.PropertyProviderImpl
import tools.senko.opencord.provider.TelemetryProvider
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

val providerModule = module {
    singleOf(::DeviceTelemetryProvider) bind TelemetryProvider::class
    singleOf(::PropertyProviderImpl) bind PropertyProvider::class
}

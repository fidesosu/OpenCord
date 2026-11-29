package tools.senko.opencord.di

import tools.senko.opencord.rest.service.DiscordApiService
import tools.senko.opencord.rest.service.DiscordApiServiceImpl
import tools.senko.opencord.rest.service.DiscordAuthService
import tools.senko.opencord.rest.service.DiscordAuthServiceImpl
import org.koin.core.qualifier.named
import org.koin.dsl.module

val serviceModule = module {
    single<DiscordAuthService> {
        DiscordAuthServiceImpl(
            client = get(named("authHttp")),
        )
    }
    single<DiscordApiService> {
        DiscordApiServiceImpl(
            client = get(named("apiHttp")),
        )
    }
}

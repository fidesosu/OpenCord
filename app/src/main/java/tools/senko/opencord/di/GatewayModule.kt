package tools.senko.opencord.di

import tools.senko.opencord.gateway.DiscordGateway
import tools.senko.opencord.gateway.DiscordGatewayImpl
import org.koin.core.qualifier.named
import org.koin.dsl.module

val gatewayModule = module {
    single<DiscordGateway> {
        DiscordGatewayImpl(
            client = get(named("gatewayHttp")),
            json = get(),
            accountManager = get(),
            propertyProvider = get(),
            logger = get(),
            network = get(),
        )
    }
}

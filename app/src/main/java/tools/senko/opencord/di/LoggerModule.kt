package tools.senko.opencord.di

import tools.senko.opencord.util.Logger
import tools.senko.opencord.util.LoggerImpl
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

val loggerModule = module {
    singleOf(::LoggerImpl) bind Logger::class
}

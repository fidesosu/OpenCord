package tools.senko.opencord.di

import io.ktor.client.plugins.HttpTimeout
import tools.senko.opencord.BuildConfig
import tools.senko.opencord.manager.AccountCookieManager
import tools.senko.opencord.manager.AccountManager
import tools.senko.opencord.provider.PropertyProvider
import tools.senko.opencord.provider.TelemetryProvider
import tools.senko.opencord.util.DiscordLocale
import io.ktor.client.*
import io.ktor.client.engine.*
import io.ktor.client.engine.okhttp.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.plugins.cookies.*
import io.ktor.client.plugins.logging.*
import io.ktor.client.plugins.websocket.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.util.*
import io.ktor.websocket.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.koin.core.module.dsl.singleOf
import org.koin.core.qualifier.named
import org.koin.dsl.module

private typealias OCLogger = tools.senko.opencord.util.Logger
private typealias KtorLogger = Logger

val HttpHeaders.XSuperProperties: String
    get() = "X-Super-Properties"
val HttpHeaders.XDiscordLocale: String
    get() = "X-Discord-Locale"

val httpModule = module {
    fun provideJson(): Json {
        return Json {
            ignoreUnknownKeys = true
        }
    }

    fun <T : HttpClientEngineConfig> HttpClientConfig<T>.installLogging(logger: OCLogger) {
        if (!BuildConfig.DEBUG) return

        install(Logging) {
            level = LogLevel.BODY
            sanitizeHeader { header ->
                header == HttpHeaders.Authorization ||
                    header == HttpHeaders.Cookie ||
                    header == HttpHeaders.SetCookie
            }
            this.logger = object : KtorLogger {
                override fun log(message: String) {
                    logger.debug("HTTP", message)
                }
            }
        }
    }

    fun <T : HttpClientEngineConfig> HttpClientConfig<T>.installRetry() {
        install(HttpRequestRetry) {
            maxRetries = 5
            // 429: rate limited; Discord says how long to wait in Retry-After
            retryIf { _, res -> res.status.value == 429 || res.status.value in (500 until 600) }
            retryOnExceptionIf { _, error ->
                error is HttpRequestTimeoutException
            }
            delayMillis(respectRetryAfterHeader = true) { retryCount ->
                retryCount * 2000L
            }
        }
    }

    fun OkHttpConfig.addStripKtorHeadersInterceptor() {
        addInterceptor { chain ->
            val request = chain.request()
            val requestBuilder = request
                .newBuilder()
                .removeHeader(HttpHeaders.Accept)
                .removeHeader(HttpHeaders.AcceptCharset)

            chain.proceed(requestBuilder.build())
        }
    }

    fun provideAuthClient(
        json: Json,
        logger: OCLogger,
        telemetryProvider: TelemetryProvider,
        propertyProvider: PropertyProvider,
    ): HttpClient {
        val superProperties = json.encodeToString(propertyProvider.xSuperProperties).encodeBase64()
        val locale = DiscordLocale.getSystemDiscordLocale()

        return HttpClient(OkHttp) {
            defaultRequest {
                contentType(ContentType.Application.Json)
                userAgent(telemetryProvider.userAgent)
                header(HttpHeaders.AcceptLanguage, telemetryProvider.systemLocale)
                header(HttpHeaders.XDiscordLocale, locale)
                header(HttpHeaders.XSuperProperties, superProperties)
            }

            install(ContentNegotiation) {
                json(json)
            }

            installRetry()
            installLogging(logger)

            engine {
                addStripKtorHeadersInterceptor()
            }
        }
    }

    fun provideApiClient(
        json: Json,
        logger: OCLogger,
        accountManager: AccountManager,
        accountCookies: AccountCookieManager,
        telemetryProvider: TelemetryProvider,
        propertyProvider: PropertyProvider,
    ): HttpClient {
        return HttpClient(OkHttp) {
            val superProperties = json
                .encodeToString(propertyProvider.xSuperProperties)
                .encodeBase64()

            defaultRequest {
                contentType(ContentType.Application.Json)
                userAgent(telemetryProvider.userAgent)
                header(HttpHeaders.Authorization, accountManager.currentAccountToken)
                header(HttpHeaders.AcceptLanguage, telemetryProvider.systemLocale)
                header(HttpHeaders.XDiscordLocale, accountManager.locale ?: DiscordLocale.getSystemDiscordLocale())
                header(HttpHeaders.XSuperProperties, superProperties)
            }

            install(ContentNegotiation) {
                json(json)
            }

            install(HttpCookies) {
                storage = accountCookies
            }

            installRetry()
            installLogging(logger)

            engine {
                addStripKtorHeadersInterceptor()
            }
        }
    }

    fun provideGatewayClient(
        logger: OCLogger,
        accountCookies: AccountCookieManager,
    ): HttpClient {
        return HttpClient(OkHttp) {
            defaultRequest {
                header(HttpHeaders.AcceptEncoding, "gzip")
            }

            // Payloads are compressed by Discord itself (compress=zlib-stream in the gateway
            // URL, inflated in DiscordGateway), so no WebSocket extensions are needed
            install(WebSockets)

            install(HttpCookies) {
                storage = accountCookies
            }

            installRetry()
            installLogging(logger)

            engine {
                addStripKtorHeadersInterceptor()
            }
        }
    }

    singleOf(::provideJson)
    singleOf(::provideAuthClient) {
        qualifier = named("authHttp")
    }
    singleOf(::provideApiClient) {
        qualifier = named("apiHttp")
    }
    // Uploads files to the signed cloud storage URLs Discord hands out; deliberately without
    // Discord's headers (token, super properties), which must never go to another host
    single(named("uploadHttp")) {
        HttpClient(OkHttp) {
            install(HttpTimeout) {
                requestTimeoutMillis = 10 * 60 * 1000L
            }
        }
    }
    singleOf(::provideGatewayClient) {
        qualifier = named("gatewayHttp")
    }
}

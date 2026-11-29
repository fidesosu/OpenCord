package tools.senko.opencord.rest.service

import tools.senko.opencord.BuildConfig
import tools.senko.opencord.rest.body.LoginBody
import tools.senko.opencord.rest.body.TwoFactorBody
import tools.senko.opencord.rest.models.ApiExperiments
import tools.senko.opencord.rest.models.login.ApiLogin
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.request.*
import io.ktor.http.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val HttpHeaders.XFingerprint: String
    get() = "X-Fingerprint"

/** A solved captcha, sent back with the request that asked for it */
data class CaptchaSolution(
    val key: String,
    val rqToken: String?,
    val sessionId: String?,
)

interface DiscordAuthService {
    suspend fun getFingerprint(): Pair<String, List<Cookie>>

    suspend fun login(
        body: LoginBody,
        existingCookies: List<Cookie>?,
        xFingerprint: String,
        captcha: CaptchaSolution? = null,
    ): ApiLogin

    suspend fun verifyTwoFactor(
        body: TwoFactorBody,
        existingCookies: List<Cookie>?,
        xFingerprint: String,
        captcha: CaptchaSolution? = null,
    ): ApiLogin
}

class DiscordAuthServiceImpl(
    private val client: HttpClient
) : DiscordAuthService {
    override suspend fun getFingerprint(): Pair<String, List<Cookie>> {
        return withContext(Dispatchers.IO) {
            val response = client.get(getExperimentsUrl())
            val data = response.body<ApiExperiments>()
            val fixedCookies = response.setCookie().map { cookie ->
                if (cookie.domain !== null) {
                    cookie
                } else cookie.copy(
                    domain = BASE_DOMAIN,
                )
            }

            data.fingerprint to fixedCookies
        }
    }

    override suspend fun login(
        body: LoginBody,
        existingCookies: List<Cookie>?,
        xFingerprint: String,
        captcha: CaptchaSolution?,
    ): ApiLogin {
        return withContext(Dispatchers.IO) {
            client.post(getLoginUrl()) {
                setBody(body)
                setCookies(existingCookies)
                header(HttpHeaders.XFingerprint, xFingerprint)
                setCaptcha(captcha)
            }.body()
        }
    }

    override suspend fun verifyTwoFactor(
        body: TwoFactorBody,
        existingCookies: List<Cookie>?,
        xFingerprint: String,
        captcha: CaptchaSolution?,
    ): ApiLogin {
        return withContext(Dispatchers.IO) {
            client.post(getTwoFactorUrl()) {
                setBody(body)
                setCookies(existingCookies)
                header(HttpHeaders.XFingerprint, xFingerprint)
                setCaptcha(captcha)
            }.body()
        }
    }

    private fun HttpRequestBuilder.setCaptcha(captcha: CaptchaSolution?) {
        if (captcha == null) return
        header("X-Captcha-Key", captcha.key)
        captcha.rqToken?.let { header("X-Captcha-Rqtoken", it) }
        captcha.sessionId?.let { header("X-Captcha-Session-Id", it) }
    }

    private fun HttpRequestBuilder.setCookies(cookies: List<Cookie>?) {
        if (!cookies.isNullOrEmpty()) {
            val stringCookies = cookies.joinToString("; ") {
                renderCookieHeader(it)
            }
            header(HttpHeaders.Cookie, stringCookies)
        }
    }

    private companion object {
        const val BASE = BuildConfig.URL_API
        val BASE_DOMAIN = Url(BASE).host

        fun getLoginUrl(): String {
            return "$BASE/auth/login"
        }

        fun getTwoFactorUrl(): String {
            return "$BASE/auth/mfa/totp"
        }

        fun getExperimentsUrl(): String {
            return "$BASE/experiments"
        }
    }
}

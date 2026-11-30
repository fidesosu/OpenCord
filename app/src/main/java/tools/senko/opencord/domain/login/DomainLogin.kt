package tools.senko.opencord.domain.login

import androidx.compose.runtime.Immutable
import tools.senko.opencord.rest.models.login.ApiLogin

@Immutable
sealed interface DomainLogin {
    @Immutable
    data class Login(
        val token: String,
        val mfa: Boolean,
        val locale: String,
        val theme: String,
    ) : DomainLogin

    @Immutable
    data class Captcha(
        val siteKey: String,
        val rqData: String?,
        val rqToken: String?,
        val sessionId: String?,
    ) : DomainLogin

    @Immutable
    data class TwoFactorAuth(val ticket: String) : DomainLogin

    @Immutable
    object Error : DomainLogin
}

fun ApiLogin.toDomain(): DomainLogin {
    return when {
        ticket != null -> {
            DomainLogin.TwoFactorAuth(
                ticket = ticket,
            )
        }
        captchaSiteKey != null -> {
            DomainLogin.Captcha(
                siteKey = captchaSiteKey,
                rqData = captchaRqData,
                rqToken = captchaRqToken,
                sessionId = captchaSessionId,
            )
        }
        token != null -> {
            DomainLogin.Login(
                token = token,
                mfa = mfa,
                theme = userSettings?.theme ?: "dark",
                locale = userSettings?.locale ?: "en-US",
            )
        }
        else -> DomainLogin.Error
    }
}

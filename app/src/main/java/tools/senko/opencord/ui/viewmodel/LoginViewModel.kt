package tools.senko.opencord.ui.viewmodel

import tools.senko.opencord.manager.AccountSwitcher

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import tools.senko.opencord.db.database.AccountDatabase
import tools.senko.opencord.db.entity.EntityAccount
import tools.senko.opencord.domain.login.DomainLogin
import tools.senko.opencord.domain.login.toDomain
import tools.senko.opencord.manager.AccountManager
import tools.senko.opencord.manager.ActivityManager
import tools.senko.opencord.rest.body.LoginBody
import tools.senko.opencord.rest.body.TwoFactorBody
import tools.senko.opencord.rest.service.CaptchaSolution
import tools.senko.opencord.rest.service.DiscordAuthService
import tools.senko.opencord.ui.AppActivity
import tools.senko.opencord.util.throttle
import io.ktor.http.*
import io.ktor.util.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Stable
class LoginViewModel(
    private val api: DiscordAuthService,
    private val accountManager: AccountManager,
    private val accountDatabase: AccountDatabase,
    private val activityManager: ActivityManager,
    private val accountSwitcher: AccountSwitcher,
) : ViewModel() {
    private var mfaTicket: String? = null
    private var fingerprint: String? = null
    private var cookies: List<Cookie>? = null

    var isLoading by mutableStateOf(false)
        private set

    var username by mutableStateOf("")
        private set
    var password by mutableStateOf("")
        private set
    var mfaCode by mutableStateOf("")
        private set

    /** The captcha Discord asked for, shown until it's solved or dismissed */
    var captchaChallenge by mutableStateOf<DomainLogin.Captcha?>(null)
        private set

    /** Repeats the request that asked for the captcha, now with its solution */
    private var retryWithCaptcha: ((CaptchaSolution) -> Unit)? = null
    var showMfa by mutableStateOf(false)
        private set

    var usernameError by mutableStateOf(false)
        private set
    var passwordError by mutableStateOf(false)
        private set
    var mfaError by mutableStateOf(false)
        private set

    val login: (CaptchaSolution?) -> Unit = throttle(1000L, viewModelScope) { captcha: CaptchaSolution? ->
        captchaChallenge = null

        if (username.isEmpty()) {
            usernameError = true
            return@throttle
        }

        if (password.isEmpty()) {
            passwordError = true
            return@throttle
        }

        viewModelScope.launch {
            try {
                val fingerprint = getFingerprint()

                val response = api.login(
                    LoginBody(
                        login = username,
                        password = password,
                        undelete = false,
                    ),
                    existingCookies = cookies,
                    xFingerprint = fingerprint,
                    captcha = captcha,
                ).toDomain()

                when (response) {
                    is DomainLogin.Login -> {
                        finishLogin(response.token, response.locale)
                    }
                    is DomainLogin.TwoFactorAuth -> {
                        mfaTicket = response.ticket
                        showMfa = true
                    }
                    is DomainLogin.Captcha -> {
                        retryWithCaptcha = { this@LoginViewModel.login(it) }
                        captchaChallenge = response
                    }
                    is DomainLogin.Error -> {
                        usernameError = true
                        passwordError = true
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    val verify2fa: (CaptchaSolution?) -> Unit = throttle(1000L, viewModelScope) { captcha: CaptchaSolution? ->
        captchaChallenge = null

        if (mfaCode.isEmpty()) {
            mfaError = true
            return@throttle
        }

        showMfa = false

        if (fingerprint == null || mfaTicket == null) {
            mfaCode = ""
            mfaTicket = null
            return@throttle
        }

        viewModelScope.launch {
            try {
                val response = api.verifyTwoFactor(
                    TwoFactorBody(
                        code = mfaCode,
                        ticket = mfaTicket!!,
                    ),
                    cookies,
                    fingerprint!!,
                    captcha,
                ).toDomain()

                when (response) {
                    is DomainLogin.Login -> {
                        finishLogin(response.token, response.locale)
                    }
                    is DomainLogin.TwoFactorAuth -> {
                        error("double mfa")
                    }
                    is DomainLogin.Captcha -> {
                        showMfa = true
                        retryWithCaptcha = { this@LoginViewModel.verify2fa(it) }
                        captchaChallenge = response
                    }
                    is DomainLogin.Error -> {
                        mfaError = true
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun onCaptchaSolved(token: String) {
        val challenge = captchaChallenge ?: return
        val retry = retryWithCaptcha ?: return
        captchaChallenge = null
        retryWithCaptcha = null
        retry(CaptchaSolution(token, challenge.rqToken, challenge.sessionId))
    }

    fun onCaptchaFailed() {
        captchaChallenge = null
        retryWithCaptcha = null
    }

    private suspend fun finishLogin(token: String, locale: String) {
        val stringCookies = cookies?.joinToString(",") {
            renderSetCookieHeader(it).encodeBase64()
        }

        withContext(Dispatchers.IO) {
            val account = EntityAccount(
                token = token,
                cookies = stringCookies,
                fingerprint = fingerprint,
                locale = locale,
            )

            accountDatabase.accounts().insertAccount(account)
        }

        username = ""
        password = ""
        showMfa = false
        mfaTicket = null
        fingerprint = null
        cookies = null

        accountSwitcher.switchTo(token)
    }

    private suspend fun getFingerprint(): String {
        return this.fingerprint ?: api.getFingerprint().let { (fingerprint, cookies) ->
            this.fingerprint = fingerprint
            this.cookies = cookies

            fingerprint
        }
    }

    fun updateUsername(newUsername: String) {
        username = newUsername
        usernameError = false
        cookies = null
        fingerprint = null
    }

    fun updatePassword(newPassword: String) {
        password = newPassword
        passwordError = false
        cookies = null
        fingerprint = null
    }

    fun updateMfaCode(newMFACode: String) {
        mfaCode = newMFACode
    }

    fun dismissMfa() {
        showMfa = false
        mfaCode = ""
    }
}

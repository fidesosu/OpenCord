package tools.senko.opencord.rest.models.login

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ApiLogin(
    @SerialName("token")
    val token: String? = null,

    @SerialName("mfa")
    val mfa: Boolean = false,

    @SerialName("user_settings")
    val userSettings: ApiLoginUserSettings? = null,

    @SerialName("captcha_sitekey")
    val captchaSiteKey: String? = null,

    @SerialName("captcha_rqdata")
    val captchaRqData: String? = null,

    @SerialName("captcha_rqtoken")
    val captchaRqToken: String? = null,

    @SerialName("captcha_session_id")
    val captchaSessionId: String? = null,

    @SerialName("ticket")
    val ticket: String? = null,
)

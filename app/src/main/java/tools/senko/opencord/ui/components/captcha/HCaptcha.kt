package tools.senko.opencord.ui.components.captcha

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.hcaptcha.sdk.HCaptcha
import com.hcaptcha.sdk.HCaptchaConfig
import com.hcaptcha.sdk.HCaptchaError
import tools.senko.opencord.domain.login.DomainLogin

/**
 * Shows the captcha Discord asked for. Discord picks the site key and adds
 * request data (rqdata) for each challenge, so the client is set up per challenge.
 */
@Composable
fun HCaptcha(
    challenge: DomainLogin.Captcha,
    onSuccess: (token: String) -> Unit,
    onFailure: (HCaptchaError, code: Int) -> Unit,
) {
    val activity = LocalContext.current as Activity
    val currentOnSuccess by rememberUpdatedState(onSuccess)
    val currentOnFailure by rememberUpdatedState(onFailure)

    DisposableEffect(challenge) {
        val config = HCaptchaConfig.builder()
            .siteKey(challenge.siteKey)
            .apply { challenge.rqData?.let { rqdata(it) } }
            .build()

        val captcha = HCaptcha.getClient(activity).setup(config)
        captcha
            .addOnSuccessListener { currentOnSuccess(it.tokenResult) }
            .addOnFailureListener { currentOnFailure(it.hCaptchaError, it.statusCode) }
        captcha.verifyWithHCaptcha()

        onDispose { captcha.reset() }
    }
}

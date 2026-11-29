package tools.senko.opencord.rest.body

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class LoginBody(
    @SerialName("login")
    val login: String,

    @SerialName("password")
    val password: String,

    @SerialName("undelete")
    val undelete: Boolean,

    @SerialName("login_source")
    @EncodeDefault
    val loginSource: String? = null,

    @SerialName("gift_code_sku_id")
    @EncodeDefault
    val giftCodeSkuId: String? = null,
)

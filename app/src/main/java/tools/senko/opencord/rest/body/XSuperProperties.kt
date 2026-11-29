package tools.senko.opencord.rest.body

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The client properties, sent base64-encoded in the X-Super-Properties header
 * and as-is in the gateway's Identify payload.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class XSuperProperties(
    @SerialName("os")
    val os: String,

    @SerialName("browser")
    val browser: String,

    @SerialName("device")
    val device: String,

    @SerialName("system_locale")
    val systemLocale: String,

    @SerialName("has_client_mods")
    @EncodeDefault
    val hasClientMods: Boolean = false,

    @SerialName("client_version")
    val clientVersion: String,

    @SerialName("release_channel")
    val releaseChannel: String,

    @SerialName("device_vendor_id")
    val deviceVendorId: String,

    @SerialName("design_id")
    @EncodeDefault
    val designId: Int = 2,

    @SerialName("browser_user_agent")
    @EncodeDefault
    val browserUserAgent: String = "",

    @SerialName("browser_version")
    @EncodeDefault
    val browserVersion: String = "",

    @SerialName("os_version")
    val osVersion: String,

    @SerialName("client_build_number")
    val clientBuildNumber: Int,

    @SerialName("client_event_source")
    @EncodeDefault
    val clientEventSource: String? = null,

    @SerialName("client_launch_id")
    val clientLaunchId: String,

    @SerialName("client_heartbeat_session_id")
    val clientHeartbeatSessionId: String,

    @SerialName("client_app_state")
    @EncodeDefault
    val clientAppState: String = "active",
)

package tools.senko.opencord.provider

import tools.senko.opencord.rest.body.XSuperProperties

interface PropertyProvider {
    val xSuperProperties: XSuperProperties
}

class PropertyProviderImpl(
    telemetryProvider: TelemetryProvider
) : PropertyProvider {
    override val xSuperProperties: XSuperProperties =
        XSuperProperties(
            os = telemetryProvider.os,
            browser = telemetryProvider.browser,
            device = telemetryProvider.deviceName,
            systemLocale = telemetryProvider.systemLocale,
            clientVersion = telemetryProvider.clientBuildVersion,
            releaseChannel = telemetryProvider.releaseChannel,
            deviceVendorId = telemetryProvider.deviceVendorId,
            osVersion = telemetryProvider.osVersion,
            clientBuildNumber = telemetryProvider.clientBuildCode,
            clientLaunchId = telemetryProvider.clientLaunchId,
            clientHeartbeatSessionId = telemetryProvider.clientHeartbeatSessionId,
        )
}

package org.rsmod.game.ui

public enum class ClientOs(public val columnValue: String, public val metricId: Int) {
    UNKNOWN("unknown", 0),
    WINDOWS("windows", 1),
    MAC("mac", 2),
    LINUX("linux", 3),
    ANDROID("android", 4),
    IOS("ios", 5);

    public companion object {
        private const val HOST_OS_WINDOWS = 1
        private const val HOST_OS_MAC = 2
        private const val HOST_OS_LINUX = 3

        /**
         * The browser client names its os after the prefix in `deviceName` ("web-mobile:android");
         * the desktop client leaves that blank and reports [hostOsType] instead.
         */
        public fun fromLoginBlock(deviceName: String, hostOsType: Int): ClientOs {
            val webClient =
                deviceName.startsWith(ClientPlatform.WEB_MOBILE_PREFIX) ||
                    deviceName.startsWith(ClientPlatform.WEB_PREFIX)
            if (webClient) {
                val os = deviceName.substringAfter(':', missingDelimiterValue = "")
                return entries.firstOrNull { it.columnValue == os } ?: UNKNOWN
            }
            return when (hostOsType) {
                HOST_OS_WINDOWS -> WINDOWS
                HOST_OS_MAC -> MAC
                HOST_OS_LINUX -> LINUX
                else -> UNKNOWN
            }
        }
    }
}

public fun clientMetricSubject(platform: ClientPlatform, os: ClientOs): Int =
    (platform.metricId * 100) + os.metricId

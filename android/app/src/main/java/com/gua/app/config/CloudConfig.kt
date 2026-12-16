package com.gua.app.config

import com.gua.app.BuildConfig

data class CloudConfig(
    val artcAppId: String = BuildConfig.GUA_ARTC_APP_ID,
    val artcAppKey: String = BuildConfig.GUA_ARTC_APP_KEY,
    val livePushDomain: String = BuildConfig.GUA_LIVE_PUSH_DOMAIN,
    val livePlayDomain: String = BuildConfig.GUA_LIVE_PLAY_DOMAIN,
    val liveAppName: String = BuildConfig.GUA_LIVE_APP_NAME.ifBlank { "gua" },
    val liveAuthKey: String = BuildConfig.GUA_LIVE_AUTH_KEY,
    val ossEndpoint: String = BuildConfig.GUA_OSS_ENDPOINT,
    val ossBucket: String = BuildConfig.GUA_OSS_BUCKET,
    val ossAccessKeyId: String = BuildConfig.GUA_OSS_ACCESS_KEY_ID,
    val ossAccessKeySecret: String = BuildConfig.GUA_OSS_ACCESS_KEY_SECRET,
    val ossPublicBaseUrl: String = BuildConfig.GUA_OSS_PUBLIC_BASE_URL
) {
    val isArtcConfigured: Boolean
        get() = artcAppId.isNotBlank() && artcAppKey.isNotBlank()

    val isLiveConfigured: Boolean
        get() = livePushDomain.isNotBlank() && livePlayDomain.isNotBlank() && liveAuthKey.isNotBlank()

    val isOssConfigured: Boolean
        get() = ossEndpoint.isNotBlank() && ossBucket.isNotBlank() &&
            ossAccessKeyId.isNotBlank() && ossAccessKeySecret.isNotBlank()
}

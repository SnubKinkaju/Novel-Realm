package com.novelrealm.mobile.feature.settings.advanced

import com.novelrealm.mobile.core.designsystem.notice.NrNotice
import com.novelrealm.mobile.core.sitenetwork.dns.DohProvider

/**
 * Mihon's network settings: the DNS over HTTPS provider, none when null, the user agent the sites see, the member's own
 * when [customUserAgent], and whether the requests to the sites are logged, with the notices of what was just done.
 */
internal data class AdvancedSettingsUiState(
    val doh: DohProvider? = null,
    val userAgent: String = "",
    val customUserAgent: Boolean = false,
    val verboseLogging: Boolean = false,
    val notices: List<NrNotice> = emptyList(),
)

package com.novelrealm.mobile.feature.profile.report

import kotlinx.serialization.Serializable

@Serializable
data class ReportMemberRoute(val userId: Long, val pseudo: String)

data class ReportMemberNavigation(val onBack: () -> Unit)

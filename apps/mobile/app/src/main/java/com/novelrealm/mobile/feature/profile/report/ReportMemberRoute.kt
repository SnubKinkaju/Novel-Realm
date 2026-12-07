package com.novelrealm.mobile.feature.profile.report

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data class ReportMemberRoute(val userId: Long, val pseudo: String) : NavKey

data class ReportMemberNavigation(val onBack: () -> Unit)

package com.novelrealm.mobile.core.designsystem.choice

data class NrChoice<T>(val id: T, val label: String, val count: Long? = null, val enabled: Boolean = true)

data class NrChoiceGroup<T>(val options: List<NrChoice<T>>, val selected: T)

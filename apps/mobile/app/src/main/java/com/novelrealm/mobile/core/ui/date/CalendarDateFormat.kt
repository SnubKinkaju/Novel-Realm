package com.novelrealm.mobile.core.ui.date

import java.time.format.DateTimeFormatter
import java.util.Locale

enum class CalendarDateFormat(val pattern: String?) {
    SYSTEM(null), SHORT("dd/MM"), NUMERIC("dd/MM/yyyy"), ISO("yyyy-MM-dd"), LONG("d MMMM yyyy");

    fun formatter(system: DateTimeFormatter): DateTimeFormatter =
        pattern?.let { DateTimeFormatter.ofPattern(it, Locale.FRENCH) } ?: system

    companion object {
        internal const val STORAGE = "novelrealm_prefs"
        internal const val KEY = "calendar_date_format"

        fun stored(value: String?) = entries.firstOrNull { it.name == value } ?: SYSTEM
    }
}

package com.novelrealm.mobile.core.data.source.filter

import kotlinx.serialization.Serializable

/**
 * One choice of a filter as a theme file gives it: [label], the key of a [FilterLabel] or else the site's own text,
 * and [value], what the site takes.
 */
@Serializable
data class FilterOption(val label: String, val value: String)

/** The choices of the filters of a theme, `filters` in a theme file, which a site file may change. */
@Serializable
data class ThemeFilterOptions(
    val orderBy: List<FilterOption> = emptyList(),
    val status: List<FilterOption> = emptyList(),
    val adult: List<FilterOption> = emptyList(),
    val genreCondition: List<FilterOption> = emptyList(),
)

/** A select of [options], showing their labels, whose [selectedValue] is the value of the choice made. */
open class OptionSelect(name: String, private val options: List<FilterOption>, state: Int = 0) :
    Filter.Select<String>(name, options.map(FilterOption::label).toTypedArray(), state) {

    fun selectedValue(): String = options.getOrNull(state)?.value.orEmpty()
}

/** A check box for one option, ticked to send its [value]. */
open class OptionCheckBox(name: String, val value: String) : Filter.CheckBox(name)

/** A group of check boxes, one per option; [checkedValues] are the values of those ticked. */
open class OptionGroup(name: String, options: List<FilterOption>) :
    Filter.Group<OptionCheckBox>(name, options.map { OptionCheckBox(it.label, it.value) }) {

    fun checkedValues(): List<String> = state.filter { it.state }.map(OptionCheckBox::value)
}

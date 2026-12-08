// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.gesture

internal fun <Id> selectedRange(ids: List<Id>, current: Collection<Id>, id: Id, extend: Boolean): List<Id> {
    val target = ids.indexOf(id)

    return when {
        target < 0 -> current.toList()
        id in current -> current.filterNot { it == id }
        !extend || current.isEmpty() -> current + id
        else -> {
            val selected = current.toMutableSet()
            val first = ids.indexOfFirst { it in selected }
            val edge = if (first < 0) target else target.coerceIn(first, ids.indexOfLast { it in selected })
            selected.addAll(ids.subList(minOf(edge, target), maxOf(edge, target) + 1))
            selected.toList()
        }
    }
}

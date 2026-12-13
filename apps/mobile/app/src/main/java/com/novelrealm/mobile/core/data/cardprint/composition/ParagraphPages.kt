package com.novelrealm.mobile.core.data.cardprint.composition

internal fun paragraphPages(words: CardWords, layout: CardLayout, pageLabel: (Int, Int) -> String): List<IntRange> {
    if (words.body.length > CARD_LIMIT || "\n\n" !in words.body) return emptyList()

    val ends = Regex("\n\n").findAll(words.body).map { it.range.first }.toList() + words.body.length
    val ranges = mutableListOf<IntRange>()
    val detail = words.details + "\n" + pageLabel(ends.size, ends.size)
    var start = 0
    var previous = 0

    for (end in ends) {
        val candidate = words.copy(body = words.body.substring(start, end), details = detail)

        if (!layout.fit(candidate).fits && previous > start) {
            ranges += start until previous
            start = previous + 2
        }

        previous = end
    }

    if (start < words.body.length) ranges += start until words.body.length

    return ranges.takeIf { group ->
        group.size > 1 && group.all { layout.fit(words.copy(body = words.body.substring(it), details = detail)).fits }
    }.orEmpty()
}

package com.novelrealm.mobile.core.ui.emoji

import java.text.Normalizer

/**
 * The emojis of the full picker, behind the "+" of the reactions.
 *
 * A hand-kept list because Android offers no emoji picker to open outside a text field, and a picker library would
 * impose a dependency and a style of its own. It aims at reactions to a reading, not at all of Unicode, and it is
 * searched through a few French keywords per emoji rather than by endless scrolling.
 */
object EmojiCatalog {

    data class Category(val label: String, val emojis: List<String>)

    /**
     * The quick reaction bar. It must stay equal to the API's `QUICK_EMOJIS`, order included: the order is the display
     * order, so that an emoji keeps its place when the counts move.
     */
    val QUICK = listOf("❤️", "😂", "🤯", "😭", "🔥", "😱")

    val CATEGORIES: List<Category> = listOf(
        Category(
            "Sourires",
            listOf(
                "😀", "😃", "😄", "😁", "😆", "😅", "😂", "🤣", "🙂", "🙃",
                "😉", "😊", "😇", "🥰", "😍", "🤩", "😘", "😗", "😚", "😋",
                "😛", "😜", "🤪", "😝", "🤗", "🤭", "🤫", "🤔", "🤨", "😐",
                "😑", "😶", "😏", "😒", "🙄", "😬", "😮‍💨", "😌", "😔", "😴",
                "😪", "🤤", "😷", "🤒", "🤕", "🤢", "🤮", "🥵", "🥶", "🥴",
                "😵", "🤯", "🥳", "🥺", "😎", "🤓", "🧐",
            ),
        ),
        Category(
            "Peines",
            listOf(
                "😕", "😟", "🙁", "☹️", "😮", "😯", "😲", "😳", "🥱", "😦",
                "😧", "😨", "😰", "😥", "😢", "😭", "😱", "😖", "😣", "😞",
                "😓", "😩", "😫", "😤", "😡", "😠", "🤬", "😈", "👿", "💀",
                "☠️", "💩", "🤡", "👻", "👽", "🤖",
            ),
        ),
        Category(
            "Gestes",
            listOf(
                "👍", "👎", "👌", "🤌", "🤏", "✌️", "🤞", "🤟", "🤘", "🤙",
                "👈", "👉", "👆", "👇", "☝️", "👋", "🤚", "🖐️", "✋", "🖖",
                "👏", "🙌", "👐", "🤲", "🙏", "🤝", "💪", "🦾", "✍️", "💅",
                "👀", "🫡", "🫢", "🫣", "🫰", "🫶",
            ),
        ),
        Category(
            "Cœurs",
            listOf(
                "❤️", "🧡", "💛", "💚", "💙", "💜", "🖤", "🤍", "🤎", "💔",
                "❣️", "💕", "💞", "💓", "💗", "💖", "💘", "💝", "💟", "❤️‍🔥",
                "💯", "💢", "💥", "💫", "💦", "💨", "🕳️", "💬", "🗯️", "💤",
            ),
        ),
        Category(
            "Symboles",
            listOf(
                "🔥", "⭐", "🌟", "✨", "⚡", "☀️", "🌈", "☁️", "❄️", "🌙",
                "🎉", "🎊", "🎈", "🎁", "🏆", "🥇", "🎯", "✅", "❌", "❓",
                "❗", "‼️", "⁉️", "💡", "🔔", "🚀", "👑", "💎", "🎵", "🎶",
            ),
        ),
        Category(
            "Nature",
            listOf(
                "🐶", "🐱", "🦊", "🐻", "🐼", "🐨", "🦁", "🐯", "🐸", "🐵",
                "🐔", "🐧", "🦅", "🦆", "🦉", "🐺", "🐗", "🐴", "🦄", "🐝",
                "🦋", "🐢", "🐍", "🐙", "🦑", "🐬", "🐳", "🐟", "🌵", "🌸",
                "🌹", "🌻", "🍀", "🍄", "🌍", "🌊",
            ),
        ),
        Category(
            "À table",
            listOf(
                "🍏", "🍎", "🍊", "🍋", "🍌", "🍉", "🍇", "🍓", "🍑", "🍍",
                "🥑", "🍅", "🌶️", "🌽", "🍔", "🍟", "🍕", "🌮", "🌯", "🍜",
                "🍣", "🍰", "🎂", "🍪", "🍫", "🍩", "☕", "🍺", "🍷", "🥂",
            ),
        ),
    )

    private val keywords: Map<String, List<String>> = mapOf(
        "😂" to listOf("rire", "mdr", "lol", "drole", "pleure de rire"),
        "🤣" to listOf("rire", "mdr", "roule", "explose"),
        "❤️" to listOf("coeur", "amour", "adore", "rouge"),
        "🥰" to listOf("amour", "coeur", "adorable"),
        "😍" to listOf("amour", "yeux", "coeur", "adore"),
        "🔥" to listOf("feu", "chaud", "flamme", "genial", "envoie"),
        "🤯" to listOf("choc", "explose", "retournement", "mind blown"),
        "😱" to listOf("peur", "cri", "choc", "glacant", "horreur"),
        "😭" to listOf("pleure", "triste", "larmes", "brise"),
        "😢" to listOf("pleure", "triste", "larme"),
        "👍" to listOf("pouce", "ok", "bien", "d'accord", "oui"),
        "👎" to listOf("pouce", "non", "mauvais", "pas d'accord"),
        "🙏" to listOf("merci", "priere", "svp", "supplie"),
        "👏" to listOf("bravo", "applaudir", "applaudissement"),
        "💯" to listOf("cent", "parfait", "total", "100"),
        "💀" to listOf("mort", "crane", "mdr", "tue"),
        "👀" to listOf("yeux", "regarde", "voir", "attention"),
        "🎉" to listOf("fete", "bravo", "celebration", "cotillon"),
        "🚀" to listOf("fusee", "rapide", "decolle", "espace"),
        "👑" to listOf("couronne", "roi", "reine", "boss"),
        "✅" to listOf("valide", "coche", "ok", "fait", "vrai"),
        "❌" to listOf("faux", "non", "croix", "erreur"),
        "🤔" to listOf("reflexion", "pense", "hmm", "doute"),
        "😎" to listOf("cool", "lunettes", "classe"),
        "🥳" to listOf("fete", "anniversaire", "celebration"),
        "🐶" to listOf("chien", "toutou", "animal"),
        "🐱" to listOf("chat", "minou", "animal"),
        "🦄" to listOf("licorne", "magie"),
        "🍕" to listOf("pizza", "manger", "nourriture"),
        "☕" to listOf("cafe", "boisson", "the"),
        "⭐" to listOf("etoile", "favori", "note"),
        "✨" to listOf("etincelle", "brille", "magie", "propre"),
        "⚡" to listOf("eclair", "foudre", "rapide", "electrique"),
        "🌈" to listOf("arc en ciel", "couleur"),
    )

    private val allEmojis: List<String> = CATEGORIES.flatMap { it.emojis }.distinct()

    private val combiningMarks = Regex("\\p{Mn}+")

    /**
     * The emojis whose keywords contain [rawQuery], ignoring case and accents, or that are the pasted glyph itself. A
     * blank query finds nothing, so that the picker shows its categories instead.
     */
    fun search(rawQuery: String): List<String> {
        val query = normalize(rawQuery)

        if (query.isBlank()) return emptyList()

        val glyph = rawQuery.trim()

        return allEmojis.filter { emoji ->
            emoji == glyph || keywords[emoji].orEmpty().any { keyword -> normalize(keyword).contains(query) }
        }
    }

    private fun normalize(text: String): String {
        val decomposed = Normalizer.normalize(text.trim().lowercase(), Normalizer.Form.NFD)

        return decomposed.replace(combiningMarks, "")
    }
}

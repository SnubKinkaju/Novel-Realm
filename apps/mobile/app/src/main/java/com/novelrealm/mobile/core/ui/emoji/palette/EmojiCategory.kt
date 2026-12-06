package com.novelrealm.mobile.core.ui.emoji.palette

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.EmojiFlags
import androidx.compose.material.icons.outlined.EmojiFoodBeverage
import androidx.compose.material.icons.outlined.EmojiNature
import androidx.compose.material.icons.outlined.EmojiObjects
import androidx.compose.material.icons.outlined.EmojiPeople
import androidx.compose.material.icons.outlined.EmojiSymbols
import androidx.compose.material.icons.outlined.EmojiTransportation
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.ui.graphics.vector.ImageVector

/** The tabs of the picker: the reader's frequent emoji, then Unicode's groups in their order. */
enum class EmojiCategory(val label: String, val icon: ImageVector) {
    Frequent("Fréquents", Icons.Outlined.Schedule),
    Smileys("Smileys et émotions", Icons.Outlined.EmojiEmotions),
    People("Personnes", Icons.Outlined.EmojiPeople),
    Nature("Animaux et nature", Icons.Outlined.EmojiNature),
    Food("Nourriture et boissons", Icons.Outlined.EmojiFoodBeverage),
    Travel("Voyages et lieux", Icons.Outlined.EmojiTransportation),
    Activities("Activités", Icons.Outlined.EmojiEvents),
    Objects("Objets", Icons.Outlined.EmojiObjects),
    Symbols("Symboles", Icons.Outlined.EmojiSymbols),
    Flags("Drapeaux", Icons.Outlined.EmojiFlags),
}

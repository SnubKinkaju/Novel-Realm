package com.novelrealm.mobile.core.ui.emoji.palette

import androidx.annotation.StringRes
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
import com.novelrealm.mobile.R

/** The tabs of the picker: the reader's frequent emoji, then Unicode's groups in their order. */
enum class EmojiCategory(@param:StringRes val label: Int, val icon: ImageVector) {
    Frequent(R.string.ui_emoji_frequently_used_label, Icons.Outlined.Schedule),
    Smileys(R.string.ui_emoji_smileys_and_emotions_label, Icons.Outlined.EmojiEmotions),
    People(R.string.ui_emoji_people_label, Icons.Outlined.EmojiPeople),
    Nature(R.string.ui_emoji_animals_and_nature_label, Icons.Outlined.EmojiNature),
    Food(R.string.ui_emoji_food_and_drink_label, Icons.Outlined.EmojiFoodBeverage),
    Travel(R.string.ui_emoji_travel_and_places_label, Icons.Outlined.EmojiTransportation),
    Activities(R.string.ui_emoji_activities_label, Icons.Outlined.EmojiEvents),
    Objects(R.string.ui_emoji_objects_label, Icons.Outlined.EmojiObjects),
    Symbols(R.string.ui_emoji_symbols_label, Icons.Outlined.EmojiSymbols),
    Flags(R.string.ui_emoji_flags_label, Icons.Outlined.EmojiFlags),
}

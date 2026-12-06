// Adapted from Mihon (https://github.com/mihonapp/mihon), Apache License 2.0.
package com.novelrealm.mobile.core.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Typography = Typography()

val Typography.header: TextStyle
    @Composable @ReadOnlyComposable get() = bodyMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.SemiBold)

// A timeline row reads in one size, as X's does: its hierarchy comes from weight and colour, never from size.
private val POST_SIZE = 15.sp
private val POST_LINE = 20.sp
private val FOCUS_SIZE = 17.sp
private val FOCUS_LINE = 24.sp
private val FOCUS_NAME_LINE = 22.sp

/** The words, the time and « Afficher plus » of a post in a timeline. */
val Typography.post: TextStyle
    get() = bodyLarge.copy(fontSize = POST_SIZE, lineHeight = POST_LINE, fontWeight = FontWeight.Normal,
        letterSpacing = 0.sp)

/** The name of a post's author in a timeline and on a reply. */
val Typography.postName: TextStyle get() = post.copy(fontWeight = FontWeight.SemiBold)

/** The words of the post a page is about, and the composer's field. */
val Typography.postFocus: TextStyle
    get() = bodyLarge.copy(fontSize = FOCUS_SIZE, lineHeight = FOCUS_LINE, fontWeight = FontWeight.Normal,
        letterSpacing = 0.sp)

/** The name of the author of the post a page is about. */
val Typography.postFocusName: TextStyle
    get() = postFocus.copy(lineHeight = FOCUS_NAME_LINE, fontWeight = FontWeight.SemiBold)

package fixture

import androidx.compose.material3.*
import androidx.compose.material.icons.filled.Book
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.core.designsystem.button.NrButton

fun TextButton(content: () -> Unit) = content()

fun book() {
    // Button(8.dp) is an example inside a comment.
    /* start /* nested */ 9.dp */
    TextButton { }
    NrButton(spec, onClick)

    val sample = """Color.White and 10.dp"""
}

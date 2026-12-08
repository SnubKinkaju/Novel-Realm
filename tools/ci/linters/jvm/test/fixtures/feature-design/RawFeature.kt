package fixture

import androidx.compose.material3.Button as Submit
import androidx.compose.material3.*
import androidx.compose.ui.unit.dp as step
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.Color as Ink
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.res.colorResource

fun book(width: Int) {
    Submit(
        onClick = {},
    ) { }

    OutlinedButton(onClick = {}) {}
    androidx.compose.material3.pulltorefresh.PullToRefreshBox()

    val gap = (-48).step
    val variable = (width / 2).step
    val size = Dp(width.toFloat())
    val shade = Ink(0xFF010203)
    val white = Ink.White
    val resource = colorResource(42)
    val radius = RoundedCornerShape(size)
    val text = "sample ${width.step} / 8.step"
}

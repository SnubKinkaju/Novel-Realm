package com.novelrealm.mobile.feature.reader.quote.motion

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import com.novelrealm.mobile.core.designsystem.color.NrPigment
import com.novelrealm.mobile.core.designsystem.spacing.NrReadingGeometry
import com.novelrealm.mobile.core.designsystem.theme.NrAppearance
import com.novelrealm.mobile.core.designsystem.theme.materialAppearance

private val SideDepth = NrReadingGeometry.glowSide
private val BottomDepth = NrReadingGeometry.glowBottom
private val TopDepth = NrReadingGeometry.glowTop
private val BloomStart = NrReadingGeometry.bloomStart
private val BloomEnd = NrReadingGeometry.bloomEnd
private const val EDGE_ALPHA = 0.85f
private const val TOP_ALPHA = 0.45f
private const val BLOOM_ALPHA = 0.2f

private const val FEATHER = 0.45f

private const val DRIFT = 0.7f
private const val LIGHTEN = 0.45f

private class GlowEdges(size: Size, side: Float, bottom: Float, top: Float) {
    val left = Brush.horizontalGradient(falloff(EDGE_ALPHA), startX = 0f, endX = side)
    val right = Brush.horizontalGradient(falloff(EDGE_ALPHA), startX = size.width, endX = size.width - side)
    val bottom = Brush.verticalGradient(falloff(EDGE_ALPHA), startY = size.height, endY = size.height - bottom)
    val top = Brush.verticalGradient(falloff(TOP_ALPHA), startY = 0f, endY = top)
    val sideSize = Size(side, size.height)
    val bottomSize = Size(size.width, bottom)
    val topSize = Size(size.width, top)
}

private val FalloffShares = listOf(1f, 0.4f, 0.1f, 0f)

private fun falloff(alpha: Float): List<Color> = FalloffShares.map { NrPigment.white.copy(alpha = alpha * it) }


@Composable
internal fun SelectionGlow(motion: QuoteMotion, bloomAt: () -> Offset?, modifier: Modifier = Modifier,
    owner: NrAppearance = materialAppearance()) {
    val colors = owner.colors
    val accent = colors.accentFill
    val deep = colors.accentInk
    val light = lerp(accent, NrPigment.white, LIGHTEN)

    Spacer(
        modifier
            .graphicsLayer {
                alpha = motion.glow.value.coerceIn(0f, 1f)
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .drawWithCache {
                val edges = GlowEdges(size, SideDepth.toPx(), BottomDepth.toPx(), TopDepth.toPx())
                val colors = Brush.linearGradient(
                    colors = listOf(deep, accent, light, accent, deep),
                    start = Offset(0f, size.height),
                    end = Offset(size.width, size.height / 2),
                    tileMode = TileMode.Mirror,
                )

                val feather = size.height * FEATHER
                val mask = Brush.verticalGradient(listOf(NrPigment.transparent, NrPigment.black),
                    startY = 0f, endY = feather)
                val bloom = BloomStart.toPx() to BloomEnd.toPx()

                onDrawBehind {
                    val rise = motion.rise.value

                    val drift = (1f - rise) * size.width * DRIFT

                    drawEdges(edges)
                    translate(left = drift) {
                        drawRect(colors, topLeft = Offset(-drift, 0f), size = size, blendMode = BlendMode.SrcIn)
                    }

                    if (rise < 1f) {
                        val front = (size.height + feather) * (1f - rise)
                        val edge = front - feather

                        translate(top = edge) {
                            drawRect(mask, topLeft = Offset(0f, -edge), size = size, blendMode = BlendMode.DstIn)
                        }
                    }

                    val spread = motion.bloom.value

                    if (spread < 1f) bloomAt()?.let { drawBloom(spread, it, bloom, accent) }
                }
            },
    )
}

private fun DrawScope.drawEdges(edges: GlowEdges) {
    drawRect(edges.left, size = edges.sideSize)
    drawRect(edges.right, topLeft = Offset(size.width - edges.sideSize.width, 0f), size = edges.sideSize)
    drawRect(edges.bottom, topLeft = Offset(0f, size.height - edges.bottomSize.height), size = edges.bottomSize)
    drawRect(edges.top, size = edges.topSize)
}

private fun DrawScope.drawBloom(progress: Float, center: Offset, radii: Pair<Float, Float>, color: Color) {
    val radius = radii.first + (radii.second - radii.first) * progress
    val brush = Brush.radialGradient(
        colors = listOf(color.copy(alpha = BLOOM_ALPHA * (1f - progress)), NrPigment.transparent),
        center = center,
        radius = radius,
    )

    drawCircle(brush, radius, center)
}

// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, app/src/main/java/eu/kanade/presentation/manga/components/MarkdownRender.kt
// and descriptionAnnotator of components/MangaInfoHeader.kt.
// Modified for Novel Realm: the kit's spacing and icons; the images never loaded, each shown as a link with its icon
// and its text, as Mihon's description does when its images are off, so no Coil transformer is needed; the end of a
// line kept as a line break, the notes being typed as plain text.
package com.novelrealm.mobile.core.ui.markdown

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.Dp
import com.mikepenz.markdown.compose.LocalBulletListHandler
import com.mikepenz.markdown.compose.Markdown
import com.mikepenz.markdown.compose.components.markdownComponents
import com.mikepenz.markdown.compose.elements.MarkdownBulletList
import com.mikepenz.markdown.compose.elements.MarkdownDivider
import com.mikepenz.markdown.compose.elements.MarkdownOrderedList
import com.mikepenz.markdown.compose.elements.MarkdownTable
import com.mikepenz.markdown.compose.elements.MarkdownTableHeader
import com.mikepenz.markdown.compose.elements.MarkdownTableRow
import com.mikepenz.markdown.compose.elements.MarkdownText
import com.mikepenz.markdown.compose.elements.listDepth
import com.mikepenz.markdown.model.DefaultMarkdownColors
import com.mikepenz.markdown.model.DefaultMarkdownInlineContent
import com.mikepenz.markdown.model.DefaultMarkdownTypography
import com.mikepenz.markdown.model.MarkdownAlertPadding
import com.mikepenz.markdown.model.MarkdownAnnotator
import com.mikepenz.markdown.model.MarkdownColors
import com.mikepenz.markdown.model.MarkdownPadding
import com.mikepenz.markdown.model.MarkdownTypography
import com.mikepenz.markdown.model.NoOpImageTransformerImpl
import com.mikepenz.markdown.model.markdownAlertPadding
import com.mikepenz.markdown.model.markdownAnnotator
import com.mikepenz.markdown.model.markdownAnnotatorConfig
import com.mikepenz.markdown.model.parseMarkdown
import com.mikepenz.markdown.utils.getUnescapedTextInNode
import com.novelrealm.mobile.core.designsystem.icon.NrIcon
import com.novelrealm.mobile.core.designsystem.icon.NrIconSpec
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.MarkdownTokenTypes
import org.intellij.markdown.MarkdownTokenTypes.Companion.HTML_TAG
import org.intellij.markdown.ast.findChildOfType
import org.intellij.markdown.flavours.commonmark.CommonMarkFlavourDescriptor
import org.intellij.markdown.flavours.commonmark.CommonMarkMarkerProcessor
import org.intellij.markdown.flavours.gfm.table.GitHubTableMarkerProvider
import org.intellij.markdown.parser.MarkerProcessor
import org.intellij.markdown.parser.MarkerProcessorFactory
import org.intellij.markdown.parser.ProductionHolder
import org.intellij.markdown.parser.constraints.CommonMarkdownConstraints
import org.intellij.markdown.parser.constraints.MarkdownConstraints
import org.intellij.markdown.parser.markerblocks.MarkerBlockProvider
import org.intellij.markdown.parser.markerblocks.providers.AtxHeaderProvider
import org.intellij.markdown.parser.markerblocks.providers.BlockQuoteProvider
import org.intellij.markdown.parser.markerblocks.providers.CodeBlockProvider
import org.intellij.markdown.parser.markerblocks.providers.CodeFenceProvider
import org.intellij.markdown.parser.markerblocks.providers.HorizontalRuleProvider
import org.intellij.markdown.parser.markerblocks.providers.ListMarkerProvider
import org.intellij.markdown.parser.markerblocks.providers.SetextHeaderProvider

private const val INLINE_IMAGE_TAG = "MARKDOWN_INLINE_IMAGE"
private const val IMAGE_ICON_SCALE = 1.25
private const val CODE_ALPHA = 0.1f
private const val TABLE_ALPHA = 0.05f
private val BULLETS = listOf("•", "◦", "▸", "▹")
private val DISALLOWED_TYPES = arrayOf(HTML_TAG)

/**
 * Mihon's Markdown, as its notes and its descriptions show it: CommonMark without HTML blocks and reference links,
 * with GitHub's tables; an HTML tag shown as written, an image as a link to it.
 */
@Composable
fun MarkdownRender(content: String, modifier: Modifier = Modifier) {
    val link = markdownLinkStyle().toSpanStyle()

    Markdown(
        // rememberMarkdownState parses again in the background even when it already parsed immediately, and its
        // new result recomposes the whole content a second time
        state = remember(content) { parseMarkdown(content = content, flavour = SimpleMarkdownFlavourDescriptor) },
        annotator = remember(link) { imagesAsLinks(link) },
        colors = markdownColors(),
        typography = markdownTypography(),
        padding = markdownPadding,
        components = markdownComponents,
        imageTransformer = remember { NoOpImageTransformerImpl() },
        inlineContent = markdownInlineContent(),
        modifier = modifier,
    )
}

private fun imagesAsLinks(linkStyle: SpanStyle): MarkdownAnnotator = markdownAnnotator(
    annotate = { content, child ->
        if (child.type == MarkdownElementTypes.IMAGE) {
            val inlineLink = child.findChildOfType(MarkdownElementTypes.INLINE_LINK)
            val url = inlineLink?.findChildOfType(MarkdownElementTypes.LINK_DESTINATION)
                ?.getUnescapedTextInNode(content)
                ?: inlineLink?.findChildOfType(MarkdownElementTypes.AUTOLINK)
                    ?.findChildOfType(MarkdownTokenTypes.AUTOLINK)
                    ?.getUnescapedTextInNode(content)
                ?: return@markdownAnnotator false
            val textNode = inlineLink?.findChildOfType(MarkdownElementTypes.LINK_TITLE)
                ?: inlineLink?.findChildOfType(MarkdownElementTypes.LINK_TEXT)
            val altText = textNode?.findChildOfType(MarkdownTokenTypes.TEXT)?.getUnescapedTextInNode(content).orEmpty()

            withLink(LinkAnnotation.Url(url = url)) {
                pushStyle(linkStyle)
                appendInlineContent(INLINE_IMAGE_TAG)
                append(altText)
                pop()
            }

            return@markdownAnnotator true
        }

        if (child.type in DISALLOWED_TYPES) {
            append(content.substring(child.startOffset, child.endOffset))

            return@markdownAnnotator true
        }

        false
    },
    config = markdownAnnotatorConfig(eolAsNewLine = true),
)

@Composable
@ReadOnlyComposable
private fun markdownColors(): MarkdownColors {
    val codeBackground = MaterialTheme.colorScheme.onSurface.copy(alpha = CODE_ALPHA)

    return DefaultMarkdownColors(
        text = MaterialTheme.colorScheme.onSurface,
        codeBackground = codeBackground,
        inlineCodeBackground = codeBackground,
        dividerColor = MaterialTheme.colorScheme.outlineVariant,
        tableBackground = MaterialTheme.colorScheme.onSurface.copy(alpha = TABLE_ALPHA),
        highlightText = MaterialTheme.colorScheme.onSecondaryContainer,
        highlightBackground = MaterialTheme.colorScheme.secondaryContainer,
    )
}

@Composable
@ReadOnlyComposable
private fun markdownLinkStyle() = MaterialTheme.typography.bodyMedium.copy(
    color = MaterialTheme.colorScheme.primary,
    fontWeight = FontWeight.Bold,
)

@Composable
@ReadOnlyComposable
private fun markdownTypography(): MarkdownTypography {
    val link = markdownLinkStyle()
    val typography = MaterialTheme.typography
    val body = typography.bodyMedium

    return DefaultMarkdownTypography(
        h1 = typography.headlineMedium,
        h2 = typography.headlineSmall,
        h3 = typography.titleLarge,
        h4 = typography.titleMedium,
        h5 = typography.titleSmall,
        h6 = typography.bodyLarge,
        text = body,
        code = body.copy(fontFamily = FontFamily.Monospace),
        inlineCode = body.copy(fontFamily = FontFamily.Monospace),
        quote = body.plus(SpanStyle(fontStyle = FontStyle.Italic)),
        paragraph = body,
        ordered = body,
        bullet = body,
        list = body,
        textLink = TextLinkStyles(style = link.toSpanStyle()),
        table = body,
    )
}

private val markdownPadding = object : MarkdownPadding {
    override val alert: MarkdownAlertPadding = markdownAlertPadding()
    override val block: Dp = NrSpace.hair
    override val blockQuote: PaddingValues = PaddingValues(horizontal = NrSpace.lg, vertical = NrSpace.none)
    override val blockQuoteBar: PaddingValues.Absolute = PaddingValues.Absolute(
        left = NrSpace.xs,
        top = NrSpace.hair,
        right = NrSpace.xs,
        bottom = NrSpace.hair,
    )

    override val blockQuoteText: PaddingValues = PaddingValues(vertical = NrSpace.xs)
    override val codeBlock: PaddingValues = PaddingValues(NrSpace.sm)
    override val list: Dp = NrSpace.none
    override val listIndent: Dp = NrSpace.sm
    override val listItemBottom: Dp = NrSpace.none
    override val listItemTop: Dp = NrSpace.none
}

private val markdownComponents = markdownComponents(
    horizontalRule = {
        MarkdownDivider(modifier = Modifier.padding(vertical = NrSpace.xs).fillMaxWidth())
    },
    orderedList = { ol ->
        Column(modifier = Modifier.padding(start = NrSpace.sm)) {
            MarkdownOrderedList(
                content = ol.content,
                node = ol.node,
                style = ol.typography.ordered,
                depth = ol.listDepth,
                markerModifier = { Modifier.alignBy(FirstBaseline) },
                listModifier = { Modifier.alignBy(FirstBaseline) },
            )
        }
    },
    unorderedList = { ul ->
        CompositionLocalProvider(
            LocalBulletListHandler provides { _, _, _, _, _ -> "${BULLETS[ul.listDepth % BULLETS.size]} " },
        ) {
            Column(modifier = Modifier.padding(start = NrSpace.sm)) {
                MarkdownBulletList(
                    content = ul.content,
                    node = ul.node,
                    style = ul.typography.bullet,
                    markerModifier = { Modifier.alignBy(FirstBaseline) },
                    listModifier = { Modifier.alignBy(FirstBaseline) },
                )
            }
        }
    },
    table = { t ->
        MarkdownTable(
            content = t.content,
            node = t.node,
            style = t.typography.text,
            headerBlock = { content, header, tableWidth, style ->
                MarkdownTableHeader(content = content, header = header, tableWidth = tableWidth, style = style,
                    maxLines = Int.MAX_VALUE)
            },
            rowBlock = { content, header, tableWidth, style ->
                MarkdownTableRow(content = content, header = header, tableWidth = tableWidth, style = style,
                    maxLines = Int.MAX_VALUE)
            },
        )
    },
    custom = { type, model ->
        if (type in DISALLOWED_TYPES) {
            MarkdownText(
                content = model.content.substring(model.node.startOffset, model.node.endOffset),
                node = model.node,
                style = model.typography.text,
            )
        }
    },
)

@Composable
@ReadOnlyComposable
private fun markdownInlineContent(): DefaultMarkdownInlineContent {
    val size = MaterialTheme.typography.bodyMedium.fontSize * IMAGE_ICON_SCALE

    return DefaultMarkdownInlineContent(
        inlineContent = mapOf(
            INLINE_IMAGE_TAG to InlineTextContent(
                placeholder = Placeholder(width = size, height = size,
                    placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter),
                children = {
                    NrIcon(NrIconSpec(Icons.Outlined.Image, null), tint = MaterialTheme.colorScheme.primary)
                },
            ),
        ),
    )
}

private object SimpleMarkdownFlavourDescriptor : CommonMarkFlavourDescriptor() {
    override val markerProcessorFactory: MarkerProcessorFactory = SimpleMarkdownProcessFactory
}

private object SimpleMarkdownProcessFactory : MarkerProcessorFactory {
    override fun createMarkerProcessor(productionHolder: ProductionHolder): MarkerProcessor<*> =
        SimpleMarkdownMarkerProcessor(productionHolder, CommonMarkdownConstraints.BASE)
}

/** Like `CommonMarkFlavour`, but with html blocks and reference links removed and table support added. */
private class SimpleMarkdownMarkerProcessor(
    productionHolder: ProductionHolder,
    constraints: MarkdownConstraints,
) : CommonMarkMarkerProcessor(productionHolder, constraints) {
    private val markerBlockProviders = listOf(
        CodeBlockProvider(),
        HorizontalRuleProvider(),
        CodeFenceProvider(),
        SetextHeaderProvider(),
        BlockQuoteProvider(),
        ListMarkerProvider(),
        AtxHeaderProvider(),
        GitHubTableMarkerProvider(),
    )

    override fun getMarkerBlockProviders(): List<MarkerBlockProvider<StateInfo>> = markerBlockProviders
}

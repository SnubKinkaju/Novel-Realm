package com.novelrealm.mobile.core.data.cardprint.composition

import android.content.res.AssetManager
import com.novelrealm.mobile.core.data.quotecard.CardTemplateId
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The templates of the cards and the measures they share, all lengths in pixels at a short side of 1080. */
@Serializable
internal data class CardCatalogue(
    val schemaVersion: Int,
    val defaultTemplate: String,
    val fallbackTemplate: String,
    val defaultFormat: String,
    val formats: Map<String, CardFormat>,
    val typography: CardTypography,
    val colors: CardColors,
    val contrast: Double,
    val palette: PaletteRecipe,
    val effects: Map<String, List<Float>>,
    val templates: List<CardTemplate>,
) {
    fun template(id: CardTemplateId): CardTemplate =
        templates.find { it.id == id.key } ?: templates.first { it.id == defaultTemplate }

    companion object {
        const val ASSET = "quote-cards/templates.json"
        private const val SCHEMA = 2

        fun read(content: String): CardCatalogue = Json.decodeFromString<CardCatalogue>(content).also { catalogue ->
            require(catalogue.schemaVersion == SCHEMA && catalogue.defaultFormat in catalogue.formats)
            require(catalogue.templates.all { it.layouts.keys == catalogue.formats.keys })
            require(catalogue.templates.any { it.id == catalogue.fallbackTemplate })
        }

        fun open(assets: AssetManager): CardCatalogue = assets.open(ASSET).bufferedReader().use { read(it.readText()) }
    }
}

@Serializable
internal data class CardFormat(val width: Int, val height: Int, val safeTop: Int, val safeBottom: Int)

@Serializable
internal data class CardTypography(
    val minimum: Int, val minimumLeading: Float, val title: Int, val credit: Int,
    val creditLeading: Float, val creditGap: Int, val bodyGap: Int, val ruleWidth: Int, val ruleHeight: Int,
    val wordmark: Int, val fade: Int,
)

@Serializable
internal data class CardColors(
    val paper: String,
    val ink: String,
    val night: String,
    val ivory: String,
    val accent: String,
    val markLight: String,
    val markDark: String,
)

@Serializable
internal data class PaletteRecipe(val grid: Int, val bits: Int, val minimumDistance: Int, val count: Int)

/**
 * One template. [picture] is `full`, `window` or `none`; [tintRole] says what the tint of a card colours: `veil`,
 * `panel`, `gradient`, `ink-gradient` or `paper`. A layout per format is `[left, top, right, bottom, inset, centre]`.
 */
@Serializable
internal data class CardTemplate(
    val id: String, val label: String, val picture: String, val focus: List<Float>,
    val blur: Int, val veil: List<Float>, val font: String, val weight: Int, val size: Int, val leading: Float,
    val align: String, val effect: String, val intensity: Int, val tintRole: String,
    val layouts: Map<String, List<Float>>,
) {
    val hasPicture: Boolean get() = picture != "none"
}

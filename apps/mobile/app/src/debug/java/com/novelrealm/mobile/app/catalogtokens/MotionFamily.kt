package com.novelrealm.mobile.app.catalogtokens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.novelrealm.mobile.app.catalog.CatalogFamily
import com.novelrealm.mobile.core.designsystem.button.NrButton
import com.novelrealm.mobile.core.designsystem.button.NrButtonSpec
import com.novelrealm.mobile.core.designsystem.motion.NrMotion
import com.novelrealm.mobile.core.designsystem.motion.enter
import com.novelrealm.mobile.core.designsystem.motion.exit
import com.novelrealm.mobile.core.designsystem.spacing.NrSpace
import com.novelrealm.mobile.core.designsystem.text.NrText
import com.novelrealm.mobile.core.designsystem.text.NrTextRole

internal val MotionFamily = CatalogFamily("Mouvement") {
    val motion = this.motion
    var next by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.padding(NrSpace.lg), verticalArrangement = Arrangement.spacedBy(NrSpace.lg)) {
        val label = when (motion) {
            NrMotion.Full -> "Mouvement complet"
            NrMotion.Reduced -> "Mouvement réduit"
            NrMotion.Instant -> "Sans animation"
        }

        NrText(NrTextRole.Label, label)
        AnimatedContent(next, transitionSpec = {
            val direction = if (targetState) 1 else -1
            motion.enter(direction) togetherWith motion.exit(direction)
        }, label = "chapter direction") { second ->
            NrText(NrTextRole.Headline, if (second) "Chapitre 13" else "Chapitre 12")
        }

        NrButton(NrButtonSpec(if (next) "Chapitre précédent" else "Chapitre suivant"), { next = !next }, owner =
            this@CatalogFamily)
    }
}

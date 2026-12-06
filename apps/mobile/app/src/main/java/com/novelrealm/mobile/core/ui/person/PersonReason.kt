package com.novelrealm.mobile.core.ui.person

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.novelrealm.mobile.core.designsystem.avatar.NrAvatarSize
import com.novelrealm.mobile.core.designsystem.avatar.NrOverlapSpec
import com.novelrealm.mobile.core.designsystem.avatar.NrOverlapStack
import com.novelrealm.mobile.core.designsystem.shape.NrShape
import com.novelrealm.mobile.core.ui.avatar.AvatarIdentity
import com.novelrealm.mobile.core.ui.avatar.UserAvatar
import com.novelrealm.mobile.core.ui.novel.CoverFrame
import com.novelrealm.mobile.core.ui.novel.NovelCover

data class NovelFace(val id: Long, val title: String, val coverUrl: String?)

/** Why a reader is suggested; [SharedNovels] and [FollowedBy] show up to three of [count]. */
sealed interface PersonReason {
    data class SharedNovels(val novels: List<NovelFace>, val count: Long) : PersonReason
    data class FollowedBy(val faces: List<PersonIdentity>, val count: Long) : PersonReason
    data object Active : PersonReason
}

private const val SHOWN = 3
private val CoverSize = DpSize(12.dp, 17.dp)
private val CoverOverlap = 4.dp
private val CoverCorner = RoundedCornerShape(2.dp)
private val MiniFace = 16.dp
private val MiniFaceOverlap = 6.dp
private val FaceOverlap = 8.dp

/**
 * The sentence of a reason, the title of a novel in italics; [capital] is false when it follows « Vous suit · » on the
 * same line.
 */
internal fun PersonReason.text(capital: Boolean = true): AnnotatedString = buildAnnotatedString {
    val lead: (String) -> String = { if (capital) it else it.replaceFirstChar(Char::lowercaseChar) }

    when (val reason = this@text) {
        is PersonReason.SharedNovels -> {
            val title = reason.novels.firstOrNull()?.title

            if (reason.count > 1 || title == null) append("${reason.count} romans en commun") else {
                append(lead("Lit aussi "))
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(title) }
            }
        }
        is PersonReason.FollowedBy -> append(lead(followedBy(reason)))
        PersonReason.Active -> append(lead("Actif ce mois-ci"))
    }
}

private fun followedBy(reason: PersonReason.FollowedBy): String {
    val first = reason.faces.firstOrNull()?.pseudo.orEmpty()
    val second = reason.faces.getOrNull(1)?.pseudo

    return when {
        reason.count <= 1 -> "Suivi par $first"
        reason.count == 2L && second != null -> "Suivi par $first et $second"
        reason.count == 2L -> "Suivi par $first et 1 autre"
        else -> "Suivi par $first et ${reason.count - 1} autres"
    }
}

/** The covers or the faces a reason shows before its sentence, small enough to sit in a line of text. */
@Composable
internal fun ReasonFaces(reason: PersonReason, modifier: Modifier = Modifier) {
    when (reason) {
        is PersonReason.SharedNovels -> reason.novels.take(SHOWN).takeIf { it.isNotEmpty() }?.let { novels ->
            NrOverlapStack(NrOverlapSpec(novels.size, CoverSize, CoverOverlap, CoverCorner), modifier) { index ->
                NovelCover(novels[index].coverUrl, null, Modifier.fillMaxSize(),
                    CoverFrame(shape = CoverCorner, fallbackTitle = novels[index].title))
            }
        }
        is PersonReason.FollowedBy -> reason.faces.take(SHOWN).takeIf { it.isNotEmpty() }?.let { faces ->
            val size = DpSize(MiniFace, MiniFace)

            NrOverlapStack(NrOverlapSpec(faces.size, size, MiniFaceOverlap, NrShape.circle), modifier) { index ->
                val face = faces[index]
                UserAvatar(AvatarIdentity(face.id, face.pseudo, face.avatarUrl), MiniFace)
            }
        }
        PersonReason.Active -> Unit
    }
}

/** Up to three overlapping faces, as « Suivi par … » shows them. */
@Composable
fun FaceStack(faces: List<PersonIdentity>, modifier: Modifier = Modifier) {
    val size = DpSize(NrAvatarSize.face, NrAvatarSize.face)

    NrOverlapStack(NrOverlapSpec(faces.size, size, FaceOverlap, NrShape.circle), modifier) { index ->
        val face = faces[index]
        UserAvatar(AvatarIdentity(face.id, face.pseudo, face.avatarUrl), NrAvatarSize.face)
    }
}

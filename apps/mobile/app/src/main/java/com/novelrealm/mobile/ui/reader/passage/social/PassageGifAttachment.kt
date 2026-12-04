package com.novelrealm.mobile.ui.reader.passage.social

import com.novelrealm.mobile.data.remote.dto.discussion.GifDto
import com.novelrealm.mobile.data.repository.discussion.GifRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The GIF of the draft and its picker. It edits its share of the state that [PassageSocialViewModel] owns. */
class PassageGifAttachment internal constructor(
    private val state: MutableStateFlow<PassageSocialUiState>,
    scope: CoroutineScope,
    gifRepository: GifRepository,
) {

    init {
        scope.launch {
            val available = gifRepository.isAvailable()
            state.update { it.copy(gifAvailable = available) }
        }
    }

    fun openPicker() = state.update { it.copy(gifPickerOpen = true) }

    fun closePicker() = state.update { it.copy(gifPickerOpen = false) }

    fun attach(gif: GifDto) = state.update { it.copy(attachedGif = gif, gifPickerOpen = false) }

    fun remove() = state.update { it.copy(attachedGif = null) }
}

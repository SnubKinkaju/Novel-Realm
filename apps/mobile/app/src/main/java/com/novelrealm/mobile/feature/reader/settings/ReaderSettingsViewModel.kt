package com.novelrealm.mobile.feature.reader.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.client.model.SocialPreferencesRequest
import com.novelrealm.client.model.SpoilerMode
import com.novelrealm.mobile.core.data.account.MemberRepository
import com.novelrealm.mobile.core.data.preferences.PreferencesStore
import com.novelrealm.mobile.core.data.preferences.ReaderPreferences
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MILLIS = 5_000L

/**
 * The reading comfort settings of Profile › Reading. The reader tunes the same ones from its own sheet: both go through
 * the same store, so the two screens agree without effort and the account receives the change like any other
 * preference. The spoiler setting lives with the member's social preferences, which the server's gate reads, so that
 * the web and the app agree.
 */
class ReaderSettingsViewModel(
    private val preferencesStore: PreferencesStore,
    private val members: MemberRepository,
) : ViewModel() {

    private var sequence = 0L
    private val reset = MutableStateFlow<Pair<Long, ReaderPreferences>?>(null)
    private val spoilers = MutableStateFlow<SpoilerMode?>(null)

    val uiState: StateFlow<ReaderSettingsUiState> =
        combine(preferencesStore.state, reset, spoilers) { prefs, previous, mode ->
            val resetId = previous?.first?.takeIf { prefs.reader == ReaderPreferences.DEFAULT }

            ReaderSettingsUiState(prefs.reader, resetId, mode)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = ReaderSettingsUiState(preferencesStore.state.value.reader),
        )

    init {
        viewModelScope.launch {
            (members.preferences() as? ApiResult.Success)?.let { spoilers.value = it.data.spoilers }
        }
    }

    fun onAction(action: ReaderSettingsAction) {
        when (action) {
            is ReaderSettingsAction.Update -> {
                reset.value = null
                preferencesStore.updateReader(action.transform)
            }
            ReaderSettingsAction.Reset -> {
                val previous = preferencesStore.state.value.reader

                if (previous != ReaderPreferences.DEFAULT) {
                    reset.value = ++sequence to previous
                    preferencesStore.resetReader()
                }
            }
            is ReaderSettingsAction.ResolveReset -> resolve(action)
            is ReaderSettingsAction.Spoilers -> chooseSpoilers(action.mode)
            ReaderSettingsAction.Back -> Unit
        }
    }

    /** Shows the choice at once, and the previous one back if the server refuses it. */
    private fun chooseSpoilers(mode: SpoilerMode) {
        val previous = spoilers.value ?: return

        spoilers.value = mode
        viewModelScope.launch {
            val result = members.updatePreferences(SocialPreferencesRequest(spoilers = mode))

            if (result is ApiResult.Error && spoilers.value == mode) spoilers.value = previous
        }
    }

    private fun resolve(action: ReaderSettingsAction.ResolveReset) {
        val entry = reset.value ?: return

        if (entry.first != action.id) return

        reset.value = null

        if (action.undo && preferencesStore.state.value.reader == ReaderPreferences.DEFAULT) {
            preferencesStore.updateReader { entry.second }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                ReaderSettingsViewModel(container.preferencesStore, container.memberRepository)
            }
        }
    }
}

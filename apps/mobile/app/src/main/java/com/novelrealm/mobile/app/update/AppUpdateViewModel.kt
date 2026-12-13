package com.novelrealm.mobile.app.update

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.novelrealm.mobile.core.data.release.ReleaseRepository
import com.novelrealm.mobile.core.data.release.ReleaseStore
import com.novelrealm.mobile.core.network.ApiResult
import com.novelrealm.mobile.core.ui.error.toUiText
import com.novelrealm.mobile.di.appContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Asks the server once, when the app starts, which release it runs, and offers it when it is newer than the app. The
 * APK is downloaded on request, then handed to the installer of Android, which checks that it carries the signature of
 * the installed app. A failed check stays silent: the app works without it.
 */
class AppUpdateViewModel(
    private val releaseRepository: ReleaseRepository,
    private val releaseStore: ReleaseStore,
) : ViewModel() {

    private val mutableState = MutableStateFlow(AppUpdateUiState())
    val uiState: StateFlow<AppUpdateUiState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            val latest = releaseRepository.latest()

            if (latest is ApiResult.Success) {
                val offer = updateOffer(
                    latest = latest.data,
                    installedVersion = releaseRepository.installedVersion,
                    dismissedVersion = releaseStore.dismissedVersion(),
                )

                mutableState.update { it.copy(offer = it.offer ?: offer) }
            }
        }
    }

    fun onAction(action: AppUpdateAction) {
        when (action) {
            AppUpdateAction.Download -> download()
            AppUpdateAction.Install -> mutableState.update { state ->
                state.copy(pendingInstall = (state.download as? UpdateDownload.Ready)?.apkPath)
            }

            AppUpdateAction.InstallerOpened -> mutableState.update { it.copy(pendingInstall = null) }
            AppUpdateAction.Check -> check()
            AppUpdateAction.Dismiss -> dismiss()
        }
    }

    private fun download() {
        val offer = mutableState.value.offer ?: return

        if (mutableState.value.download is UpdateDownload.Running) return

        mutableState.update { it.copy(download = UpdateDownload.Running(progress = null)) }
        viewModelScope.launch {
            val result = releaseRepository.downloadApk(offer.apkUrl, offer.version) { progress ->
                mutableState.update { it.copy(download = UpdateDownload.Running(progress)) }
            }

            mutableState.update { state ->
                when (result) {
                    is ApiResult.Success -> state.copy(
                        download = UpdateDownload.Ready(result.data.path),
                        pendingInstall = result.data.path,
                    )

                    is ApiResult.Error -> state.copy(download = UpdateDownload.Failed(result.toUiText()))
                }
            }
        }
    }

    private fun check() {
        if (mutableState.value.check == UpdateCheck.RUNNING) return

        mutableState.update { it.copy(check = UpdateCheck.RUNNING) }
        viewModelScope.launch {
            val latest = releaseRepository.latest()

            mutableState.update { state ->
                when (latest) {
                    is ApiResult.Success -> state.afterCheck(updateOffer(latest.data,
                        releaseRepository.installedVersion, dismissedVersion = null))

                    is ApiResult.Error -> state.copy(check = UpdateCheck.FAILED)
                }
            }
        }
    }

    private fun dismiss() {
        val offer = mutableState.value.offer ?: return

        if (offer.required) return

        releaseStore.dismiss(offer.version)
        mutableState.update { AppUpdateUiState() }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                AppUpdateViewModel(container.releaseRepository, container.releaseStore)
            }
        }
    }
}

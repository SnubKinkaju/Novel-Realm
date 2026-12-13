package com.novelrealm.mobile.core.data.language

import com.novelrealm.mobile.core.data.session.AccountKey
import com.novelrealm.mobile.core.data.session.SessionScoped
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

internal class MemberLanguageSync(
    private val scope: CoroutineScope,
    private val language: StateFlow<String>,
    private val synchronize: suspend (String) -> Unit,
) : SessionScoped {
    private var observation: Job? = null

    @Synchronized
    override fun onSessionStarted(account: AccountKey) {
        observation?.cancel()
        observation = scope.launch { language.collect(synchronize) }
    }

    @Synchronized
    override fun onSessionEnded() {
        observation?.cancel()
        observation = null
    }
}

package com.novelrealm.mobile.testing

import com.novelrealm.mobile.core.data.vault.TokenVault

/** A token vault held in memory, which counts its reads, for the tests of what keeps or reads the session token. */
class InMemoryTokenVault : TokenVault {

    private var token: String? = null

    var reads = 0
        private set

    override fun read(): String? {
        reads++

        return token
    }

    override fun write(token: String) {
        this.token = token
    }

    override fun clear() {
        token = null
    }
}

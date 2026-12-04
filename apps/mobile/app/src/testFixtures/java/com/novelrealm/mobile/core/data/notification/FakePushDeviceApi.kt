package com.novelrealm.mobile.core.data.notification

import com.novelrealm.client.api.PushDeviceApi
import com.novelrealm.client.model.PushDeviceRemovalRequest
import com.novelrealm.client.model.PushDeviceRequest

/** A [PushDeviceApi] that records what it receives and answers through its `on...` handlers, empty by default. */
class FakePushDeviceApi : PushDeviceApi {

    val registered = mutableListOf<PushDeviceRequest>()
    val removed = mutableListOf<String>()
    var onRegister: suspend (PushDeviceRequest) -> Unit = {}

    override suspend fun register(pushDeviceRequest: PushDeviceRequest) {
        registered += pushDeviceRequest
        onRegister(pushDeviceRequest)
    }

    override suspend fun remove(pushDeviceRemovalRequest: PushDeviceRemovalRequest) {
        removed += pushDeviceRemovalRequest.token
    }
}

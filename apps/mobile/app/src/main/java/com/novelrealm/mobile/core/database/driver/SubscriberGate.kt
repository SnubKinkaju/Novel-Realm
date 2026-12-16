// Copyright 2015 Javier Tomás
// Copyright 2024 Mihon Open Source Project
//
// Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file except in compliance with
// the License. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0
// Unless required by applicable law or agreed to in writing, software distributed under the License is distributed on
// an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the License for the
// specific language governing permissions and limitations under the License.
//
// Ported from mihonapp/mihon at 6770b88, core/common/src/main/kotlin/tachiyomi/core/common/util/lang/SubscriberGate.kt.
// Modified for Novel Realm: the sharing strategy written as a lambda; on return only the latest value held passes; a
// strategy for the parts of a screen, kept while the screen is hidden.
package com.novelrealm.mobile.core.database.driver

import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingCommand
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.produceIn
import kotlinx.coroutines.flow.transformLatest

/**
 * Keeps a view model's flows running while its screen is hidden, but holds back database and other frequent updates
 * until the screen is visible again, so returning to it shows the last state instead of re-running everything. Flows
 * collected without a gate in their context are unaffected.
 */
class SubscriberGate : AbstractCoroutineContextElement(SubscriberGate) {

    companion object Key : CoroutineContext.Key<SubscriberGate>

    private val open = MutableStateFlow(true)

    // Whether the screen is collected at this moment, without the delay that shuts the gate.
    private val shown = MutableStateFlow(true)

    fun whileSubscribed(stopTimeout: Duration): SharingStarted = SharingStarted { subscriptionCount ->
        flow {
            emit(SharingCommand.START)

            subscriptionCount
                .map { it > 0 }
                .distinctUntilChanged()
                .collectLatest { subscribed ->
                    shown.value = subscribed

                    if (!subscribed) delay(stopTimeout)

                    open.value = subscribed
                }
        }
    }

    /**
     * For a flow of a part of the screen, such as one card of a list: stopped [stopTimeout] after it left the screen
     * shown, but kept while the whole screen is hidden, held by the gate, so that its return reads nothing again.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun whileShown(stopTimeout: Duration): SharingStarted = SharingStarted { subscriptionCount ->
        combine(subscriptionCount, shown) { subscribers, screen -> subscribers > 0 || !screen }
            .distinctUntilChanged()
            .transformLatest { active ->
                if (!active) delay(stopTimeout)

                emit(if (active) SharingCommand.START else SharingCommand.STOP)
            }
    }

    internal suspend fun awaitOpen() {
        open.first { it }
    }
}

fun <T> Flow<T>.pausedWhileUnsubscribed(): Flow<T> = flow {
    val gate = currentCoroutineContext()[SubscriberGate]

    if (gate == null) {
        emitAll(this@pausedWhileUnsubscribed)
    } else {
        coroutineScope {
            val values = this@pausedWhileUnsubscribed.conflate().produceIn(this)

            for (value in values) {
                gate.awaitOpen()

                // The value held while the gate was shut is stale once a newer one waits behind it: one run on return
                emit(values.tryReceive().getOrNull() ?: value)
            }
        }
    }
}

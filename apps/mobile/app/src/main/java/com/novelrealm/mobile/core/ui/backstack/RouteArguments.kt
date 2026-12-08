package com.novelrealm.mobile.core.ui.backstack

import android.app.Application
import androidx.lifecycle.DEFAULT_ARGS_KEY
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.SavedStateViewModelFactory
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.navigation3.runtime.NavKey
import androidx.savedstate.SavedState
import androidx.savedstate.savedState
import androidx.savedstate.serialization.SavedStateConfiguration
import androidx.savedstate.serialization.decodeFromSavedState
import androidx.savedstate.serialization.encodeToSavedState
import kotlinx.serialization.KSerializer
import kotlinx.serialization.serializer

/** Every property of a route is written, its defaults too, so that a ViewModel reads each one by name. */
private val argumentFormat = SavedStateConfiguration { encodeDefaults = true }

/**
 * The arguments of [route] as Navigation 2 gave them to the SavedStateHandle of the ViewModels of its entry: one value
 * per property, under the property's name. An entry carries them in its metadata, written only once a ViewModel asks.
 */
data class RouteArguments<T : NavKey>(val route: T, val serializer: KSerializer<T>) {
    internal fun encode(): SavedState = encodeToSavedState(serializer, route, argumentFormat)
}

/**
 * The ViewModels of an entry, as a Navigation 2 entry gave them: their factories find the [application], and their
 * SavedStateHandle starts from the arguments of its [route], from which a ViewModel reads the novel or the member it
 * shows. The entry's own handle, [entryHandle], is the one the screens under and over it fill.
 */
internal class RouteViewModelOwner(
    private val owner: ViewModelStoreOwner,
    private val application: Application,
    route: RouteArguments<*>?,
    override val entryHandle: SavedStateHandle,
) : ViewModelStoreOwner by owner, HasDefaultViewModelProviderFactory, EntryHandleOwner {
    private val arguments by lazy { route?.encode() }

    override val defaultViewModelProviderFactory: ViewModelProvider.Factory
        get() = (owner as? HasDefaultViewModelProviderFactory)?.defaultViewModelProviderFactory
            ?: SavedStateViewModelFactory()

    override val defaultViewModelCreationExtras: CreationExtras
        get() {
            val base = (owner as? HasDefaultViewModelProviderFactory)?.defaultViewModelCreationExtras
                ?: CreationExtras.Empty

            return MutableCreationExtras(base).apply {
                set(APPLICATION_KEY, application)
                arguments?.let { set(DEFAULT_ARGS_KEY, it) }
            }
        }
}

/** The route of the entry whose ViewModel holds this handle, read back from its arguments. */
inline fun <reified T : Any> SavedStateHandle.toRoute(): T = decodeRoute(serializer<T>())

@PublishedApi
internal fun <T : Any> SavedStateHandle.decodeRoute(serializer: KSerializer<T>): T =
    decodeFromSavedState(serializer, savedState(keys().associateWith { get<Any?>(it) }), argumentFormat)

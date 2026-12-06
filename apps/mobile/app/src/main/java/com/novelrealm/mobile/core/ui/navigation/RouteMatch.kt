package com.novelrealm.mobile.core.ui.navigation

import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import java.util.concurrent.ConcurrentHashMap
import kotlin.reflect.KClass

private data class RouteQuestion(val destination: Int, val route: KClass<*>)

private val answers = ConcurrentHashMap<RouteQuestion, Boolean>()

/**
 * Navigation's `hasRoute` looks the route's serializer up by reflection at every call, and the shell asks it about
 * forty times per move. Its answer depends only on the destination's id and the route's class, so each pair is looked
 * up once per process.
 */
fun <T : Any> NavDestination.isRoute(route: KClass<T>): Boolean =
    answers.getOrPut(RouteQuestion(id, route)) { hasRoute(route) }

inline fun <reified T : Any> NavDestination.isRoute(): Boolean = isRoute(T::class)

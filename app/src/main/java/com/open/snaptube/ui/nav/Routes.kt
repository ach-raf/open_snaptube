package com.open.snaptube.ui.nav

import kotlinx.serialization.Serializable

/**
 * Type-safe Navigation Compose routes. Arguments must be primitives/Strings (enums as .name).
 *
 * Bottom-bar TAB routes must have NO arguments: launchSingleTop/restoreState compare
 * destinations, not arguments, so an argumented tab (e.g. Tab(id)) silently refuses to switch
 * and can restore the previous id's screens. Put "which one" in a store (DataStore / ViewModel)
 * and let the argument-less tab read it. Detail screens pushed on top may take arguments.
 */
@Serializable
data object ItemsRoute

@Serializable
data object UploadsRoute

/** Example detail route (pushed, not a tab) — arguments are fine here. */
@Serializable
data class ItemRoute(val itemId: String)

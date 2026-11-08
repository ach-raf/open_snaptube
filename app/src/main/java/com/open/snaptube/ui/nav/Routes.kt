package com.open.snaptube.ui.nav

import kotlinx.serialization.Serializable

/**
 * Type-safe Navigation Compose routes. Arguments must be primitives/Strings (enums as .name).
 *
 * Bottom-bar TAB routes must have NO arguments: launchSingleTop/restoreState compare
 * destinations, not arguments, so an argumented tab silently refuses to switch.
 */
@Serializable
data object HomeRoute

@Serializable
data object DownloadsRoute

@Serializable
data object CookiesRoute

@Serializable
data object SettingsRoute

/** Pushed sub-screen (no bottom bar): in-app cookie login WebView for [url]. */
@Serializable
data class LoginRoute(val url: String)

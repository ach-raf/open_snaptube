package com.open.snaptube.ui.nav

import kotlinx.serialization.Serializable

/**
 * Type-safe Navigation Compose routes. Arguments must be primitives/Strings (enums as .name).
 *
 * Bottom-bar TAB routes must have NO arguments: launchSingleTop/restoreState compare
 * destinations, not arguments, so an argumented tab silently refuses to switch.
 * v5 layout: two tabs (Home, Downloads); Settings and Login are pushed full-screen pages.
 */
@Serializable
data object HomeRoute

@Serializable
data object DownloadsRoute

@Serializable
data object SettingsRoute

/** Pushed sign-in page; preselects [site] ("instagram" | "youtube" | any host) when given. */
@Serializable
data class LoginRoute(val site: String? = null)

/** Pushed grid view of every published file of one gallery download. */
@Serializable
data class GalleryFilesRoute(val downloadId: Long)

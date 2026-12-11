package com.khcloudfile.kdrive.ui.navigation

import kotlinx.serialization.Serializable

sealed interface KDriveRoute {
    @Serializable
    data object Home : KDriveRoute

    @Serializable
    data object Watch : KDriveRoute

    @Serializable
    data object Messages : KDriveRoute

    @Serializable
    data object Transfers : KDriveRoute

    @Serializable
    data object Settings : KDriveRoute
}

sealed interface WatchNestedRoute {
    @Serializable
    data object Feed : WatchNestedRoute
}

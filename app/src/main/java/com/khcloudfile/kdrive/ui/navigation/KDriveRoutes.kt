package com.khcloudfile.kdrive.ui.navigation

import kotlinx.serialization.Serializable

sealed interface KDriveRoute {
    @Serializable
    data object Home : KDriveRoute

    @Serializable
    data class Files(
        val folderId: String? = null,
        val initialFilter: String? = null,
        val focusSearch: Boolean = false
    ) : KDriveRoute

    @Serializable
    data object Messages : KDriveRoute

    @Serializable
    data object Transfers : KDriveRoute

    @Serializable
    data object Settings : KDriveRoute
}

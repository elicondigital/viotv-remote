package dev.tvhome.remote.share

import dev.tvhome.remote.data.ConnectionStatus
import dev.tvhome.remote.data.SavedDevice

data class ShareLaunchPlan(
    val url: String,
    val launchNow: Boolean,
    val autoConnect: SavedDevice?,
    val message: String,
)

object ShareLaunchCoordinator {
    fun plan(
        sharedText: String?,
        status: ConnectionStatus,
        lastPaired: SavedDevice?,
    ): ShareLaunchPlan? {
        val url = ShareUrlExtractor.extract(sharedText) ?: return null
        return when {
            status == ConnectionStatus.CONNECTED -> ShareLaunchPlan(
                url = url,
                launchNow = true,
                autoConnect = null,
                message = "Opening on TV",
            )
            lastPaired != null -> ShareLaunchPlan(
                url = url,
                launchNow = false,
                autoConnect = lastPaired,
                message = "Connecting to ${lastPaired.name} to open the link",
            )
            else -> ShareLaunchPlan(
                url = url,
                launchNow = false,
                autoConnect = null,
                message = "Connect to a TV to open this link",
            )
        }
    }
}

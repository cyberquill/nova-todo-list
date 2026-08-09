package com.nova.core.designsystem.component

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AttachMoney
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.BusinessCenter
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.FlightTakeoff
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Star
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * `TaskList.iconKey` is a stable string in the database (§4.2); this is the single place that
 * maps it to a drawable, so the persisted value never depends on a Compose symbol name.
 */
object ListIcons {

    val entries: List<Pair<String, ImageVector>> = listOf(
        "inbox" to Icons.Outlined.Inbox,
        "work" to Icons.Outlined.BusinessCenter,
        "person" to Icons.Outlined.Person,
        "home" to Icons.Outlined.Home,
        "shopping" to Icons.Outlined.ShoppingCart,
        "fitness" to Icons.Outlined.FitnessCenter,
        "study" to Icons.Outlined.Book,
        "money" to Icons.Outlined.AttachMoney,
        "travel" to Icons.Outlined.FlightTakeoff,
        "idea" to Icons.Outlined.Lightbulb,
        "health" to Icons.Outlined.FavoriteBorder,
        "star" to Icons.Outlined.Star,
    )

    private val byKey = entries.toMap()

    fun forKey(key: String): ImageVector = byKey[key] ?: Icons.Outlined.Inbox

    fun label(key: String): String = key.replaceFirstChar { it.uppercase() }
}

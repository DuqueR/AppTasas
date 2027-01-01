package com.example.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import com.example.ui.components.TourTargetId
import com.example.ui.components.tourTarget
import com.example.ui.theme.ApricotAccent
import com.example.ui.theme.ApricotBright
import com.example.ui.theme.PureWhite
import kotlinx.serialization.Serializable

@Serializable data object HomeRoute
@Serializable data object MarketRoute
@Serializable data object ToolsRoute
@Serializable data object HistoryRoute
@Serializable data object SettingsRoute
@Serializable data object OcrRoute
@Serializable data object ChangeRoute
@Serializable data object ShoppingRoute
@Serializable data object PrivacyRoute
@Serializable data object TargetAlertsRoute
@Serializable data object MixedPaymentRoute
@Serializable data object BillSplitterRoute

internal data class TopLevelDestination(
    val route: Any,
    val label: String,
    val railLabel: String = label,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
    val tourTargetId: TourTargetId? = null
)

internal val topLevelDestinations = listOf(
    TopLevelDestination(HomeRoute, "Inicio", "Inicio", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    TopLevelDestination(
        MarketRoute,
        "Tasas",
        "Tasas",
        Icons.AutoMirrored.Filled.ShowChart,
        Icons.AutoMirrored.Outlined.ShowChart,
        "nav_market"
    ),
    TopLevelDestination(
        ToolsRoute,
        "Herram.",
        "Herramientas",
        Icons.Filled.Apps,
        Icons.Outlined.Apps,
        "nav_tools",
        tourTargetId = TourTargetId.QUICK_TOOLS
    ),
    TopLevelDestination(HistoryRoute, "Historial", "Historial", Icons.Filled.History, Icons.Outlined.History, "nav_history"),
    TopLevelDestination(SettingsRoute, "Ajustes", "Ajustes", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
)

@Composable
internal fun KambioNavigationRail(
    currentDestination: NavDestination?,
    isDarkTheme: Boolean,
    activeTargetAlertsCount: Int,
    onNavigateTopLevel: (Any) -> Unit
) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surface,
        windowInsets = WindowInsets(0, 0, 0, 0),
        header = {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(top = 12.dp, bottom = 12.dp)
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(ApricotAccent)
            ) {
                Text(
                    text = "K",
                    color = PureWhite,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        },
        modifier = Modifier
            .fillMaxHeight()
            .navigationBarsPadding()
            .tourTarget(TourTargetId.BOTTOM_NAV)
    ) {
        Spacer(Modifier.height(4.dp))
        topLevelDestinations.forEach { dest ->
            val selected = currentDestination?.hasRoute(dest.route::class) == true
            val itemTourMod = if (dest.tourTargetId != null) {
                Modifier.tourTarget(dest.tourTargetId)
            } else {
                Modifier
            }
            NavigationRailItem(
                selected = selected,
                onClick = { onNavigateTopLevel(dest.route) },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = PureWhite,
                    selectedTextColor = if (isDarkTheme) ApricotBright else ApricotAccent,
                    indicatorColor = ApricotAccent,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                icon = {
                    val count = if (dest.route == ToolsRoute) activeTargetAlertsCount else 0
                    if (count > 0) {
                        BadgedBox(
                            badge = {
                                Badge(containerColor = ApricotAccent, contentColor = PureWhite) {
                                    Text(text = "$count", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        ) {
                            Icon(
                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                contentDescription = dest.railLabel
                            )
                        }
                    } else {
                        Icon(
                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                            contentDescription = dest.railLabel
                        )
                    }
                },
                label = {
                    Text(
                        text = dest.railLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                modifier = itemTourMod.testTag(dest.testTag)
            )
        }
    }
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .width(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
    )
}

package com.example.ui.screens

import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AddAlert
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.preferences.UserPreferences
import com.example.domain.MoneyFormatter
import com.example.domain.model.MarketRateAsset
import com.example.ui.components.KambioSegmentedSwitch
import com.example.ui.components.LiquidDropletToggle
import com.example.ui.components.SegmentedSwitchOption
import com.example.ui.components.kambioPressBounce
import com.example.ui.theme.AdaptiveTealAccentDark
import com.example.ui.theme.ApricotAccent
import com.example.ui.theme.ApricotBright
import com.example.ui.theme.ApricotDeep
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.KambioRadius
import com.example.ui.theme.KambioSpacing
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.PeachCream
import com.example.ui.theme.PeachDarkTint
import com.example.ui.theme.PetrolDeep
import com.example.ui.theme.PositiveGreen
import com.example.ui.theme.PureWhite
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.WarmShadowColor
import com.example.widget.KambioWidgetType

@Composable
internal fun SettingsWidgetsSectionCard(
    widgetThemeMode: ThemeMode,
    activeBoardCount: Int,
    activeQuickCount: Int,
    onSelectWidgetThemeMode: (ThemeMode) -> Unit,
    onPinWidget: (KambioWidgetType) -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val haptic = LocalHapticFeedback.current
    val warmTint = if (isDark) ApricotBright else ApricotDeep
    val tealTint = if (isDark) AdaptiveTealAccentDark else PetrolDeep

    SettingsGroupCard(title = "Widgets de pantalla") {
        Text(
            text = "Tema de los widgets",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )

        KambioSegmentedSwitch(
            options = listOf(
                SegmentedSwitchOption(ThemeMode.SYSTEM, "Auto", testTag = "settings_widget_theme_system"),
                SegmentedSwitchOption(ThemeMode.LIGHT, "Claro", testTag = "settings_widget_theme_light"),
                SegmentedSwitchOption(ThemeMode.DARK, "Oscuro", testTag = "settings_widget_theme_dark")
            ),
            selectedValue = widgetThemeMode,
            onSelect = { mode ->
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSelectWidgetThemeMode(mode)
            },
            modifier = Modifier.fillMaxWidth()
        )

        SettingsWidgetPinTile(
            icon = Icons.Default.DashboardCustomize,
            iconTint = warmTint,
            title = "Monitor de tasas",
            subtitle = "BCV, USDT, brecha, Euro y Bitcoin",
            activeCount = activeBoardCount,
            buttonTestTag = "settings_pin_board_widget_button",
            onPinClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onPinWidget(KambioWidgetType.RATES_BOARD)
            }
        )

        SettingsWidgetPinTile(
            icon = Icons.Default.CurrencyExchange,
            iconTint = tealTint,
            title = "Conversor rápido",
            subtitle = "Inicio en 1 con chips rápidos (1, 10, 20, 50)",
            activeCount = activeQuickCount,
            buttonTestTag = "settings_pin_quick_widget_button",
            onPinClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onPinWidget(KambioWidgetType.QUICK_CONVERTER)
            }
        )

        Text(
            text = "En modo Auto siguen el tema claro/oscuro de tu teléfono al instante y se sincronizan solos cada 30 min.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SettingsWidgetPinTile(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    activeCount: Int,
    buttonTestTag: String,
    onPinClick: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    Surface(
        shape = KambioRadius.SubCardShape,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.45f else 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = KambioSpacing.Medium, vertical = KambioSpacing.Small),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
        ) {
            SettingsIconBadge(icon = icon, tint = iconTint)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (activeCount > 0) {
                        Surface(
                            shape = CircleShape,
                            color = PositiveGreen.copy(alpha = if (isDark) 0.22f else 0.14f)
                        ) {
                            Text(
                                text = "Activo",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = PositiveGreen,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val pinInteraction = remember { MutableInteractionSource() }
            Button(
                onClick = onPinClick,
                interactionSource = pinInteraction,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (activeCount > 0) PetrolDeep else ApricotAccent,
                    contentColor = PureWhite
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                modifier = Modifier
                    .kambioPressBounce(pinInteraction, pressedScale = 0.94f)
                    .heightIn(min = 48.dp)
                    .testTag(buttonTestTag)
            ) {
                Icon(
                    imageVector = Icons.Default.PushPin,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (activeCount > 0) "Otro" else "Fijar",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 6.dp)
                )
            }
        }
    }
}

@Composable
internal fun SettingsNotificationsSectionCard(
    prefs: UserPreferences,
    notifPermissionDenied: Boolean,
    isBatteryUnrestricted: Boolean,
    activeTargetAlertsCount: Int,
    warmTint: Color,
    onTogglePriceAlerts: (Boolean) -> Unit,
    onSetAlertAssetEnabled: (MarketRateAsset, Boolean) -> Unit,
    onSetAlertIntervalMinutes: (Int) -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenTargetAlerts: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current

    SettingsGroupCard(title = "Notificaciones") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                SettingsIconBadge(
                    icon = Icons.Default.NotificationsActive,
                    tint = if (prefs.priceAlertsEnabled) ApricotAccent else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Avisos de cambio de tasa",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (notifPermissionDenied) {
                            "Activa el permiso de notificaciones en tu teléfono."
                        } else {
                            "Te avisamos cuando suban o bajen tus divisas"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (notifPermissionDenied) CoralAccent else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            LiquidDropletToggle(
                checked = prefs.priceAlertsEnabled,
                onCheckedChange = onTogglePriceAlerts,
                modifier = Modifier.testTag("settings_price_alerts_switch")
            )
        }

        AnimatedVisibility(
            visible = prefs.priceAlertsEnabled,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

                Text(
                    text = "Divisas que quieres seguir",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val assetChips = listOf(
                        Triple(MarketRateAsset.BCV, "BCV", prefs.alertBcvEnabled),
                        Triple(MarketRateAsset.USDT, "USDT", prefs.alertUsdtEnabled),
                        Triple(MarketRateAsset.EUR, "Euro", prefs.alertEurEnabled),
                        Triple(MarketRateAsset.BTC, "BTC", prefs.alertBtcEnabled)
                    )
                    assetChips.forEach { (asset, label, enabled) ->
                        FilterChip(
                            selected = enabled,
                            onClick = { onSetAlertAssetEnabled(asset, !enabled) },
                            label = { Text(label, fontWeight = if (enabled) FontWeight.Bold else FontWeight.Medium) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("settings_alert_asset_${asset.id.lowercase()}")
                        )
                    }
                }

                Text(
                    text = "Frecuencia de revisión",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                KambioSegmentedSwitch(
                    options = listOf(
                        SegmentedSwitchOption(15, "15 min", testTag = "settings_alert_interval_15"),
                        SegmentedSwitchOption(30, "30 min", testTag = "settings_alert_interval_30"),
                        SegmentedSwitchOption(60, "1 hora", testTag = "settings_alert_interval_60")
                    ),
                    selectedValue = prefs.alertCheckIntervalMinutes,
                    onSelect = onSetAlertIntervalMinutes,
                    modifier = Modifier.fillMaxWidth()
                )

                if (prefs.lastAlertSummary.isNotBlank() || prefs.lastBackgroundCheckTimestampMs > 0L) {
                    Surface(
                        shape = KambioRadius.InputShape,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = KambioSpacing.Medium, vertical = KambioSpacing.Small),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            if (prefs.lastAlertSummary.isNotBlank()) {
                                Text(
                                    text = "Último aviso: ${prefs.lastAlertSummary}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (prefs.lastBackgroundCheckTimestampMs > 0L) {
                                Text(
                                    text = "Última revisión en segundo plano: ${MoneyFormatter.formatRelativeUpdate(prefs.lastBackgroundCheckTimestampMs)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        if (prefs.priceAlertsEnabled || activeTargetAlertsCount > 0) {
            if (!isBatteryUnrestricted) {
                Surface(
                    shape = KambioRadius.SubCardShape,
                    color = if (isDark) PeachDarkTint else PeachCream.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, ApricotAccent.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(KambioSpacing.Medium),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(KambioSpacing.Medium)
                    ) {
                        Icon(
                            imageVector = Icons.Default.BatteryAlert,
                            contentDescription = null,
                            tint = warmTint,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Avisos con la app cerrada",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Pon Batería en «Sin restricciones» para evitar que Android pause las alertas.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        val batteryBtnInteraction = remember { MutableInteractionSource() }
                        Button(
                            onClick = onOpenBatterySettings,
                            interactionSource = batteryBtnInteraction,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ApricotAccent,
                                contentColor = PureWhite
                            ),
                            modifier = Modifier
                                .kambioPressBounce(batteryBtnInteraction, pressedScale = 0.94f)
                                .heightIn(min = 48.dp)
                                .testTag("settings_battery_optimization_button")
                        ) {
                            Text("Ajustar", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                Surface(
                    shape = KambioRadius.InputShape,
                    color = PositiveGreen.copy(alpha = if (isDark) 0.16f else 0.10f),
                    border = BorderStroke(1.dp, PositiveGreen.copy(alpha = 0.30f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = KambioSpacing.Medium, vertical = KambioSpacing.Small),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = PositiveGreen,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Segundo plano sin restricciones activo",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

        SettingsActionRow(
            icon = Icons.Default.AddAlert,
            iconTint = warmTint,
            title = "Alertas por precio objetivo",
            subtitle = if (activeTargetAlertsCount > 0) {
                "$activeTargetAlertsCount activas ahora"
            } else {
                "Avísame cuando una tasa alcance un monto exacto"
            },
            badgeCount = activeTargetAlertsCount,
            highlighted = true,
            testTag = "settings_target_alerts_button",
            onClick = onOpenTargetAlerts
        )
    }
}

internal fun shareKambioApp(context: Context) {
    val shareMessage = buildString {
        appendLine("Te recomiendo Kambio, una app rápida y sin complicaciones para convertir divisas (Bs, USD, USDT, EUR y COP), calcular pagos mixtos, dividir cuentas y recibir alertas de tasas.")
        appendLine()
        append("Funciona incluso sin conexión y cuida tu privacidad.")
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Te recomiendo Kambio")
        putExtra(Intent.EXTRA_TEXT, shareMessage)
    }
    val chooser = Intent.createChooser(intent, "Compartir Kambio").apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(chooser)
}

@Composable
internal fun SettingsIconBadge(
    icon: ImageVector,
    tint: Color
) {
    val isDark = LocalIsDarkTheme.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(40.dp)
            .clip(KambioRadius.InputShape)
            .background(tint.copy(alpha = if (isDark) 0.18f else 0.12f))
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
internal fun SettingsActionRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
    badgeCount: Int = 0,
    highlighted: Boolean = false,
    isDestructive: Boolean = false
) {
    val isDark = LocalIsDarkTheme.current
    val containerColor = when {
        highlighted -> if (isDark) PeachDarkTint else PeachCream.copy(alpha = 0.8f)
        else -> Color.Transparent
    }
    val border = when {
        highlighted -> BorderStroke(1.dp, ApricotAccent.copy(alpha = 0.52f))
        else -> null
    }
    val innerHorizontalPadding = if (highlighted) KambioSpacing.Medium else KambioSpacing.Micro
    val innerVerticalPadding = if (highlighted) KambioSpacing.Medium else KambioSpacing.Small

    val rowInteraction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = rowInteraction,
        shape = KambioRadius.SubCardShape,
        color = containerColor,
        border = border,
        modifier = Modifier
            .kambioPressBounce(rowInteraction, pressedScale = 0.98f)
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap),
            modifier = Modifier.padding(horizontal = innerHorizontalPadding, vertical = innerVerticalPadding)
        ) {
            SettingsIconBadge(icon = icon, tint = iconTint)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (highlighted) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (isDestructive) CoralAccent else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (badgeCount > 0) {
                Surface(shape = CircleShape, color = CoralAccent) {
                    Text(
                        text = badgeCount.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = PureWhite,
                        modifier = Modifier.padding(horizontal = KambioSpacing.Small, vertical = KambioSpacing.Micro)
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = if (isDestructive) CoralAccent else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun SettingsGroupCard(
    title: String,
    content: @Composable () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val shape = KambioRadius.CardShape
    val shadowMod = if (!isDark) {
        Modifier.shadow(
            elevation = 6.dp,
            shape = shape,
            ambientColor = WarmShadowColor.copy(alpha = 0.08f),
            spotColor = WarmShadowColor.copy(alpha = 0.08f)
        )
    } else {
        Modifier
    }

    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .then(shadowMod)
    ) {
        Column(
            modifier = Modifier.padding(KambioSpacing.CardPadding),
            verticalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            content()
        }
    }
}

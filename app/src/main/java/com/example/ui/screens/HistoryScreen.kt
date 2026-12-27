package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.HistoryOperation
import com.example.domain.MoneyFormatter
import com.example.domain.model.NumberFormatStyle
import com.example.domain.model.OperationType
import com.example.ui.components.CurrencyCircleBadge
import com.example.ui.components.ShareHelper
import com.example.ui.theme.ApricotAccent
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.ObsidianDarkBg
import com.example.ui.theme.PeachCream
import com.example.ui.theme.PeachDarkTint
import com.example.ui.theme.PetrolDarker
import com.example.ui.theme.PetrolDeep
import com.example.ui.theme.PureWhite
import com.example.ui.theme.TurquoiseBright
import com.example.ui.theme.TurquoisePrimary
import com.example.ui.theme.WarmShadowColor
import com.example.ui.viewmodel.HistoryDatePreset
import com.example.ui.viewmodel.HistoryUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    state: HistoryUiState,
    onSelectFilter: (OperationType?) -> Unit,
    onSelectDatePreset: (HistoryDatePreset) -> Unit,
    onSetCustomDateRange: (Long?, Long?) -> Unit,
    onResetFilters: () -> Unit,
    onRepeat: (HistoryOperation) -> Unit,
    onShare: (HistoryOperation) -> String,
    onDelete: (Long) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isDark = LocalIsDarkTheme.current
    var showClearConfirm by remember { mutableStateOf(false) }
    var showDateRangePicker by remember { mutableStateOf(false) }

    val hasActiveFilters = state.selectedFilter != null || state.selectedDatePreset != HistoryDatePreset.ALL

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // 1. Pinned Status-Bar-Safe TopAppBar with Calendar Range Picker & Clear All
        TopAppBar(
            title = {
                Column {
                    Text(
                        text = "Historial",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${state.operations.size} ${if (state.operations.size == 1) "operación" else "operaciones"} · ${state.activeDateRangeLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            },
            actions = {
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showDateRangePicker = true
                    },
                    modifier = Modifier.testTag("history_open_date_picker_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = "Seleccionar rango de fechas",
                        tint = if (state.selectedDatePreset == HistoryDatePreset.CUSTOM) {
                            if (isDark) TurquoiseBright else TurquoisePrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                if (state.totalAllOperationsCount > 0) {
                    IconButton(
                        onClick = { showClearConfirm = true },
                        modifier = Modifier.testTag("history_clear_all_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = "Borrar todo el historial",
                            tint = CoralAccent
                        )
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
                scrolledContainerColor = MaterialTheme.colorScheme.surface
            )
        )

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 2. Activity Period Summary Card (Revolut/Wise Ledger Style)
                item {
                    HistorySummaryHeroCard(
                        state = state,
                        onOpenDateRange = { showDateRangePicker = true }
                    )
                }

                // 3. Date Range Selector Pills (Todo · Hoy · 7 días · 30 días · Rango 📅)
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(HistoryDatePreset.entries) { preset ->
                            val selected = state.selectedDatePreset == preset
                            val label = if (preset == HistoryDatePreset.CUSTOM && selected) {
                                state.activeDateRangeLabel
                            } else {
                                preset.label
                            }
                            HistoryAnimatedPill(
                                label = label,
                                icon = if (preset == HistoryDatePreset.CUSTOM) Icons.Default.CalendarMonth else null,
                                selected = selected,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    if (preset == HistoryDatePreset.CUSTOM) {
                                        showDateRangePicker = true
                                    } else {
                                        onSelectDatePreset(preset)
                                    }
                                },
                                testTag = "history_date_${preset.name.lowercase()}"
                            )
                        }
                    }
                }

                // 4. Operation Type Filter Pills
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        item {
                            HistoryAnimatedPill(
                                label = "Todos",
                                icon = null,
                                selected = state.selectedFilter == null,
                                subtleStyle = true,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectFilter(null)
                                },
                                testTag = "history_filter_all"
                            )
                        }
                        items(OperationType.entries) { type ->
                            val icon = when (type) {
                                OperationType.CONVERSION -> Icons.Default.Calculate
                                OperationType.OCR_SCAN -> Icons.Default.QrCodeScanner
                                OperationType.CHANGE_CALC -> Icons.Default.Payments
                            }
                            HistoryAnimatedPill(
                                label = type.label,
                                icon = icon,
                                selected = state.selectedFilter == type,
                                subtleStyle = true,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectFilter(type)
                                },
                                testTag = "history_filter_${type.name.lowercase()}"
                            )
                        }
                    }
                }

                // 5. Empty State OR Date-Grouped Activity Timeline
                if (state.groupedOperations.isEmpty()) {
                    item {
                        HistoryEmptyStateCard(
                            hasActiveFilters = hasActiveFilters,
                            activeDateLabel = state.activeDateRangeLabel,
                            onResetFilters = onResetFilters
                        )
                    }
                } else {
                    state.groupedOperations.forEach { group ->
                        item(key = "header_${group.dayKey}") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp, bottom = 2.dp, start = 4.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = group.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = "${group.operations.size} ${if (group.operations.size == 1) "movimiento" else "movimientos"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        items(group.operations, key = { it.id }) { op ->
                            FintechHistoryActivityCard(
                                op = op,
                                style = state.preferences.numberFormatStyle,
                                decimals = state.preferences.decimalPlaces,
                                onRepeat = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onRepeat(op)
                                },
                                onShare = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    ShareHelper.shareText(
                                        context = context,
                                        text = onShare(op),
                                        chooserTitle = "Compartir operación",
                                        darkTheme = isDark
                                    )
                                },
                                onDelete = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onDelete(op.id)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // Material 3 Custom Date Range Picker Dialog
    if (showDateRangePicker) {
        val pickerState = rememberDateRangePickerState(
            initialSelectedStartDateMillis = state.customStartMillis,
            initialSelectedEndDateMillis = state.customEndMillis
        )
        DatePickerDialog(
            onDismissRequest = { showDateRangePicker = false },
            shape = RoundedCornerShape(28.dp),
            confirmButton = {
                Button(
                    onClick = {
                        onSetCustomDateRange(
                            pickerState.selectedStartDateMillis,
                            pickerState.selectedEndDateMillis
                        )
                        showDateRangePicker = false
                    },
                    enabled = pickerState.selectedStartDateMillis != null,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TurquoisePrimary,
                        contentColor = PureWhite
                    )
                ) {
                    Text("Aplicar", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (state.selectedDatePreset == HistoryDatePreset.CUSTOM) {
                        TextButton(
                            onClick = {
                                onSelectDatePreset(HistoryDatePreset.ALL)
                                showDateRangePicker = false
                            }
                        ) {
                            Text("Limpiar", color = CoralAccent)
                        }
                    }
                    TextButton(onClick = { showDateRangePicker = false }) {
                        Text("Cancelar")
                    }
                }
            }
        ) {
            DateRangePicker(
                state = pickerState,
                title = {
                    Text(
                        text = "Filtrar por fechas",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 24.dp, top = 16.dp, end = 24.dp)
                    )
                },
                headline = {
                    Text(
                        text = "Elige fecha de inicio y fin",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 24.dp, bottom = 12.dp, end = 24.dp)
                    )
                },
                showModeToggle = true,
                modifier = Modifier.height(460.dp)
            )
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            shape = RoundedCornerShape(26.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Borrar todo el historial", fontWeight = FontWeight.Bold) },
            text = { Text("Se eliminarán todas las operaciones guardadas localmente en este dispositivo. Esta acción no se puede deshacer.") },
            confirmButton = {
                Button(
                    onClick = {
                        showClearConfirm = false
                        onClearAll()
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CoralAccent,
                        contentColor = PureWhite
                    )
                ) {
                    Text("Borrar todo", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showClearConfirm = false },
                    shape = CircleShape
                ) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun HistorySummaryHeroCard(
    state: HistoryUiState,
    onOpenDateRange: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val cardShape = RoundedCornerShape(28.dp)
    val heroGradient = Brush.linearGradient(
        colors = listOf(PetrolDeep, Color(0xFF163E4B), PetrolDarker)
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (isDark) 14.dp else 12.dp,
                shape = cardShape,
                ambientColor = PetrolDeep.copy(alpha = 0.28f),
                spotColor = PetrolDeep.copy(alpha = 0.28f)
            )
            .clip(cardShape)
            .background(heroGradient)
            .drawBehind {
                val ringCenter = Offset(size.width * 0.90f, size.height * 0.16f)
                drawCircle(
                    color = PureWhite.copy(alpha = 0.06f),
                    radius = size.height * 0.65f,
                    center = ringCenter,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx())
                )
                drawCircle(
                    color = PureWhite.copy(alpha = 0.04f),
                    radius = size.height * 0.38f,
                    center = ringCenter,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.2.dp.toPx())
                )
            }
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        PureWhite.copy(alpha = 0.22f),
                        Color.White.copy(alpha = 0.05f)
                    )
                ),
                shape = cardShape
            )
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Actividad del período",
                        style = MaterialTheme.typography.labelMedium,
                        color = PureWhite.copy(alpha = 0.72f)
                    )
                    Text(
                        text = "${state.operations.size} registros",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = PureWhite
                    )
                }

                // Signature Warm Apricot pill badge (matching right phone CTA in reference!)
                Surface(
                    onClick = onOpenDateRange,
                    shape = CircleShape,
                    color = ApricotAccent,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = PureWhite,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = state.activeDateRangeLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = PureWhite,
                            maxLines = 1
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SummaryStatChip(
                    label = "Conversiones",
                    count = state.conversionsCount,
                    modifier = Modifier.weight(1f)
                )
                SummaryStatChip(
                    label = "Escaneos",
                    count = state.scansCount,
                    modifier = Modifier.weight(1f)
                )
                SummaryStatChip(
                    label = "Vueltos",
                    count = state.changeCount,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun SummaryStatChip(
    label: String,
    count: Int,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = PureWhite.copy(alpha = 0.09f),
        border = BorderStroke(0.8.dp, PureWhite.copy(alpha = 0.12f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = PureWhite
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = PureWhite.copy(alpha = 0.68f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HistoryAnimatedPill(
    label: String,
    icon: ImageVector?,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    subtleStyle: Boolean = false
) {
    val isDark = LocalIsDarkTheme.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 700f),
        label = "hist_pill_scale"
    )

    val activeBg = when {
        subtleStyle -> (if (isDark) TurquoiseBright else TurquoisePrimary).copy(alpha = 0.16f)
        isDark -> TurquoiseBright
        else -> DeepNavy
    }
    val activeFg = when {
        subtleStyle -> if (isDark) TurquoiseBright else TurquoisePrimary
        isDark -> ObsidianDarkBg
        else -> PureWhite
    }
    val bgColor by animateColorAsState(
        targetValue = if (selected) activeBg else MaterialTheme.colorScheme.surface,
        animationSpec = spring(stiffness = 500f),
        label = "hist_pill_bg"
    )
    val fgColor by animateColorAsState(
        targetValue = if (selected) activeFg else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = spring(stiffness = 500f),
        label = "hist_pill_fg"
    )

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = CircleShape,
        color = bgColor,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected && subtleStyle) {
                (if (isDark) TurquoiseBright else TurquoisePrimary).copy(alpha = 0.5f)
            } else if (selected) {
                Color.Transparent
            } else if (isDark) {
                Color.White.copy(alpha = 0.08f)
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
            }
        ),
        modifier = Modifier
            .scale(scale)
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fgColor,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = fgColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun FintechHistoryActivityCard(
    op: HistoryOperation,
    style: NumberFormatStyle,
    decimals: Int,
    onRepeat: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val cardShape = RoundedCornerShape(22.dp)
    val shadowMod = if (!isDark) {
        Modifier.shadow(
            elevation = 6.dp,
            shape = cardShape,
            ambientColor = WarmShadowColor.copy(alpha = 0.08f),
            spotColor = WarmShadowColor.copy(alpha = 0.08f)
        )
    } else {
        Modifier
    }

    val timeFmt = remember { SimpleDateFormat("hh:mm a", Locale.forLanguageTag("es-VE")) }
    val timeText = remember(op.timestampMillis) { timeFmt.format(Date(op.timestampMillis)) }
    val sourceFormatted = MoneyFormatter.formatWithCurrency(op.sourceAmount, op.sourceCurrency, style, decimals)
    val targetFormatted = MoneyFormatter.formatWithCurrency(op.targetAmount, op.targetCurrency, style, decimals)
    val rateFormatted = MoneyFormatter.formatNumber(op.rateUsed, style, decimals)

    val typeColor = when (op.type) {
        OperationType.CONVERSION -> if (isDark) TurquoiseBright else TurquoisePrimary
        OperationType.OCR_SCAN -> Color(0xFF2B67E5)
        OperationType.CHANGE_CALC -> Color(0xFFF0911E)
    }

    val usePeachCard = (op.id % 2L == 0L)
    val cardColor = when {
        usePeachCard && isDark -> PeachDarkTint
        usePeachCard -> PeachCream
        else -> MaterialTheme.colorScheme.surface
    }

    Surface(
        shape = cardShape,
        color = cardColor,
        border = BorderStroke(
            1.dp,
            when {
                usePeachCard && !isDark -> ApricotAccent.copy(alpha = 0.22f)
                usePeachCard && isDark -> ApricotAccent.copy(alpha = 0.26f)
                isDark -> Color.White.copy(alpha = 0.08f)
                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.50f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .then(shadowMod)
            .testTag("history_item_${op.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                // Overlapping dual circular vector currency badges (Revolut FX Activity style!)
                Box(modifier = Modifier.width(50.dp).height(34.dp)) {
                    CurrencyCircleBadge(
                        currency = op.sourceCurrency,
                        size = 30.dp,
                        modifier = Modifier.align(Alignment.CenterStart)
                    )
                    CurrencyCircleBadge(
                        currency = op.targetCurrency,
                        size = 30.dp,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .offset(x = (-2).dp)
                            .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = op.sourceCurrency.shortLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = op.targetCurrency.shortLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Surface(
                            shape = CircleShape,
                            color = typeColor.copy(alpha = 0.13f)
                        ) {
                            Text(
                                text = op.type.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                fontWeight = FontWeight.Bold,
                                color = typeColor,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Text(
                        text = "$timeText · Tasa $rateFormatted · ${if (op.isManualRate) "Manual" else "Oficial"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = targetFormatted,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isDark) TurquoiseBright else TurquoisePrimary,
                        maxLines = 1
                    )
                    Text(
                        text = sourceFormatted,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    onClick = onRepeat,
                    shape = CircleShape,
                    color = (if (isDark) TurquoiseBright else TurquoisePrimary).copy(alpha = 0.12f),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Replay,
                            contentDescription = null,
                            tint = if (isDark) TurquoiseBright else TurquoisePrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Repetir",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isDark) TurquoiseBright else TurquoisePrimary
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onShare) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Compartir imagen de operación",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Eliminar operación",
                            tint = CoralAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryEmptyStateCard(
    hasActiveFilters: Boolean,
    activeDateLabel: String,
    onResetFilters: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (isDark) Color.White.copy(alpha = 0.08f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.48f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("history_empty_state")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(28.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background((if (isDark) TurquoiseBright else TurquoisePrimary).copy(alpha = 0.14f))
            ) {
                Icon(
                    imageVector = Icons.Outlined.ReceiptLong,
                    contentDescription = null,
                    tint = if (isDark) TurquoiseBright else TurquoisePrimary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = if (hasActiveFilters) "Sin movimientos en este rango" else "Tu historial está vacío",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = if (hasActiveFilters) {
                    "No encontramos operaciones para \"$activeDateLabel\" con los filtros activos."
                } else {
                    "Cada conversión guardada, escaneo de precio o cálculo de vuelto aparecerá aquí ordenado por fecha."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (hasActiveFilters) {
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(
                    onClick = onResetFilters,
                    shape = CircleShape,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ver todo el historial", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

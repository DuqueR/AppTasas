package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.repository.HistoryOperation
import com.example.domain.model.OperationType
import com.example.ui.components.AppElevatedDialog
import com.example.ui.components.AppElevatedSnackbarHost
import com.example.ui.components.KambioEditorialEntrance
import com.example.ui.components.ShareHelper
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.KambioSpacing
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.LocalKambioAdaptive
import com.example.ui.theme.TurquoiseBright
import com.example.ui.theme.TurquoisePrimary
import com.example.ui.viewmodel.HistoryDatePreset
import com.example.ui.viewmodel.HistoryUiState
import kotlinx.coroutines.launch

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
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showDateRangePicker by remember { mutableStateOf(false) }

    val hasActiveFilters = state.selectedFilter != null || state.selectedDatePreset != HistoryDatePreset.ALL
    val adaptive = LocalKambioAdaptive.current
    val useTwoColFeed = adaptive.feedColumns >= 2

    fun handleCopyPagoMovil(cleanAmount: String) {
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        clipboard?.setPrimaryClip(ClipData.newPlainText("Kambio Pago Móvil", cleanAmount))
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        scope.launch {
            snackbarHostState.showSnackbar("Monto Bs copiado para Pago Móvil ($cleanAmount)")
        }
    }

    fun handleShareOperation(op: HistoryOperation) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        ShareHelper.shareText(
            context = context,
            text = onShare(op),
            chooserTitle = "Compartir operación",
            darkTheme = isDark
        )
    }

    fun handleDeleteOperation(opId: Long) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        onDelete(opId)
        scope.launch {
            snackbarHostState.showSnackbar("Operación eliminada del historial")
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { AppElevatedSnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.statusBars,
        topBar = {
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
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = adaptive.maxSingleColumnWidth),
                contentPadding = PaddingValues(
                    start = adaptive.horizontalPadding,
                    end = adaptive.horizontalPadding,
                    top = KambioSpacing.ScreenTop,
                    bottom = KambioSpacing.BottomStandard
                ),
                verticalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
            ) {
                item {
                    KambioEditorialEntrance(index = 0) {
                        HistorySummaryHeroCard(
                            state = state,
                            onOpenDateRange = { showDateRangePicker = true }
                        )
                    }
                }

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
                                    .animateItem()
                                    .fillMaxWidth()
                                    .padding(
                                        top = KambioSpacing.Small,
                                        bottom = KambioSpacing.Micro,
                                        start = KambioSpacing.Micro,
                                        end = KambioSpacing.Micro
                                    ),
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

                        if (useTwoColFeed) {
                            val pairs = group.operations.chunked(2)
                            items(pairs, key = { pair -> "pair_${pair.first().id}" }) { pair ->
                                Row(
                                    modifier = Modifier
                                        .animateItem()
                                        .fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(adaptive.paneGap),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    pair.forEach { op ->
                                        FintechHistoryActivityCard(
                                            op = op,
                                            style = state.preferences.numberFormatStyle,
                                            decimals = state.preferences.decimalPlaces,
                                            onRepeat = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onRepeat(op)
                                            },
                                            onCopyPagoMovil = ::handleCopyPagoMovil,
                                            onShare = { handleShareOperation(op) },
                                            onDelete = { handleDeleteOperation(op.id) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (pair.size == 1) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        } else {
                            items(group.operations, key = { it.id }) { op ->
                                FintechHistoryActivityCard(
                                    op = op,
                                    style = state.preferences.numberFormatStyle,
                                    decimals = state.preferences.decimalPlaces,
                                    onRepeat = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onRepeat(op)
                                    },
                                    onCopyPagoMovil = ::handleCopyPagoMovil,
                                    onShare = { handleShareOperation(op) },
                                    onDelete = { handleDeleteOperation(op.id) },
                                    modifier = Modifier.animateItem()
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDateRangePicker) {
        HistoryDateRangePickerModal(
            state = state,
            onApply = onSetCustomDateRange,
            onClearCustomRange = { onSelectDatePreset(HistoryDatePreset.ALL) },
            onDismiss = { showDateRangePicker = false }
        )
    }

    if (showClearConfirm) {
        AppElevatedDialog(
            title = "Borrar todo el historial",
            subtitle = "Esta acción no se puede deshacer",
            headerIcon = Icons.Default.DeleteSweep,
            headerAccent = CoralAccent,
            confirmText = "Borrar todo",
            isDestructiveConfirm = true,
            confirmTestTag = "history_confirm_clear_all",
            onDismiss = { showClearConfirm = false },
            onConfirm = {
                showClearConfirm = false
                onClearAll()
                scope.launch {
                    snackbarHostState.showSnackbar("Historial borrado por completo")
                }
            }
        ) {
            Text(
                text = "Se eliminarán todas las operaciones guardadas localmente en este dispositivo.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

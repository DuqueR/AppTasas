package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.BillParticipantBalance
import com.example.domain.BillParticipantInput
import com.example.domain.BillSplitMode
import com.example.domain.BillSplitResult
import com.example.domain.MixedRateOption
import com.example.domain.MoneyFormatter
import com.example.domain.model.Currency
import com.example.domain.model.NumberFormatStyle
import com.example.ui.components.AppElevatedSnackbarHost
import com.example.ui.components.AutoSizeMoneyText
import com.example.ui.components.CurrencySelectorPill
import com.example.ui.components.KambioSegmentedSwitch
import com.example.ui.components.SegmentedSwitchOption
import com.example.ui.components.ShareHelper
import com.example.ui.theme.ApricotAccent
import com.example.ui.theme.ApricotBright
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.KambioRadius
import com.example.ui.theme.KambioSpacing
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.LocalKambioAdaptive
import com.example.ui.theme.PeachCream
import com.example.ui.theme.PeachDarkTint
import com.example.ui.theme.PetrolDarker
import com.example.ui.theme.PetrolDeep
import com.example.ui.theme.PositiveGreen
import com.example.ui.theme.PureWhite
import com.example.ui.viewmodel.BillSplitterUiState
import kotlinx.coroutines.launch
import java.math.BigDecimal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillSplitterScreen(
    state: BillSplitterUiState,
    onBack: () -> Unit,
    onSelectMode: (BillSplitMode) -> Unit,
    onTotalChanged: (String) -> Unit,
    onTotalCurrencyChanged: (Currency) -> Unit,
    onSelectRateOption: (MixedRateOption) -> Unit,
    onSelectTipPercent: (Int) -> Unit,
    onIncrementPeople: () -> Unit,
    onDecrementPeople: () -> Unit,
    onParticipantNameChanged: (Int, String) -> Unit,
    onParticipantAmountChanged: (Int, String) -> Unit,
    onParticipantCurrencyChanged: (Int, Currency) -> Unit,
    onAddParticipant: () -> Unit,
    onRemoveParticipant: (Int) -> Unit,
    onReset: () -> Unit,
    onBuildShareSummary: () -> String,
    onClearSnackbar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isDark = LocalIsDarkTheme.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val style = state.preferences.numberFormatStyle
    val decimals = state.preferences.decimalPlaces

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            onClearSnackbar()
        }
    }

    Scaffold(
        snackbarHost = { AppElevatedSnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Divisor de Cuentas",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Partes iguales o aportes mixtos en $ y Bs",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("bill_splitter_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onReset()
                        },
                        modifier = Modifier.testTag("bill_splitter_reset_button")
                    ) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = "Reiniciar cuenta")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        val adaptive = LocalKambioAdaptive.current
        val ready = state.result is BillSplitResult.Calculated
        val balanceMap = (state.result as? BillSplitResult.Calculated)
            ?.participantBalances?.associateBy { it.id }.orEmpty()

        val billConfigCard: @Composable () -> Unit = {
            Surface(
                shape = KambioRadius.CardShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(KambioSpacing.CardPadding),
                    verticalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Total de la cuenta",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        KambioSegmentedSwitch(
                            options = MixedRateOption.entries.map { opt ->
                                SegmentedSwitchOption(value = opt, label = opt.label)
                            },
                            selectedValue = state.rateOption,
                            onSelect = onSelectRateOption,
                            modifier = Modifier.width(134.dp)
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(KambioSpacing.CompactGap),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = state.totalInput,
                            onValueChange = onTotalChanged,
                            singleLine = true,
                            placeholder = { Text("Ej: 80,00") },
                            textStyle = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFamily),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = KambioRadius.InputShape,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("splitter_total_input")
                        )
                        CurrencySelectorPill(
                            selected = state.totalCurrency,
                            currencies = listOf(Currency.USD, Currency.USDT, Currency.EUR, Currency.VES),
                            onSelect = onTotalCurrencyChanged,
                            testTag = "splitter_total_currency"
                        )
                    }

                    Text(
                        text = "Propina o servicio",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(KambioSpacing.CompactGap)
                    ) {
                        listOf(0, 5, 10, 15).forEach { pct ->
                            val selected = state.tipPercent == pct
                            Surface(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectTipPercent(pct)
                                },
                                shape = CircleShape,
                                color = if (selected) ApricotAccent else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) ApricotAccent else MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("splitter_tip_$pct")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = if (pct == 0) "Sin" else "$pct%",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) PureWhite else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        val equalPeopleCard: @Composable () -> Unit = {
            Surface(
                shape = KambioRadius.CardShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(KambioSpacing.CardPadding),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Cantidad de personas",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Se reparte el total en partes iguales",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onDecrementPeople()
                            },
                            enabled = state.peopleCount > 2,
                            modifier = Modifier.testTag("splitter_people_minus")
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = "Menos personas")
                        }
                        Text(
                            text = state.peopleCount.toString(),
                            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFamily),
                            fontWeight = FontWeight.Bold,
                            color = if (isDark) ApricotBright else PetrolDeep
                        )
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onIncrementPeople()
                            },
                            enabled = state.peopleCount < 20,
                            modifier = Modifier.testTag("splitter_people_plus")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Más personas")
                        }
                    }
                }
            }
        }

        val participantsHeader: @Composable () -> Unit = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Aportes por persona (${state.participants.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                OutlinedButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onAddParticipant()
                    },
                    shape = CircleShape,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("splitter_add_person_button")
                ) {
                    Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(KambioSpacing.Small))
                    Text("Agregar", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        val actionsRow: @Composable () -> Unit = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
            ) {
                OutlinedButton(
                    onClick = {
                        val summary = onBuildShareSummary()
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("División de cuenta", summary))
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        scope.launch {
                            snackbarHostState.showSnackbar("Resumen copiado al portapapeles")
                        }
                    },
                    enabled = ready,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .testTag("splitter_copy_button")
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(KambioSpacing.Small))
                    Text("Copiar", fontWeight = FontWeight.SemiBold)
                }
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        ShareHelper.shareText(
                            context = context,
                            text = onBuildShareSummary(),
                            chooserTitle = "Compartir división de cuenta",
                            darkTheme = isDark
                        )
                    },
                    enabled = ready,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ApricotAccent,
                        contentColor = PureWhite
                    ),
                    modifier = Modifier
                        .weight(1.25f)
                        .heightIn(min = 52.dp)
                        .testTag("splitter_share_button")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(KambioSpacing.Small))
                    Text("Compartir PNG", fontWeight = FontWeight.Bold)
                }
            }
        }

        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            if (adaptive.isExpanded) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = adaptive.maxSingleColumnWidth)
                        .padding(horizontal = adaptive.horizontalPadding, vertical = KambioSpacing.SectionGap),
                    horizontalArrangement = Arrangement.spacedBy(adaptive.paneGap)
                ) {
                    // Left Bento Column (5/12): Hero summary + Mode switch + Actions
                    Column(
                        modifier = Modifier.weight(5f),
                        verticalArrangement = Arrangement.spacedBy(KambioSpacing.SectionGap)
                    ) {
                        BillSplitterHeroCard(
                            mode = state.mode,
                            result = state.result,
                            rateOption = state.rateOption,
                            tipPercent = state.tipPercent,
                            style = style,
                            decimals = decimals
                        )
                        KambioSegmentedSwitch(
                            options = BillSplitMode.entries.map { m ->
                                SegmentedSwitchOption(
                                    value = m,
                                    label = m.label,
                                    testTag = "splitter_mode_${m.name.lowercase()}"
                                )
                            },
                            selectedValue = state.mode,
                            onSelect = onSelectMode,
                            modifier = Modifier.fillMaxWidth()
                        )
                        actionsRow()
                    }

                    // Right Bento Column (7/12): Bill config + People / Participants
                    LazyColumn(
                        modifier = Modifier
                            .weight(7f)
                            .fillMaxSize(),
                        contentPadding = PaddingValues(bottom = KambioSpacing.BottomStandard),
                        verticalArrangement = Arrangement.spacedBy(KambioSpacing.SectionGap)
                    ) {
                        item(key = "splitter_bill_card") { billConfigCard() }
                        if (state.mode == BillSplitMode.EQUAL) {
                            item(key = "splitter_people_stepper") { equalPeopleCard() }
                        } else {
                            item(key = "splitter_participants_header") { participantsHeader() }
                            items(state.participants, key = { it.id }) { participant ->
                                ParticipantContributionCard(
                                    participant = participant,
                                    balance = balanceMap[participant.id],
                                    canRemove = state.participants.size > 2,
                                    style = style,
                                    decimals = decimals,
                                    onNameChange = { onParticipantNameChanged(participant.id, it) },
                                    onAmountChange = { onParticipantAmountChanged(participant.id, it) },
                                    onCurrencyChange = { onParticipantCurrencyChanged(participant.id, it) },
                                    onRemove = { onRemoveParticipant(participant.id) }
                                )
                            }
                        }
                    }
                }
            } else {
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
                    verticalArrangement = Arrangement.spacedBy(KambioSpacing.SectionGap)
                ) {
                    item(key = "splitter_hero") {
                        BillSplitterHeroCard(
                            mode = state.mode,
                            result = state.result,
                            rateOption = state.rateOption,
                            tipPercent = state.tipPercent,
                            style = style,
                            decimals = decimals
                        )
                    }
                    item(key = "splitter_mode_toggle") {
                        KambioSegmentedSwitch(
                            options = BillSplitMode.entries.map { m ->
                                SegmentedSwitchOption(
                                    value = m,
                                    label = m.label,
                                    testTag = "splitter_mode_${m.name.lowercase()}"
                                )
                            },
                            selectedValue = state.mode,
                            onSelect = onSelectMode,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item(key = "splitter_bill_card") { billConfigCard() }
                    if (state.mode == BillSplitMode.EQUAL) {
                        item(key = "splitter_people_stepper") { equalPeopleCard() }
                    } else {
                        item(key = "splitter_participants_header") { participantsHeader() }
                        items(state.participants, key = { it.id }) { participant ->
                            ParticipantContributionCard(
                                participant = participant,
                                balance = balanceMap[participant.id],
                                canRemove = state.participants.size > 2,
                                style = style,
                                decimals = decimals,
                                onNameChange = { onParticipantNameChanged(participant.id, it) },
                                onAmountChange = { onParticipantAmountChanged(participant.id, it) },
                                onCurrencyChange = { onParticipantCurrencyChanged(participant.id, it) },
                                onRemove = { onRemoveParticipant(participant.id) }
                            )
                        }
                    }
                    item(key = "splitter_actions") { actionsRow() }
                }
            }
        }
    }
}

@Composable
private fun BillSplitterHeroCard(
    mode: BillSplitMode,
    result: BillSplitResult,
    rateOption: MixedRateOption,
    tipPercent: Int,
    style: NumberFormatStyle,
    decimals: Int
) {
    val shape = KambioRadius.CardShape
    val heroBrush = Brush.linearGradient(listOf(PetrolDeep, Color(0xFF16404E), PetrolDarker))

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(12.dp, shape, ambientColor = PetrolDeep.copy(alpha = 0.28f), spotColor = PetrolDeep.copy(alpha = 0.28f))
            .clip(shape)
            .background(heroBrush)
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(PureWhite.copy(alpha = 0.22f), ApricotAccent.copy(alpha = 0.14f), Color.White.copy(alpha = 0.05f))
                ),
                shape = shape
            )
            .animateContentSize(spring(dampingRatio = 0.78f, stiffness = 420f))
            .testTag("splitter_hero_card")
    ) {
        Column(
            modifier = Modifier.padding(KambioSpacing.HeroCardPadding),
            verticalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
        ) {
            when (result) {
                BillSplitResult.Idle -> {
                    Text(
                        text = "División instantánea (${rateOption.label})",
                        style = MaterialTheme.typography.labelMedium,
                        color = ApricotBright
                    )
                    Text(
                        text = "Ingresa el total de la cuenta",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = PureWhite
                    )
                    Text(
                        text = "Calcula cuánto le toca a cada persona en USD y Bs, o registra lo que aporta cada uno.",
                        style = MaterialTheme.typography.bodySmall,
                        color = PureWhite.copy(alpha = 0.78f)
                    )
                }

                is BillSplitResult.Invalid -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = Color(0xFFFF9080))
                        Text(result.message, style = MaterialTheme.typography.bodyMedium, color = PureWhite)
                    }
                }

                is BillSplitResult.Calculated -> {
                    Text(
                        text = "CADA PERSONA PAGA (${result.peopleCount} PERSONAS · ${rateOption.label})",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = ApricotBright,
                        letterSpacing = 0.7.sp
                    )
                    AutoSizeMoneyText(
                        text = MoneyFormatter.formatWithCurrency(result.perPersonUsd, Currency.USD, style, decimals),
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.Bold,
                        color = PureWhite,
                        textAlign = TextAlign.Start,
                        maxFontSize = 36.sp,
                        minFontSize = 20.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("splitter_per_person_usd")
                    )
                    Text(
                        text = "Equivalente: ${MoneyFormatter.formatWithCurrency(result.perPersonVes, Currency.VES, style, decimals)} por persona",
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                        fontWeight = FontWeight.SemiBold,
                        color = ApricotBright
                    )

                    if (tipPercent > 0) {
                        Text(
                            text = "Total con $tipPercent% propina: ${MoneyFormatter.formatWithCurrency(result.grandTotalUsd, Currency.USD, style, decimals)} (${MoneyFormatter.formatWithCurrency(result.grandTotalVes, Currency.VES, style, decimals)})",
                            style = MaterialTheme.typography.bodySmall,
                            color = PureWhite.copy(alpha = 0.78f)
                        )
                    }

                    if (mode == BillSplitMode.MIXED_PAYMENTS) {
                        val remainingVes = result.remainingToCollectVes
                        val statusText = when {
                            remainingVes.abs() <= BigDecimal("0.05") -> "Cuenta cubierta al 100%"
                            remainingVes > BigDecimal.ZERO -> "Falta reunir: ${MoneyFormatter.formatWithCurrency(result.remainingToCollectUsd, Currency.USD, style, decimals)} (${MoneyFormatter.formatWithCurrency(remainingVes, Currency.VES, style, decimals)})"
                            else -> "Sobra: ${MoneyFormatter.formatWithCurrency(result.remainingToCollectUsd.abs(), Currency.USD, style, decimals)} (${MoneyFormatter.formatWithCurrency(remainingVes.abs(), Currency.VES, style, decimals)})"
                        }
                        Surface(
                            shape = KambioRadius.InputShape,
                            color = PureWhite.copy(alpha = 0.11f),
                            border = BorderStroke(0.8.dp, PureWhite.copy(alpha = 0.16f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                                fontWeight = FontWeight.Bold,
                                color = if (remainingVes > BigDecimal("0.05")) Color(0xFFFFB29E) else Color(0xFF56E2B3),
                                modifier = Modifier.padding(horizontal = KambioSpacing.Medium, vertical = KambioSpacing.Small)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ParticipantContributionCard(
    participant: BillParticipantInput,
    balance: BillParticipantBalance?,
    canRemove: Boolean,
    style: NumberFormatStyle,
    decimals: Int,
    onNameChange: (String) -> Unit,
    onAmountChange: (String) -> Unit,
    onCurrencyChange: (Currency) -> Unit,
    onRemove: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    Surface(
        shape = KambioRadius.SubCardShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("splitter_participant_${participant.id}")
    ) {
        Column(
            modifier = Modifier.padding(KambioSpacing.CardPadding),
            verticalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(KambioSpacing.CompactGap),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = participant.name,
                    onValueChange = onNameChange,
                    singleLine = true,
                    label = { Text("Nombre") },
                    shape = KambioRadius.InputShape,
                    modifier = Modifier.weight(1f)
                )
                if (canRemove) {
                    IconButton(onClick = onRemove) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Quitar ${participant.name}",
                            tint = CoralAccent
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(KambioSpacing.CompactGap),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = participant.amountInput,
                    onValueChange = onAmountChange,
                    singleLine = true,
                    label = { Text("Aporte") },
                    placeholder = { Text("0,00") },
                    textStyle = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = KambioRadius.InputShape,
                    modifier = Modifier.weight(1f)
                )
                CurrencySelectorPill(
                    selected = participant.currency,
                    currencies = listOf(Currency.USD, Currency.VES, Currency.USDT, Currency.EUR),
                    onSelect = onCurrencyChange,
                    testTag = "splitter_person_cur_${participant.id}"
                )
            }

            if (balance != null) {
                val (badgeBg, badgeFg, badgeText) = when {
                    balance.netVes.abs() <= BigDecimal("0.05") -> Triple(
                        PositiveGreen.copy(alpha = if (isDark) 0.22f else 0.14f),
                        PositiveGreen,
                        "Aporte exacto cubierto"
                    )
                    balance.netVes < BigDecimal.ZERO -> Triple(
                        CoralAccent.copy(alpha = if (isDark) 0.22f else 0.14f),
                        CoralAccent,
                        "Falta aportar: ${MoneyFormatter.formatWithCurrency(balance.netUsd.abs(), Currency.USD, style, decimals)} (${MoneyFormatter.formatWithCurrency(balance.netVes.abs(), Currency.VES, style, decimals)})"
                    )
                    else -> Triple(
                        PositiveGreen.copy(alpha = if (isDark) 0.22f else 0.14f),
                        PositiveGreen,
                        "A favor (recibe): +${MoneyFormatter.formatWithCurrency(balance.netUsd, Currency.USD, style, decimals)} (+${MoneyFormatter.formatWithCurrency(balance.netVes, Currency.VES, style, decimals)})"
                    )
                }
                Surface(
                    shape = KambioRadius.InputShape,
                    color = badgeBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                        fontWeight = FontWeight.Bold,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = KambioSpacing.Medium, vertical = KambioSpacing.Small)
                    )
                }
            }
        }
    }
}

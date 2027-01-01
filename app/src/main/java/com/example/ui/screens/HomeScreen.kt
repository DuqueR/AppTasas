package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.HistoryOperation
import com.example.domain.MoneyFormatter
import com.example.domain.model.Currency
import com.example.domain.model.MarketRateAsset
import com.example.domain.model.RateSourceType
import com.example.ui.components.AutoSizeMoneyText
import com.example.ui.components.BcvUsdtComparatorDialog
import com.example.ui.components.CurrencySelectorPill
import com.example.ui.components.IntegratedNumericKeypad
import com.example.ui.components.KambioAnimatedValue
import com.example.ui.components.KambioRefreshButton
import com.example.ui.components.LiquidDropletSwitch
import com.example.ui.components.ShareCardPayload
import com.example.ui.components.ShareHelper
import com.example.ui.components.TourTargetId
import com.example.ui.components.kambioPressBounce
import com.example.ui.components.tourTarget
import com.example.ui.theme.ApricotAccent
import com.example.ui.theme.ApricotBright
import com.example.ui.theme.ApricotDeep
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.KambioRadius
import com.example.ui.theme.KambioSpacing
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.LocalKambioAdaptive
import com.example.ui.theme.ObsidianDarkElevated
import com.example.ui.theme.ObsidianDarkSurface
import com.example.ui.theme.PeachCream
import com.example.ui.theme.PetrolDeep
import com.example.ui.theme.PureWhite
import com.example.ui.viewmodel.CalculatorUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.math.BigDecimal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: CalculatorUiState,
    onDigit: (String) -> Unit,
    onDecimal: () -> Unit,
    onOperator: (Char) -> Unit = {},
    onEquals: () -> Unit = {},
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onQuickAmount: (String) -> Unit,
    onFromCurrencyChange: (Currency) -> Unit,
    onToCurrencyChange: (Currency) -> Unit,
    onQuickReferenceSelect: (Currency) -> Unit,
    onSwapCurrencies: () -> Unit,
    onRefreshRate: () -> Unit,
    onSaveManualRate: (String, String) -> Unit,
    onSaveOperation: () -> Unit,
    onNotifyCopiedPagoMovil: (String) -> Unit = {},
    onBuildShareText: () -> String,
    onOpenOcr: () -> Unit,
    onOpenChangeCalculator: () -> Unit,
    onOpenShoppingList: () -> Unit,
    onOpenMixedPayment: () -> Unit = {},
    onOpenBillSplitter: () -> Unit = {},
    onOpenTargetAlerts: () -> Unit = {},
    activeTargetAlertsCount: Int = 0,
    onOpenMarketCharts: (MarketRateAsset?) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHistory: () -> Unit,
    onRepeatOperation: (HistoryOperation) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isDark = LocalIsDarkTheme.current
    val adaptive = LocalKambioAdaptive.current
    val scope = rememberCoroutineScope()
    val style = state.preferences.numberFormatStyle

    var showManualDialog by remember { mutableStateOf(false) }
    var showComparatorDialog by remember { mutableStateOf(false) }
    var pagoMovilIncludeDecimals by rememberSaveable { mutableStateOf(true) }
    var copiedFeedback by remember { mutableStateOf(false) }
    var pagoMovilCopiedFeedback by remember { mutableStateOf(false) }
    var swapRotationTarget by remember { mutableFloatStateOf(0f) }
    val swapPulse = remember { Animatable(1f) }
    val swapRingGlow = remember { Animatable(0f) }

    val swapRotation by animateFloatAsState(
        targetValue = swapRotationTarget,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = 240f),
        label = "swap_rotation"
    )

    fun copyForPagoMovil(amountBs: BigDecimal) {
        val clean = MoneyFormatter.formatForPagoMovil(
            value = amountBs,
            style = style,
            includeDecimals = pagoMovilIncludeDecimals
        )
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("Pago Móvil", clean))
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        pagoMovilCopiedFeedback = true
        onNotifyCopiedPagoMovil(clean)
    }

    LaunchedEffect(copiedFeedback) {
        if (copiedFeedback) {
            delay(1500)
            copiedFeedback = false
        }
    }

    LaunchedEffect(pagoMovilCopiedFeedback) {
        if (pagoMovilCopiedFeedback) {
            delay(1600)
            pagoMovilCopiedFeedback = false
        }
    }

    if (showManualDialog) {
        QuickManualRateDialog(
            initialBcv = state.rates.usdToVes.takeIf { it > BigDecimal.ZERO }
                ?.let { MoneyFormatter.formatEditableInput(it, style, 2) } ?: "",
            initialUsdt = state.rates.usdtToVes.takeIf { it > BigDecimal.ZERO }
                ?.let { MoneyFormatter.formatEditableInput(it, style, 2) } ?: "",
            onDismiss = { showManualDialog = false },
            onSave = { bcv, usdt ->
                onSaveManualRate(bcv, usdt)
                showManualDialog = false
            }
        )
    }

    val activeComparison = state.bcvUsdtComparison
    if (showComparatorDialog && activeComparison != null) {
        BcvUsdtComparatorDialog(
            initialComparison = activeComparison,
            style = style,
            decimals = state.preferences.decimalPlaces,
            pagoMovilIncludeDecimals = pagoMovilIncludeDecimals,
            onTogglePagoMovilDecimals = { pagoMovilIncludeDecimals = it },
            onCopyPagoMovilAmount = { amountBs, _ -> copyForPagoMovil(amountBs) },
            onSelectRateCurrency = onQuickReferenceSelect,
            onDismiss = { showComparatorDialog = false }
        )
    }

    val ambientBgModifier = Modifier.drawBehind {
        if (isDark) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        PetrolDeep.copy(alpha = 0.55f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.04f),
                    radius = size.width * 0.96f
                )
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ApricotAccent.copy(alpha = 0.09f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.90f, size.height * 0.42f),
                    radius = size.width * 0.55f
                )
            )
        } else {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        PeachCream.copy(alpha = 0.55f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.88f, size.height * 0.05f),
                    radius = size.width * 0.72f
                )
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .then(ambientBgModifier),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. Two-Tone Editorial Header ("Kam" Petrol/Light + "bio" Warm Apricot)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .widthIn(max = adaptive.maxSingleColumnWidth)
                .padding(
                    start = adaptive.horizontalPadding,
                    end = if (adaptive.isExpanded) adaptive.horizontalPadding else KambioSpacing.Small,
                    top = KambioSpacing.Small,
                    bottom = KambioSpacing.Micro
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = MaterialTheme.colorScheme.onBackground)) {
                            append("Kam")
                        }
                        withStyle(SpanStyle(color = if (isDark) ApricotBright else ApricotDeep)) {
                            append("bio")
                        }
                    },
                    style = MaterialTheme.typography.headlineMedium.copy(
                        letterSpacing = (-0.5).sp
                    ),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val statusDotColor by animateColorAsState(
                        targetValue = when {
                            !state.rates.hasRealRates -> CoralAccent
                            state.rates.isOfflineFallback -> CoralAccent
                            else -> ApricotAccent
                        },
                        animationSpec = spring(stiffness = 420f),
                        label = "live_dot_color"
                    )
                    val dotPulse = rememberInfiniteTransition(label = "live_dot_pulse")
                    val dotScale by dotPulse.animateFloat(
                        initialValue = 0.85f,
                        targetValue = 1.25f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(1400),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "live_dot_scale"
                    )
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .scale(if (state.rates.hasRealRates && !state.rates.isOfflineFallback) dotScale else 1f)
                            .clip(CircleShape)
                            .background(statusDotColor)
                    )
                    val subtitleText = when {
                        state.isRefreshing && !state.rates.hasRealRates -> "Sincronizando cotizaciones..."
                        !state.rates.hasRealRates -> "Sin conexión · Configura tasa manual"
                        state.rates.sourceType == RateSourceType.MANUAL -> "Referencia manual activa"
                        state.rates.isOfflineFallback -> "Sin conexión · Última cotización guardada"
                        else -> MoneyFormatter.formatRelativeUpdate(state.rates.updatedAtEpochMillis)
                    }
                    KambioAnimatedValue(targetValue = subtitleText) { animatedSubtitle ->
                        Text(
                            text = animatedSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.tourTarget(TourTargetId.HEADER_ACTIONS)
            ) {
                val saveInteraction = remember { MutableInteractionSource() }
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSaveOperation()
                    },
                    enabled = state.rates.hasRealRates,
                    interactionSource = saveInteraction,
                    modifier = Modifier
                        .kambioPressBounce(saveInteraction, pressedScale = 0.88f)
                        .testTag("save_conversion_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.BookmarkBorder,
                        contentDescription = "Guardar en historial",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                val shareInteraction = remember { MutableInteractionSource() }
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        ShareHelper.shareConversionCard(
                            context = context,
                            payload = ShareCardPayload.Conversion(
                                fromCode = state.fromCurrency.shortLabel,
                                fromName = state.fromCurrency.displayName,
                                fromAmount = state.displayInput,
                                toCode = state.toCurrency.shortLabel,
                                toName = state.toCurrency.displayName,
                                toAmount = state.formattedTargetAmount,
                                rateLine = state.ratePairText,
                                sourceBadge = state.rates.sourceName,
                                timestampText = MoneyFormatter.formatRelativeUpdate(state.rates.updatedAtEpochMillis),
                                isUsdtActive = state.fromCurrency == Currency.USDT || state.toCurrency == Currency.USDT
                            ),
                            darkTheme = isDark
                        )
                    },
                    enabled = state.rates.hasRealRates,
                    interactionSource = shareInteraction,
                    modifier = Modifier
                        .kambioPressBounce(shareInteraction, pressedScale = 0.88f)
                        .testTag("share_conversion_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "Compartir imagen",
                        tint = if (isDark) ApricotBright else ApricotDeep,
                        modifier = Modifier.size(20.dp)
                    )
                }
                KambioRefreshButton(
                    isRefreshing = state.isRefreshing,
                    onClick = onRefreshRate,
                    contentDescription = "Actualizar tasas",
                    idleTint = MaterialTheme.colorScheme.onSurfaceVariant,
                    iconSize = 20.dp,
                    testTag = "home_top_refresh_button"
                )
            }
        }

        // 2. Fully Container-Adaptive Body with native Pull-to-Refresh
        //    - Standard/tall phones & portrait tablets: proportional flex weights fill 100% of container height (zero dead void).
        //    - Wide landscape tablets/foldables: automatic two-pane side-by-side converter + fluid keypad.
        //    - Ultra-compact split-screen or large font scale: safe vertical scroll fallback with >= 48dp floors.
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val containerWidth = maxWidth
            val containerHeight = maxHeight
            val fontScale = LocalDensity.current.fontScale
            val effectiveFontScale = fontScale * state.preferences.textSizePreference.scaleFactor
            val showOfflineBanner = !state.rates.hasRealRates && !state.isRefreshing
            val useExpandedBento = (adaptive.isExpanded || containerWidth >= 760.dp) && containerHeight >= 460.dp && effectiveFontScale <= 1.35f
            val useCompactLandscape = !useExpandedBento && containerWidth >= 680.dp && containerWidth > containerHeight && containerHeight >= 340.dp && effectiveFontScale <= 1.35f
            val minFluidPortraitHeight = if (showOfflineBanner) 560.dp else 490.dp
            val useFluidPortrait = !useExpandedBento && !useCompactLandscape && containerHeight >= minFluidPortraitHeight && effectiveFontScale <= 1.35f
            val compactLayout = containerHeight < 620.dp
            val spaciousLayout = containerHeight > 800.dp

            val sectionGap = when {
                compactLayout -> KambioSpacing.Small
                spaciousLayout -> KambioSpacing.Standard
                else -> KambioSpacing.Medium
            }
            val cardVertPad = when {
                compactLayout -> KambioSpacing.Small
                spaciousLayout -> KambioSpacing.CardPadding
                else -> KambioSpacing.Medium
            }
            val converterGap = if (compactLayout) KambioSpacing.Small else KambioSpacing.Medium
            val keypadRowGap = if (spaciousLayout) KambioSpacing.Medium else KambioSpacing.Small
            val sourceMaxFont = when {
                compactLayout -> 32.sp
                spaciousLayout -> 40.sp
                else -> 36.sp
            }
            val resultMaxFont = when {
                compactLayout -> 30.sp
                spaciousLayout -> 38.sp
                else -> 34.sp
            }

            val converterBlock: @Composable (Modifier, Boolean) -> Unit = { blockModifier, fillCardHeight ->
                ConverterCardsWithCenteredSwap(
                    gap = converterGap,
                    modifier = blockModifier
                        .tourTarget(TourTargetId.CONVERTER_CARD)
                        .testTag("conversion_hero_card"),
                    topCard = {
                        // CARD 1 — SOURCE CURRENCY (animated swap transition)
                        SculptedConverterCard(isDark = isDark, fillHeight = fillCardHeight) {
                            Column(
                                modifier = Modifier
                                    .then(if (fillCardHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
                                    .padding(horizontal = KambioSpacing.CardPadding, vertical = cardVertPad),
                                verticalArrangement = if (fillCardHeight) {
                                    Arrangement.SpaceBetween
                                } else {
                                    Arrangement.spacedBy(KambioSpacing.Micro)
                                }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    AnimatedContent(
                                        targetState = state.fromCurrency,
                                        transitionSpec = {
                                            (slideInVertically(tween(340)) { -it / 3 } + fadeIn(tween(300))) togetherWith
                                                (slideOutVertically(tween(280)) { it / 3 } + fadeOut(tween(240)))
                                        },
                                        label = "from_currency_swap"
                                    ) { cur ->
                                        CurrencySelectorPill(
                                            selected = cur,
                                            currencies = state.preferences.favoriteCurrencies,
                                            onSelect = onFromCurrencyChange,
                                            testTag = "from_currency_selector",
                                            showBadgeOutside = true
                                        )
                                    }

                                    KambioAnimatedValue(
                                        targetValue = state.ratePairText,
                                        contentAlignment = Alignment.CenterEnd,
                                        modifier = Modifier.padding(start = KambioSpacing.Small)
                                    ) { animatedRatePair ->
                                        Text(
                                            text = animatedRatePair,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(KambioSpacing.Micro)
                                ) {
                                    AutoSizeMoneyText(
                                        text = state.displayInput,
                                        style = MaterialTheme.typography.displayLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxFontSize = sourceMaxFont,
                                        minFontSize = 18.sp,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("source_amount_display")
                                    )

                                    if (state.inputError != null) {
                                        Text(
                                            text = state.inputError,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CoralAccent,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    },
                    bottomCard = {
                        // CARD 2 — SIGNATURE DEEP PETROL TEAL HERO RESULT CARD (#194756) + APRICOT DROPLET SWITCH
                        SculptedConverterCard(isDark = isDark, isHeroResult = true, fillHeight = fillCardHeight) {
                            Column(
                                modifier = Modifier
                                    .then(if (fillCardHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
                                    .padding(horizontal = KambioSpacing.CardPadding, vertical = cardVertPad),
                                verticalArrangement = if (fillCardHeight) {
                                    Arrangement.SpaceBetween
                                } else {
                                    Arrangement.spacedBy(KambioSpacing.Micro)
                                }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    AnimatedContent(
                                        targetState = state.toCurrency,
                                        transitionSpec = {
                                            (slideInVertically(tween(340)) { it / 3 } + fadeIn(tween(300))) togetherWith
                                                (slideOutVertically(tween(280)) { -it / 3 } + fadeOut(tween(240)))
                                        },
                                        label = "to_currency_swap"
                                    ) { cur ->
                                        CurrencySelectorPill(
                                            selected = cur,
                                            currencies = state.preferences.favoriteCurrencies,
                                            onSelect = onToCurrencyChange,
                                            testTag = "to_currency_selector",
                                            showBadgeOutside = true,
                                            onDarkHero = true
                                        )
                                    }

                                    LiquidDropletSwitch(
                                        isUsdtActive = state.fromCurrency == Currency.USDT || state.toCurrency == Currency.USDT,
                                        onSelectBcv = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onQuickReferenceSelect(Currency.USD)
                                        },
                                        onSelectUsdt = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onQuickReferenceSelect(Currency.USDT)
                                        },
                                        onDarkHero = true
                                    )
                                }

                                // Tap-to-copy monumental output amount in crisp PureWhite on Deep Petrol
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clip(KambioRadius.InputShape)
                                        .clickable(
                                            enabled = state.rates.hasRealRates,
                                            role = Role.Button,
                                            onClick = {
                                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                clipboard?.setPrimaryClip(
                                                    ClipData.newPlainText("Conversión", state.formattedTargetAmount)
                                                )
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                copiedFeedback = true
                                            }
                                        )
                                ) {
                                    androidx.compose.animation.AnimatedVisibility(
                                        visible = copiedFeedback,
                                        enter = fadeIn(tween(150)),
                                        exit = fadeOut(tween(150))
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = ApricotAccent.copy(alpha = 0.24f)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(KambioSpacing.Micro),
                                                modifier = Modifier.padding(horizontal = KambioSpacing.Small, vertical = KambioSpacing.Micro)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = ApricotBright,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = "Copiado",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = ApricotBright
                                                )
                                            }
                                        }
                                    }

                                    AutoSizeMoneyText(
                                        text = state.formattedTargetAmount,
                                        style = MaterialTheme.typography.displayLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = PureWhite,
                                        maxFontSize = resultMaxFont,
                                        minFontSize = 17.sp,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("converted_amount_display")
                                    )
                                }
                            }
                        }
                    },
                    swapButton = {
                        val swapOrbBrush = Brush.linearGradient(
                            colors = listOf(ApricotBright, ApricotAccent, ApricotDeep)
                        )
                        val swapIconTint = PureWhite
                        val swapInteraction = remember { MutableInteractionSource() }
                        val swapPressed by swapInteraction.collectIsPressedAsState()
                        val pressScale by animateFloatAsState(
                            targetValue = if (swapPressed) 0.92f else 1f,
                            animationSpec = spring(dampingRatio = 0.72f, stiffness = 380f),
                            label = "swap_press_scale"
                        )

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .drawBehind {
                                    if (swapRingGlow.value > 0.01f) {
                                        drawCircle(
                                            color = ApricotBright.copy(alpha = (1f - swapRingGlow.value) * 0.58f),
                                            radius = (size.minDimension / 2f) * (1f + swapRingGlow.value * 0.72f)
                                        )
                                    }
                                }
                                .scale(pressScale * swapPulse.value)
                                .size(50.dp)
                                .shadow(
                                    elevation = 14.dp,
                                    shape = CircleShape,
                                    ambientColor = ApricotAccent.copy(alpha = 0.55f),
                                    spotColor = ApricotAccent.copy(alpha = 0.55f)
                                )
                                .clip(CircleShape)
                                .background(swapOrbBrush)
                                .border(3.5.dp, MaterialTheme.colorScheme.background, CircleShape)
                                .clickable(
                                    interactionSource = swapInteraction,
                                    indication = ripple(bounded = true, color = Color.White.copy(alpha = 0.35f)),
                                    role = Role.Button,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        swapRotationTarget += 180f
                                        scope.launch {
                                            swapPulse.snapTo(0.90f)
                                            swapPulse.animateTo(
                                                targetValue = 1f,
                                                animationSpec = spring(dampingRatio = 0.68f, stiffness = 300f)
                                            )
                                        }
                                        scope.launch {
                                            swapRingGlow.snapTo(0f)
                                            swapRingGlow.animateTo(1f, tween(560))
                                            swapRingGlow.snapTo(0f)
                                        }
                                        onSwapCurrencies()
                                    }
                                )
                                .testTag("swap_currencies_button")
                                .semantics { contentDescription = "Intercambiar monedas" }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapVert,
                                contentDescription = "Intercambiar monedas",
                                tint = swapIconTint,
                                modifier = Modifier
                                    .size(23.dp)
                                    .rotate(swapRotation)
                            )
                        }
                    }
                )
            }

            val offlineBannerBlock: @Composable (Modifier) -> Unit = { blockModifier ->
                Surface(
                    shape = KambioRadius.SubCardShape,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    border = BorderStroke(1.dp, CoralAccent.copy(alpha = 0.3f)),
                    modifier = blockModifier.testTag("no_rate_offline_card")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = KambioSpacing.Medium, vertical = KambioSpacing.Micro),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(KambioSpacing.Small),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudOff,
                                contentDescription = null,
                                tint = CoralAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Sin tasa real aún",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        TextButton(
                            onClick = { showManualDialog = true },
                            modifier = Modifier.testTag("home_enter_manual_rate_button")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(KambioSpacing.Micro))
                            Text("Tasa manual", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            val keypadBlock: @Composable (Modifier, Boolean, Dp) -> Unit = { blockModifier, fillKeypadHeight, keyCap ->
                IntegratedNumericKeypad(
                    formatStyle = style,
                    keyHeight = 50.dp,
                    maxKeyHeight = keyCap,
                    rowSpacing = keypadRowGap,
                    fillHeight = fillKeypadHeight,
                    onDigit = onDigit,
                    onDecimal = onDecimal,
                    onOperator = null,
                    onEquals = null,
                    isExpressionActive = false,
                    onBackspace = onBackspace,
                    onClear = onClear,
                    modifier = blockModifier
                )
            }

            val pullRefreshState = rememberPullToRefreshState()
            PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onRefreshRate()
                },
                state = pullRefreshState,
                indicator = {
                    PullToRefreshDefaults.Indicator(
                        state = pullRefreshState,
                        isRefreshing = state.isRefreshing,
                        containerColor = if (isDark) ObsidianDarkElevated else PureWhite,
                        color = ApricotAccent,
                        modifier = Modifier.align(Alignment.TopCenter)
                    )
                },
                modifier = Modifier.fillMaxSize()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    when {
                        useExpandedBento -> {
                            // Propuesta C: 12-Column Modular Bento Tablet Dashboard (7 cols left + 5 cols right)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = adaptive.maxSingleColumnWidth)
                                    .height(containerHeight)
                                    .padding(
                                        start = adaptive.horizontalPadding,
                                        end = adaptive.horizontalPadding,
                                        top = KambioSpacing.Small,
                                        bottom = KambioSpacing.Standard
                                    ),
                                horizontalArrangement = Arrangement.spacedBy(adaptive.paneGap),
                                verticalAlignment = Alignment.Top
                            ) {
                                // Left 7 columns: Converter + Brecha & Recent Op + 2x2 Live Market Watchlist
                                Column(
                                    modifier = Modifier
                                        .weight(7f)
                                        .fillMaxHeight(),
                                    verticalArrangement = Arrangement.spacedBy(KambioSpacing.Medium)
                                ) {
                                    converterBlock(
                                        Modifier
                                            .fillMaxWidth()
                                            .weight(1f),
                                        true
                                    )
                                    if (showOfflineBanner) {
                                        offlineBannerBlock(Modifier.fillMaxWidth())
                                    }
                                    HomeBentoSpreadAndRecentRow(
                                        comparison = activeComparison,
                                        latestOperation = state.recentOperations.firstOrNull(),
                                        style = style,
                                        onOpenComparator = { showComparatorDialog = true },
                                        onRepeatOperation = onRepeatOperation,
                                        onOpenHistory = onOpenHistory
                                    )
                                    if (state.marketTickers.isNotEmpty()) {
                                        HomeBentoMarketGrid(
                                            tickers = state.marketTickers,
                                            style = style,
                                            onClickAsset = onOpenMarketCharts,
                                            modifier = Modifier.tourTarget(TourTargetId.TOP_CAROUSEL)
                                        )
                                    }
                                }

                                // Right 5 columns: Tonal Keypad Pane (Quick Amounts + 3x4 Keypad + Save/Pago Movil) + 3x2 Tools Bento
                                Column(
                                    modifier = Modifier
                                        .weight(5f)
                                        .fillMaxHeight(),
                                    verticalArrangement = Arrangement.spacedBy(KambioSpacing.Medium)
                                ) {
                                    Surface(
                                        shape = KambioRadius.CardShape,
                                        color = if (isDark) ObsidianDarkSurface else Color(0xFFF6F4EE),
                                        border = BorderStroke(
                                            1.dp,
                                            if (isDark) Color.White.copy(alpha = 0.10f) else PetrolDeep.copy(alpha = 0.10f)
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f)
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(KambioSpacing.Medium),
                                            verticalArrangement = Arrangement.spacedBy(KambioSpacing.Small)
                                        ) {
                                            keypadBlock(
                                                Modifier
                                                    .fillMaxWidth()
                                                    .weight(1f),
                                                true,
                                                62.dp
                                            )
                                            HomeBentoQuickAmountsAndActions(
                                                pagoMovilBsAmount = state.pagoMovilBsAmount,
                                                pagoMovilCopiedFeedback = pagoMovilCopiedFeedback,
                                                hasRealRates = state.rates.hasRealRates,
                                                onQuickAmount = onQuickAmount,
                                                onSaveOperation = onSaveOperation,
                                                onCopyPagoMovil = ::copyForPagoMovil
                                            )
                                        }
                                    }

                                    HomeBentoQuickToolsStrip(
                                        activeTargetAlertsCount = activeTargetAlertsCount,
                                        onOpenMixedPayment = onOpenMixedPayment,
                                        onOpenBillSplitter = onOpenBillSplitter,
                                        onOpenTargetAlerts = onOpenTargetAlerts,
                                        onOpenChangeCalculator = onOpenChangeCalculator,
                                        onOpenOcrScanner = onOpenOcr,
                                        onOpenShoppingList = onOpenShoppingList
                                    )
                                }
                            }
                        }

                        useCompactLandscape -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 880.dp)
                                    .height(containerHeight)
                                    .padding(
                                        start = KambioSpacing.ScreenHorizontal,
                                        end = KambioSpacing.ScreenHorizontal,
                                        bottom = KambioSpacing.Small
                                    ),
                                horizontalArrangement = Arrangement.spacedBy(KambioSpacing.Standard),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1.1f)
                                        .fillMaxHeight(),
                                    verticalArrangement = Arrangement.spacedBy(sectionGap)
                                ) {
                                    if (state.marketTickers.isNotEmpty()) {
                                        MarketTwoCardCarousel(
                                            tickers = state.marketTickers,
                                            style = style,
                                            compact = true,
                                            onClickAsset = onOpenMarketCharts,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .tourTarget(TourTargetId.TOP_CAROUSEL)
                                        )
                                    }
                                    converterBlock(Modifier.fillMaxWidth().weight(1f), true)
                                    if (showOfflineBanner) {
                                        offlineBannerBlock(Modifier.fillMaxWidth())
                                    }
                                }

                                keypadBlock(
                                    Modifier
                                        .weight(0.9f)
                                        .fillMaxHeight(),
                                    true,
                                    64.dp
                                )
                            }
                        }

                        useFluidPortrait -> {
                            // Clean Compact phone & bounded Medium foldable workspace (Tools now live in their own tab!)
                            val portraitMaxWidth = if (adaptive.isMedium) 560.dp else KambioSpacing.MaxContentWidth
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = portraitMaxWidth)
                                    .height(containerHeight)
                                    .padding(bottom = KambioSpacing.Small),
                                verticalArrangement = Arrangement.spacedBy(sectionGap)
                            ) {
                                if (state.marketTickers.isNotEmpty()) {
                                    MarketTwoCardCarousel(
                                        tickers = state.marketTickers,
                                        style = style,
                                        compact = compactLayout,
                                        onClickAsset = onOpenMarketCharts,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = KambioSpacing.ScreenHorizontal)
                                            .tourTarget(TourTargetId.TOP_CAROUSEL)
                                    )
                                }

                                converterBlock(
                                    Modifier
                                        .fillMaxWidth()
                                        .weight(1.0f)
                                        .padding(horizontal = KambioSpacing.ScreenHorizontal),
                                    true
                                )

                                if (showOfflineBanner) {
                                    offlineBannerBlock(
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = KambioSpacing.ScreenHorizontal)
                                    )
                                }

                                keypadBlock(
                                    Modifier
                                        .fillMaxWidth()
                                        .weight(1.05f)
                                        .padding(horizontal = KambioSpacing.ScreenHorizontal),
                                    true,
                                    72.dp
                                )
                            }
                        }

                        else -> {
                            // Safe scrollable fallback for split-screen multi-window or large accessibility font scales
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = KambioSpacing.MaxContentWidth)
                                    .padding(bottom = KambioSpacing.Standard),
                                verticalArrangement = Arrangement.spacedBy(sectionGap)
                            ) {
                                if (state.marketTickers.isNotEmpty()) {
                                    MarketTwoCardCarousel(
                                        tickers = state.marketTickers,
                                        style = style,
                                        compact = true,
                                        onClickAsset = onOpenMarketCharts,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = KambioSpacing.ScreenHorizontal)
                                            .tourTarget(TourTargetId.TOP_CAROUSEL)
                                    )
                                }

                                converterBlock(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = KambioSpacing.ScreenHorizontal),
                                    false
                                )

                                if (showOfflineBanner) {
                                    offlineBannerBlock(
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = KambioSpacing.ScreenHorizontal)
                                    )
                                }

                                keypadBlock(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = KambioSpacing.ScreenHorizontal),
                                    false,
                                    64.dp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

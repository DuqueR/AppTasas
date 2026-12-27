package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.HistoryOperation
import com.example.domain.MoneyFormatter
import com.example.domain.model.Currency
import com.example.domain.model.MarketRateAsset
import com.example.domain.model.NumberFormatStyle
import com.example.domain.model.RateSourceType
import com.example.ui.components.AutoSizeMoneyText
import com.example.ui.components.CurrencySelectorPill
import com.example.ui.components.IntegratedNumericKeypad
import com.example.ui.components.LiquidDropletSwitch
import com.example.ui.components.MarketAssetCircleBadge
import com.example.ui.components.MiniSparkline
import com.example.ui.components.ShareCardPayload
import com.example.ui.components.ShareHelper
import com.example.ui.components.accentColor
import com.example.ui.theme.ApricotAccent
import com.example.ui.theme.ApricotBright
import com.example.ui.theme.ApricotDeep
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.ObsidianDarkElevated
import com.example.ui.theme.ObsidianDarkSurface
import com.example.ui.theme.PeachCream
import com.example.ui.theme.PeachDarkTint
import com.example.ui.theme.PetrolDarker
import com.example.ui.theme.PetrolDeep
import com.example.ui.theme.PositiveGreen
import com.example.ui.theme.PureWhite
import com.example.ui.theme.WarmShadowColor
import com.example.ui.viewmodel.AssetMarketSummary
import com.example.ui.viewmodel.CalculatorUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.math.BigDecimal

@Composable
fun HomeScreen(
    state: CalculatorUiState,
    onDigit: (String) -> Unit,
    onDecimal: () -> Unit,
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
    onBuildShareText: () -> String,
    onOpenOcr: () -> Unit,
    onOpenChangeCalculator: () -> Unit,
    onOpenShoppingList: () -> Unit,
    onOpenMarketCharts: (MarketRateAsset?) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHistory: () -> Unit,
    onRepeatOperation: (HistoryOperation) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isDark = LocalIsDarkTheme.current
    val scope = rememberCoroutineScope()
    val style = state.preferences.numberFormatStyle

    var showManualDialog by remember { mutableStateOf(false) }
    var copiedFeedback by remember { mutableStateOf(false) }
    var swapRotationTarget by remember { mutableFloatStateOf(0f) }
    var swapTriggerCount by remember { mutableIntStateOf(0) }
    val swapPulse = remember { Animatable(1f) }
    val swapRingGlow = remember { Animatable(0f) }

    val swapRotation by animateFloatAsState(
        targetValue = swapRotationTarget,
        animationSpec = spring(dampingRatio = 0.56f, stiffness = 360f),
        label = "swap_rotation"
    )

    LaunchedEffect(copiedFeedback) {
        if (copiedFeedback) {
            delay(1500)
            copiedFeedback = false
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
        // 1. Two-Tone Editorial Header ("Calculadora" Petrol + "Venezuela" Warm Apricot!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .widthIn(max = 640.dp)
                .padding(start = 18.dp, end = 8.dp, top = 6.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = MaterialTheme.colorScheme.onBackground)) {
                            append("Calculadora ")
                        }
                        withStyle(SpanStyle(color = if (isDark) ApricotBright else ApricotDeep)) {
                            append("Venezuela")
                        }
                    },
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 20.sp,
                        letterSpacing = (-0.4).sp
                    ),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val statusDotColor = when {
                        !state.rates.hasRealRates -> CoralAccent
                        state.rates.isOfflineFallback -> CoralAccent
                        else -> ApricotAccent
                    }
                    Box(
                        modifier = Modifier
                            .size(7.dp)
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
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSaveOperation()
                    },
                    enabled = state.rates.hasRealRates,
                    modifier = Modifier.testTag("save_conversion_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.BookmarkBorder,
                        contentDescription = "Guardar en historial",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val displaySource = if (state.rawInput.isBlank()) "0" else state.rawInput
                        ShareHelper.shareConversionCard(
                            context = context,
                            payload = ShareCardPayload.Conversion(
                                fromCode = state.fromCurrency.shortLabel,
                                fromName = state.fromCurrency.displayName,
                                fromAmount = "$displaySource ${state.fromCurrency.shortLabel}",
                                toCode = state.toCurrency.shortLabel,
                                toName = state.toCurrency.displayName,
                                toAmount = state.formattedTargetAmount,
                                rateLine = state.ratePairText,
                                sourceBadge = state.rates.sourceName,
                                timestampText = MoneyFormatter.formatRelativeUpdate(state.rates.updatedAtEpochMillis)
                            ),
                            darkTheme = isDark
                        )
                    },
                    enabled = state.rates.hasRealRates,
                    modifier = Modifier.testTag("share_conversion_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "Compartir imagen",
                        tint = if (isDark) ApricotBright else ApricotDeep,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onRefreshRate()
                    },
                    enabled = !state.isRefreshing,
                    modifier = Modifier.testTag("home_top_refresh_button")
                ) {
                    if (state.isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = ApricotAccent
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Actualizar tasas",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // 2. Adaptive Responsive Body — GUARANTEES Row 4 (',', '0', '⌫') is ALWAYS 100% visible!
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 640.dp)
        ) {
            // Tight cohesive vertical rhythm — zero dead void between quick tools and keypad,
            // and Row 4 (',', '0', '⌫') is always 100% visible above the floating bottom bar.
            val needsScroll = maxHeight < 572.dp
            val compactLayout = maxHeight < 630.dp
            val sectionGap = if (compactLayout) 8.dp else 11.dp
            val cardVertPad = if (compactLayout) 9.dp else 13.dp
            val keypadRowGap = if (compactLayout) 6.dp else 9.dp
            val keyHeight = when {
                maxHeight < 610.dp -> 48.dp
                maxHeight < 680.dp -> 52.dp
                maxHeight < 750.dp -> 56.dp
                else -> 60.dp
            }

            val bodyModifier = if (needsScroll) {
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 12.dp)
            } else {
                Modifier
                    .fillMaxSize()
                    .padding(bottom = 6.dp)
            }

            Column(
                modifier = bodyModifier,
                verticalArrangement = Arrangement.spacedBy(sectionGap)
            ) {
                // Top 2-Card Sliding Market Carousel (2 visible at a time: 1 slides out, next slides in!)
                if (state.marketTickers.isNotEmpty()) {
                    MarketTwoCardCarousel(
                        tickers = state.marketTickers,
                        style = style,
                        compact = compactLayout,
                        onClickAsset = onOpenMarketCharts,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp)
                    )
                }

                // Sculptural Two-Card Floating Converter with Dynamic Overlapping Swap Button
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .testTag("conversion_hero_card")
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        // CARD 1 — SOURCE CURRENCY (animated swap transition)
                        SculptedConverterCard(isDark = isDark) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = cardVertPad),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    AnimatedContent(
                                        targetState = state.fromCurrency,
                                        transitionSpec = {
                                            (slideInVertically { -it / 2 } + fadeIn(tween(180))) togetherWith
                                                (slideOutVertically { it / 2 } + fadeOut(tween(140)))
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

                                    Text(
                                        text = state.ratePairText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(start = 8.dp)
                                    )
                                }

                                val displayInput = if (state.rawInput.isBlank()) "0" else state.rawInput
                                AutoSizeMoneyText(
                                    text = displayInput,
                                    style = MaterialTheme.typography.displayLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxFontSize = if (compactLayout) 32.sp else 36.sp,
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

                        // CARD 2 — SIGNATURE DEEP PETROL TEAL HERO RESULT CARD (#194756) + APRICOT DROPLET SWITCH
                        SculptedConverterCard(isDark = isDark, isHeroResult = true) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = cardVertPad),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    AnimatedContent(
                                        targetState = state.toCurrency,
                                        transitionSpec = {
                                            (slideInVertically { it / 2 } + fadeIn(tween(180))) togetherWith
                                                (slideOutVertically { -it / 2 } + fadeOut(tween(140)))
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

                                // Tap-to-copy monumental output amount in crisp PureWhite on Deep Petrol!
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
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
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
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
                                        maxFontSize = if (compactLayout) 31.sp else 35.sp,
                                        minFontSize = 17.sp,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("converted_amount_display")
                                    )
                                }
                            }
                        }
                    }

                    // SIGNATURE WARM APRICOT GLOWING SWAP ORB (echoing the iconic warm amber orb in reference!)
                    val swapOrbBrush = Brush.linearGradient(
                        colors = listOf(ApricotBright, ApricotAccent, ApricotDeep)
                    )
                    val swapIconTint = PureWhite
                    val swapInteraction = remember { MutableInteractionSource() }
                    val swapPressed by swapInteraction.collectIsPressedAsState()
                    val pressScale by animateFloatAsState(
                        targetValue = if (swapPressed) 0.86f else 1f,
                        animationSpec = spring(dampingRatio = 0.48f, stiffness = 700f),
                        label = "swap_press_scale"
                    )

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(Alignment.Center)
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
                                    swapTriggerCount++
                                    swapRotationTarget += 180f
                                    scope.launch {
                                        swapPulse.snapTo(0.84f)
                                        swapPulse.animateTo(
                                            targetValue = 1f,
                                            animationSpec = spring(dampingRatio = 0.42f, stiffness = 520f)
                                        )
                                    }
                                    scope.launch {
                                        swapRingGlow.snapTo(0f)
                                        swapRingGlow.animateTo(1f, tween(420))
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

                // Honest First-Launch Offline Banner (Zero Dummy Data!)
                if (!state.rates.hasRealRates && !state.isRefreshing) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        border = BorderStroke(1.dp, CoralAccent.copy(alpha = 0.3f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp)
                            .testTag("no_rate_offline_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Tasa manual", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // 3 Balanced Editorial Bento Quick-Tool Pills (Peach · White · Peach)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SculptedToolPill(
                        label = "Escanear",
                        icon = Icons.Default.QrCodeScanner,
                        accentColor = ApricotDeep,
                        usePeachTint = true,
                        onClick = onOpenOcr,
                        testTag = "home_scan_price_button",
                        modifier = Modifier.weight(1f)
                    )
                    SculptedToolPill(
                        label = "Vuelto",
                        icon = Icons.Default.Payments,
                        accentColor = if (isDark) ApricotBright else PetrolDeep,
                        usePeachTint = false,
                        onClick = onOpenChangeCalculator,
                        testTag = "home_calculate_change_button",
                        modifier = Modifier.weight(1f)
                    )
                    SculptedToolPill(
                        label = "Lista",
                        icon = Icons.Default.ShoppingBag,
                        accentColor = PositiveGreen,
                        usePeachTint = true,
                        onClick = onOpenShoppingList,
                        testTag = "home_shopping_list_button",
                        modifier = Modifier.weight(1f)
                    )
                }

                // Tactile Sculpted Pill Numeric Keypad — directly below quick tools (no empty void!)
                IntegratedNumericKeypad(
                    formatStyle = style,
                    keyHeight = keyHeight,
                    rowSpacing = keypadRowGap,
                    onDigit = onDigit,
                    onDecimal = onDecimal,
                    onBackspace = onBackspace,
                    onClear = onClear,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun SculptedConverterCard(
    isDark: Boolean,
    isHeroResult: Boolean = false,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(28.dp)
    val shadowMod = Modifier.shadow(
        elevation = if (isHeroResult) 14.dp else if (isDark) 4.dp else 8.dp,
        shape = shape,
        ambientColor = if (isHeroResult) PetrolDeep.copy(alpha = 0.28f) else WarmShadowColor.copy(alpha = 0.08f),
        spotColor = if (isHeroResult) PetrolDeep.copy(alpha = 0.28f) else WarmShadowColor.copy(alpha = 0.08f)
    )

    val cardBrush = when {
        isHeroResult -> Brush.linearGradient(
            colors = listOf(
                PetrolDeep,
                Color(0xFF16404E),
                PetrolDarker
            )
        )
        isDark -> Brush.verticalGradient(
            colors = listOf(
                ObsidianDarkElevated.copy(alpha = 0.95f),
                ObsidianDarkSurface
            )
        )
        else -> Brush.verticalGradient(
            colors = listOf(PureWhite, Color(0xFFFCFBF9))
        )
    }

    val borderBrush = when {
        isHeroResult -> Brush.verticalGradient(
            colors = listOf(
                PureWhite.copy(alpha = 0.20f),
                ApricotAccent.copy(alpha = 0.14f),
                Color.White.copy(alpha = 0.05f)
            )
        )
        isDark -> Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.12f),
                Color.White.copy(alpha = 0.04f)
            )
        )
        else -> Brush.verticalGradient(
            colors = listOf(
                PureWhite,
                MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
            )
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(shadowMod)
            .clip(shape)
            .background(cardBrush)
            .drawBehind {
                // Subtle concentric watermark circles inside Petrol Hero card (signature motif from reference!)
                if (isHeroResult) {
                    val ringCenter1 = Offset(size.width * 0.92f, size.height * 0.18f)
                    drawCircle(
                        color = PureWhite.copy(alpha = 0.05f),
                        radius = size.height * 0.72f,
                        center = ringCenter1,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx())
                    )
                    drawCircle(
                        color = PureWhite.copy(alpha = 0.04f),
                        radius = size.height * 0.45f,
                        center = ringCenter1,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.2.dp.toPx())
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                ApricotAccent.copy(alpha = 0.14f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.08f, size.height * 0.88f),
                            radius = size.width * 0.45f
                        ),
                        radius = size.width * 0.45f,
                        center = Offset(size.width * 0.08f, size.height * 0.88f)
                    )
                }
            }
            .border(width = 1.dp, brush = borderBrush, shape = shape)
    ) {
        content()
    }
}

@Composable
private fun MarketTwoCardCarousel(
    tickers: List<AssetMarketSummary>,
    style: NumberFormatStyle,
    compact: Boolean,
    onClickAsset: (MarketRateAsset) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    var currentIndex by remember(tickers.size) { mutableIntStateOf(0) }
    var slideDirection by remember { mutableIntStateOf(1) } // 1 = forward (left), -1 = backward (right)
    var userInteractionTick by remember { mutableIntStateOf(0) }

    // Smooth auto-advance: every 3.4s, 1 card exits left and the next currency slides in from right
    LaunchedEffect(tickers.size, userInteractionTick) {
        if (tickers.size <= 2) return@LaunchedEffect
        while (true) {
            delay(3400L)
            slideDirection = 1
            currentIndex = (currentIndex + 1) % tickers.size
        }
    }

    var dragAccumulator by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(tickers.size) {
                    if (tickers.size <= 2) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { dragAccumulator = 0f },
                        onDragEnd = {
                            if (dragAccumulator < -45f) {
                                slideDirection = 1
                                currentIndex = (currentIndex + 1) % tickers.size
                                userInteractionTick++
                            } else if (dragAccumulator > 45f) {
                                slideDirection = -1
                                currentIndex = (currentIndex - 1 + tickers.size) % tickers.size
                                userInteractionTick++
                            }
                            dragAccumulator = 0f
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            dragAccumulator += dragAmount
                        }
                    )
                }
        ) {
            AnimatedContent(
                targetState = currentIndex,
                transitionSpec = {
                    if (slideDirection >= 0) {
                        (slideInHorizontally(tween(380)) { fullW -> fullW / 2 } + fadeIn(tween(300))) togetherWith
                            (slideOutHorizontally(tween(340)) { fullW -> -fullW / 2 } + fadeOut(tween(240)))
                    } else {
                        (slideInHorizontally(tween(380)) { fullW -> -fullW / 2 } + fadeIn(tween(300))) togetherWith
                            (slideOutHorizontally(tween(340)) { fullW -> fullW / 2 } + fadeOut(tween(240)))
                    }
                },
                label = "two_card_market_carousel"
            ) { idx ->
                val first = tickers[idx % tickers.size]
                val second = if (tickers.size > 1) tickers[(idx + 1) % tickers.size] else null

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MarketMiniChartCard(
                        summary = first,
                        style = style,
                        compact = compact,
                        usePeachCard = false,
                        onClick = { onClickAsset(first.asset) },
                        modifier = Modifier.weight(1f)
                    )
                    if (second != null) {
                        MarketMiniChartCard(
                            summary = second,
                            style = style,
                            compact = compact,
                            usePeachCard = true,
                            onClick = { onClickAsset(second.asset) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Subtle capsule pagination dots in Warm Apricot
        if (tickers.size > 2) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tickers.indices.forEach { dotIdx ->
                    val active = dotIdx == currentIndex
                    val dotWidth by animateDpAsState(
                        targetValue = if (active) 16.dp else 5.dp,
                        animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f),
                        label = "carousel_dot_w"
                    )
                    val dotColor by animateColorAsState(
                        targetValue = if (active) ApricotAccent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f),
                        label = "carousel_dot_c"
                    )
                    Box(
                        modifier = Modifier
                            .height(4.dp)
                            .width(dotWidth)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                }
            }
        }
    }
}

@Composable
private fun MarketMiniChartCard(
    summary: AssetMarketSummary,
    style: NumberFormatStyle,
    compact: Boolean,
    usePeachCard: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 700f),
        label = "mini_card_scale"
    )

    val accent = summary.asset.accentColor()
    val hasVal = summary.currentValue > BigDecimal.ZERO
    val formattedVal = when {
        !hasVal -> "—"
        summary.asset == MarketRateAsset.BTC -> "$${MoneyFormatter.formatNumber(summary.currentValue, style, 0)}"
        else -> "${MoneyFormatter.formatNumber(summary.currentValue, style, 2)} Bs"
    }

    val shape = RoundedCornerShape(20.dp)
    val shadowMod = if (!isDark) {
        Modifier.shadow(
            elevation = if (pressed) 2.dp else 5.dp,
            shape = shape,
            ambientColor = WarmShadowColor.copy(alpha = 0.07f),
            spotColor = WarmShadowColor.copy(alpha = 0.07f)
        )
    } else {
        Modifier
    }

    val cardBrush = when {
        isDark && usePeachCard -> Brush.linearGradient(
            colors = listOf(PeachDarkTint, Color(0xFF212224))
        )
        isDark -> Brush.linearGradient(
            colors = listOf(ObsidianDarkElevated.copy(alpha = 0.96f), ObsidianDarkSurface)
        )
        usePeachCard -> Brush.linearGradient(
            colors = listOf(PeachCream, Color(0xFFFFF5EA))
        )
        else -> Brush.verticalGradient(colors = listOf(PureWhite, Color(0xFFFCFBF9)))
    }

    Surface(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        interactionSource = interactionSource,
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(
            1.dp,
            when {
                pressed -> ApricotAccent.copy(alpha = 0.7f)
                usePeachCard && !isDark -> ApricotAccent.copy(alpha = 0.22f)
                usePeachCard && isDark -> ApricotAccent.copy(alpha = 0.28f)
                isDark -> Color.White.copy(alpha = 0.09f)
                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
            }
        ),
        modifier = modifier
            .scale(scale)
            .heightIn(min = if (compact) 54.dp else 58.dp)
            .then(shadowMod)
            .clip(shape)
            .background(cardBrush)
            .testTag("home_ticker_${summary.asset.id.lowercase()}")
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = 11.dp,
                vertical = if (compact) 7.dp else 8.dp
            ),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    MarketAssetCircleBadge(asset = summary.asset, size = 18.dp)
                    Text(
                        text = summary.asset.shortTitle,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (summary.sparklineValues.size >= 2) {
                    Spacer(modifier = Modifier.width(6.dp))
                    MiniSparkline(
                        values = summary.sparklineValues,
                        lineColor = accent,
                        modifier = Modifier
                            .width(38.dp)
                            .height(16.dp)
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = formattedVal,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                val deltaDouble = summary.changePercent7d.toDouble()
                if (summary.sparklineValues.size >= 2 && deltaDouble != 0.0) {
                    val isUp = deltaDouble > 0.0
                    val deltaColor = if (isUp) PositiveGreen else CoralAccent
                    val sign = if (isUp) "+" else ""
                    Surface(
                        shape = CircleShape,
                        color = deltaColor.copy(alpha = if (isDark) 0.18f else 0.13f)
                    ) {
                        Text(
                            text = "$sign${"%.1f".format(deltaDouble)}%",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                            fontWeight = FontWeight.Bold,
                            color = deltaColor,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SculptedToolPill(
    label: String,
    icon: ImageVector,
    accentColor: Color,
    usePeachTint: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.52f, stiffness = 750f),
        label = "tool_pill_scale"
    )
    val bgBrush = when {
        pressed -> Brush.linearGradient(
            colors = listOf(
                accentColor.copy(alpha = if (isDark) 0.28f else 0.18f),
                accentColor.copy(alpha = if (isDark) 0.16f else 0.10f)
            )
        )
        isDark && usePeachTint -> Brush.verticalGradient(
            colors = listOf(PeachDarkTint, Color(0xFF212022))
        )
        isDark -> Brush.verticalGradient(
            colors = listOf(ObsidianDarkElevated.copy(alpha = 0.95f), ObsidianDarkSurface)
        )
        usePeachTint -> Brush.verticalGradient(
            colors = listOf(PeachCream, Color(0xFFFFF5EB))
        )
        else -> Brush.verticalGradient(
            colors = listOf(PureWhite, Color(0xFFFAF8F4))
        )
    }

    Surface(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        interactionSource = interactionSource,
        shape = CircleShape,
        color = Color.Transparent,
        border = BorderStroke(
            width = if (pressed) 1.2.dp else 1.dp,
            color = when {
                pressed -> accentColor.copy(alpha = 0.65f)
                usePeachTint && !isDark -> ApricotAccent.copy(alpha = 0.24f)
                isDark -> Color.White.copy(alpha = 0.10f)
                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.50f)
            }
        ),
        modifier = modifier
            .scale(scale)
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(bgBrush)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = if (isDark) 0.22f else 0.14f))
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(15.dp)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (pressed) accentColor else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickManualRateDialog(
    initialBcv: String,
    initialUsdt: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var bcvText by remember { mutableStateOf(initialBcv) }
    var usdtText by remember { mutableStateOf(initialUsdt) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(26.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Ingresar tasa manual", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Úsala sin internet. Se mostrará claramente como Tasa manual hasta volver a modo automático.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = bcvText,
                    onValueChange = { bcvText = it },
                    label = { Text("USD BCV (Bs)") },
                    placeholder = { Text("Ej: 58,40") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = usdtText,
                    onValueChange = { usdtText = it },
                    label = { Text("USDT / Paralelo (opcional)") },
                    placeholder = { Text("Ej: 64,20") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(bcvText, usdtText) },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ApricotAccent,
                    contentColor = PureWhite
                )
            ) {
                Text("Guardar", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                shape = CircleShape
            ) {
                Text("Cancelar")
            }
        }
    )
}

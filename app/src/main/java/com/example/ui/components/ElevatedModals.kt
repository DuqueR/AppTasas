package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.coroutines.launch
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.AdaptiveTealAccentDark
import com.example.ui.theme.ApricotAccent
import com.example.ui.theme.ApricotBright
import com.example.ui.theme.ApricotDeep
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.DialogBorderDark
import com.example.ui.theme.DialogBorderLight
import com.example.ui.theme.DialogSurfaceDark
import com.example.ui.theme.DialogSurfaceLight
import com.example.ui.theme.EuroAccent
import com.example.ui.theme.KambioRadius
import com.example.ui.theme.KambioSpacing
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.LocalKambioAdaptive
import com.example.ui.theme.PeachCream
import com.example.ui.theme.PeachDarkTint
import com.example.ui.theme.PetrolDeep
import com.example.ui.theme.PopupScrimColor
import com.example.ui.theme.PositiveGreen
import com.example.ui.theme.PureWhite

/**
 * Unified elevated high-contrast modal dialog with dark backdrop scrim, distinct elevated surface,
 * crisp visible border, automatic keyboard avoidance (imePadding), and internal scroll safety.
 */
@Composable
fun AppElevatedDialog(
    title: String,
    onDismiss: () -> Unit,
    subtitle: String? = null,
    headerIcon: ImageVector? = null,
    headerAccent: Color = ApricotAccent,
    confirmText: String? = null,
    confirmEnabled: Boolean = true,
    isDestructiveConfirm: Boolean = false,
    confirmTestTag: String? = null,
    onConfirm: (() -> Unit)? = null,
    dismissText: String = "Cancelar",
    showDismissButton: Boolean = true,
    showCloseIcon: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val adaptive = LocalKambioAdaptive.current
    val surfaceColor = if (isDark) DialogSurfaceDark else DialogSurfaceLight
    val borderColor = if (isDark) DialogBorderDark else DialogBorderLight
    val shape = KambioRadius.CardShape

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val enterProgress = remember { Animatable(0f) }
        val scrimAlpha = remember { Animatable(0f) }
        val smoothEasing = remember { CubicBezierEasing(0.16f, 1f, 0.3f, 1f) }

        LaunchedEffect(Unit) {
            launch { scrimAlpha.animateTo(1f, tween(240, easing = FastOutSlowInEasing)) }
            enterProgress.animateTo(1f, tween(320, easing = smoothEasing))
        }

        val p = enterProgress.value

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(PopupScrimColor.copy(alpha = PopupScrimColor.alpha * scrimAlpha.value))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = KambioSpacing.ScreenHorizontal, vertical = KambioSpacing.XLarge)
        ) {
            Surface(
                shape = shape,
                color = surfaceColor,
                border = BorderStroke(1.3.dp, borderColor),
                shadowElevation = 24.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = adaptive.dialogMaxWidth)
                    .graphicsLayer {
                        alpha = p
                        val s = 0.94f + 0.06f * p
                        scaleX = s
                        scaleY = s
                        translationY = (1f - p) * 24f
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(KambioSpacing.DialogPadding),
                    verticalArrangement = Arrangement.spacedBy(KambioSpacing.SectionGap)
                ) {
                    // Header row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap)
                    ) {
                        if (headerIcon != null) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(KambioRadius.InputShape)
                                    .background(headerAccent.copy(alpha = if (isDark) 0.22f else 0.14f))
                            ) {
                                Icon(
                                    imageVector = headerIcon,
                                    contentDescription = null,
                                    tint = if (isDark && headerAccent == PetrolDeep) AdaptiveTealAccentDark else headerAccent,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (!subtitle.isNullOrBlank()) {
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (showCloseIcon) {
                            IconButton(onClick = onDismiss) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Cerrar",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = borderColor.copy(alpha = if (isDark) 0.65f else 0.75f))

                    // Body
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap),
                        content = content
                    )

                    // Action Buttons
                    if (confirmText != null || showDismissButton) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = KambioSpacing.Micro),
                            horizontalArrangement = Arrangement.spacedBy(KambioSpacing.ItemGap),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (showDismissButton) {
                                OutlinedButton(
                                    onClick = onDismiss,
                                    shape = CircleShape,
                                    border = BorderStroke(1.dp, borderColor),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text(
                                        text = dismissText,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            if (confirmText != null && onConfirm != null) {
                                val btnBg = if (isDestructiveConfirm) CoralAccent else ApricotAccent
                                Button(
                                    onClick = onConfirm,
                                    enabled = confirmEnabled,
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = btnBg,
                                        contentColor = PureWhite
                                    ),
                                    modifier = Modifier
                                        .weight(1.15f)
                                        .heightIn(min = 48.dp)
                                        .let { if (confirmTestTag != null) it.testTag(confirmTestTag) else it }
                                ) {
                                    Text(
                                        text = confirmText,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Elevated high-contrast Snackbar host so save/copy/delete feedback is unmistakable in Light & Dark Mode.
 */
@Composable
fun AppElevatedSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    SnackbarHost(hostState = hostState, modifier = modifier) { data ->
        Snackbar(
            snackbarData = data,
            shape = KambioRadius.SubCardShape,
            containerColor = if (isDark) DialogSurfaceDark else PetrolDeep,
            contentColor = PureWhite,
            actionColor = ApricotBright,
            dismissActionContentColor = PureWhite.copy(alpha = 0.8f)
        )
    }
}

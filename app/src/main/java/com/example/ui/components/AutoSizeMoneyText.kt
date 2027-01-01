package com.example.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * Zero-flicker 2D single-line auto-sizing numeric text.
 * Computes the exact fitting font size synchronously via [rememberTextMeasurer]
 * respecting BOTH available width and bounded height, and automatically honoring
 * Kambio's [TextSizePreference] scale factor so figures never clip vertically or horizontally.
 */
@Composable
fun AutoSizeMoneyText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
    fontWeight: FontWeight? = style.fontWeight,
    textAlign: TextAlign = TextAlign.End,
    maxFontSize: TextUnit = TextUnit.Unspecified,
    minFontSize: TextUnit = 13.sp,
    stepGranularity: Float = 0.92f
) {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val themeScale = (MaterialTheme.typography.bodyMedium.fontSize.value / 14f)
        .coerceIn(0.88f, 1.20f)

    val effectiveMaxFontSize = when {
        maxFontSize != TextUnit.Unspecified -> (maxFontSize.value * themeScale).sp
        style.fontSize != TextUnit.Unspecified -> style.fontSize
        else -> (32f * themeScale).sp
    }

    val contentAlignment = when (textAlign) {
        TextAlign.Start, TextAlign.Left -> Alignment.CenterStart
        TextAlign.Center -> Alignment.Center
        else -> Alignment.CenterEnd
    }

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = contentAlignment
    ) {
        val maxWidthPx = constraints.maxWidth
        val hasBoundedHeight = constraints.hasBoundedHeight && constraints.maxHeight > 0
        val maxHeightPx = if (hasBoundedHeight) constraints.maxHeight.toFloat() else Float.POSITIVE_INFINITY

        val resolvedFontSize = remember(
            text,
            maxWidthPx,
            maxHeightPx,
            effectiveMaxFontSize,
            minFontSize,
            style,
            fontWeight,
            density.fontScale
        ) {
            if (maxWidthPx == Constraints.Infinity || maxWidthPx <= 0 || text.isEmpty()) {
                effectiveMaxFontSize
            } else {
                val baseStyle = style.copy(
                    fontWeight = fontWeight,
                    fontFeatureSettings = "tnum"
                )
                val maxPx = maxWidthPx.toFloat()
                val fullMeasure = textMeasurer.measure(
                    text = text,
                    style = baseStyle.copy(
                        fontSize = effectiveMaxFontSize,
                        lineHeight = effectiveMaxFontSize * 1.12f
                    ),
                    maxLines = 1,
                    softWrap = false
                )
                val fitsWidth = fullMeasure.size.width <= maxPx
                val fitsHeight = !hasBoundedHeight || fullMeasure.size.height <= maxHeightPx
                if (fitsWidth && fitsHeight) {
                    effectiveMaxFontSize
                } else {
                    val widthRatio = (maxPx / fullMeasure.size.width.coerceAtLeast(1).toFloat()) * 0.96f
                    val heightRatio = if (hasBoundedHeight) {
                        (maxHeightPx / fullMeasure.size.height.coerceAtLeast(1).toFloat()) * 0.94f
                    } else {
                        1f
                    }
                    val ratio = minOf(widthRatio, heightRatio)
                    val safeMinSp = if (hasBoundedHeight) {
                        minOf(minFontSize.value, (effectiveMaxFontSize.value * heightRatio).coerceAtLeast(10f))
                    } else {
                        minFontSize.value
                    }
                    var candidateSp = (effectiveMaxFontSize.value * ratio)
                        .coerceIn(safeMinSp, effectiveMaxFontSize.value)
                    var attempts = 0
                    while (attempts < 7 && candidateSp > safeMinSp) {
                        val measured = textMeasurer.measure(
                            text = text,
                            style = baseStyle.copy(
                                fontSize = candidateSp.sp,
                                lineHeight = (candidateSp * 1.12f).sp
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                        val okW = measured.size.width <= maxPx
                        val okH = !hasBoundedHeight || measured.size.height <= maxHeightPx
                        if (okW && okH) break
                        candidateSp = (candidateSp * stepGranularity).coerceAtLeast(safeMinSp)
                        attempts++
                    }
                    candidateSp.sp
                }
            }
        }

        Text(
            text = text,
            color = color,
            style = style.copy(
                fontSize = resolvedFontSize,
                lineHeight = resolvedFontSize * 1.12f,
                fontWeight = fontWeight,
                fontFeatureSettings = "tnum"
            ),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = textAlign,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

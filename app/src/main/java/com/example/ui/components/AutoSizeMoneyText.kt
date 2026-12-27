package com.example.ui.components

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * Single-line auto-sizing numeric text that smoothly shrinks its font size down to [minFontSize]
 * whenever the value gets long (e.g. 100.000.000,00 Bs), guaranteeing numbers NEVER truncate into "...".
 */
@Composable
fun AutoSizeMoneyText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
    fontWeight: FontWeight? = style.fontWeight,
    textAlign: TextAlign = TextAlign.End,
    maxFontSize: TextUnit = style.fontSize.takeIf { it != TextUnit.Unspecified } ?: 32.sp,
    minFontSize: TextUnit = 15.sp,
    stepGranularity: Float = 0.90f
) {
    var currentSize by remember(text, maxFontSize) { mutableStateOf(maxFontSize) }
    var readyToDraw by remember(text, maxFontSize) { mutableStateOf(false) }

    Text(
        text = text,
        color = color,
        style = style.copy(
            fontSize = currentSize,
            lineHeight = currentSize * 1.15f,
            fontWeight = fontWeight,
            fontFeatureSettings = "tnum"
        ),
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        textAlign = textAlign,
        onTextLayout = { result ->
            if (result.didOverflowWidth || result.hasVisualOverflow) {
                val nextSizeVal = (currentSize.value * stepGranularity).coerceAtLeast(minFontSize.value)
                if (nextSizeVal < currentSize.value - 0.25f) {
                    currentSize = nextSizeVal.sp
                } else {
                    readyToDraw = true
                }
            } else {
                readyToDraw = true
            }
        },
        modifier = modifier.drawWithContent {
            if (readyToDraw) drawContent()
        }
    )
}

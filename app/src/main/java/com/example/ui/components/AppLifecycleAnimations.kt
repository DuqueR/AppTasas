package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.ApricotAccent
import com.example.ui.theme.ApricotBright
import com.example.ui.theme.PetrolDarker
import com.example.ui.theme.PetrolDeep
import com.example.ui.theme.PetrolNightBg
import com.example.ui.theme.PureWhite
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Unhurried, velvety Kambio intro choreography that plays smoothly on launch
 * before dissolving seamlessly into the live interface with zero flicker.
 */
@Composable
fun KambioEntrySplashOverlay(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val logoScale = remember { Animatable(0.76f) }
    val logoAlpha = remember { Animatable(0f) }
    val ringExpand = remember { Animatable(0.84f) }
    val ringAlpha = remember { Animatable(0f) }
    val titleAlpha = remember { Animatable(0f) }
    val titleOffsetY = remember { Animatable(24f) }
    val containerAlpha = remember { Animatable(1f) }
    val exitLiftScale = remember { Animatable(1f) }

    val emphasizedDecel = remember { CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f) }
    val silkyEase = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }

    LaunchedEffect(Unit) {
        // Phase 1: Calm, silky emblem rise + gentle luminous Apricot halo
        launch {
            logoAlpha.animateTo(1f, tween(520, easing = emphasizedDecel))
        }
        launch {
            logoScale.animateTo(1f, tween(680, easing = emphasizedDecel))
        }
        launch {
            ringAlpha.animateTo(0.65f, tween(420, easing = FastOutSlowInEasing))
            ringAlpha.animateTo(0f, tween(920, easing = silkyEase))
        }
        launch {
            ringExpand.animateTo(1.72f, tween(1340, easing = silkyEase))
        }

        // Phase 2: Editorial two-tone Kambio wordmark + tagline glide up
        delay(260L)
        launch {
            titleAlpha.animateTo(1f, tween(520, easing = silkyEase))
        }
        launch {
            titleOffsetY.animateTo(0f, tween(580, easing = emphasizedDecel))
        }

        // Calm breathing hold so the brand arrival feels intentional and serene
        delay(1020L)

        // Phase 3: Velvety cross-dissolve into the live Home screen
        launch {
            exitLiftScale.animateTo(1.045f, tween(520, easing = silkyEase))
        }
        containerAlpha.animateTo(0f, tween(520, easing = FastOutSlowInEasing))
        onFinished()
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = containerAlpha.value }
            .background(
                Brush.radialGradient(
                    colors = listOf(PetrolDeep, PetrolDarker, PetrolNightBg),
                    radius = 1200f
                )
            )
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            ApricotAccent.copy(alpha = 0.22f * logoAlpha.value),
                            ApricotAccent.copy(alpha = 0.06f * logoAlpha.value),
                            Color.Transparent
                        ),
                        center = Offset(size.width / 2f, size.height * 0.46f),
                        radius = size.minDimension * 0.54f
                    )
                )
            }
            .testTag("kambio_entry_splash")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.graphicsLayer {
                scaleX = exitLiftScale.value
                scaleY = exitLiftScale.value
            }
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(136.dp)
                    .drawBehind {
                        if (ringAlpha.value > 0.01f) {
                            val baseRadius = size.minDimension * 0.36f
                            drawCircle(
                                color = ApricotBright.copy(alpha = ringAlpha.value * 0.68f),
                                radius = baseRadius * ringExpand.value,
                                style = Stroke(width = 2.2.dp.toPx())
                            )
                            drawCircle(
                                color = PureWhite.copy(alpha = ringAlpha.value * 0.24f),
                                radius = baseRadius * (0.86f + ringExpand.value * 0.62f),
                                style = Stroke(width = 1.3.dp.toPx())
                            )
                        }
                    }
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(102.dp)
                        .graphicsLayer {
                            scaleX = logoScale.value
                            scaleY = logoScale.value
                            alpha = logoAlpha.value
                        }
                        .shadow(
                            elevation = 20.dp,
                            shape = CircleShape,
                            ambientColor = ApricotAccent.copy(alpha = 0.48f),
                            spotColor = ApricotAccent.copy(alpha = 0.48f)
                        )
                        .clip(CircleShape)
                        .background(Color(0xFF175061))
                        .border(
                            width = 2.dp,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    ApricotBright.copy(alpha = 0.88f),
                                    PureWhite.copy(alpha = 0.28f),
                                    ApricotAccent.copy(alpha = 0.60f)
                                )
                            ),
                            shape = CircleShape
                        )
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.kambio_app_icon),
                        contentDescription = "Logo de Kambio",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.graphicsLayer {
                    alpha = titleAlpha.value
                    translationY = titleOffsetY.value
                }
            ) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = PureWhite)) {
                            append("Kam")
                        }
                        withStyle(SpanStyle(color = ApricotBright)) {
                            append("bio")
                        }
                    },
                    style = MaterialTheme.typography.displayMedium.copy(
                        letterSpacing = (-0.8).sp
                    ),
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Tus tasas al instante",
                    style = MaterialTheme.typography.bodyMedium,
                    color = PureWhite.copy(alpha = 0.74f)
                )
            }
        }
    }
}

/**
 * Unhurried, graceful Kambio farewell curtain when exiting from the root screen.
 */
@Composable
fun KambioExitTransitionOverlay(
    onExitComplete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val veilAlpha = remember { Animatable(0f) }
    val emblemScale = remember { Animatable(1.05f) }
    val contentAlpha = remember { Animatable(0f) }
    val ringContract = remember { Animatable(1.42f) }

    val silkyEase = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }

    LaunchedEffect(Unit) {
        // Phase 1: Soft deep petrol curtain rises smoothly while emblem eases in
        launch {
            veilAlpha.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
        }
        launch {
            contentAlpha.animateTo(1f, tween(340, easing = silkyEase))
        }
        launch {
            emblemScale.animateTo(0.98f, tween(420, easing = silkyEase))
        }
        launch {
            ringContract.animateTo(0.92f, tween(520, easing = silkyEase))
        }

        // Calm moment so "Hasta pronto" reads smoothly instead of flashing
        delay(560L)

        // Phase 2: Gentle contraction and dissolve into deep petrol right before Activity finish
        launch {
            emblemScale.animateTo(0.90f, tween(300, easing = silkyEase))
        }
        contentAlpha.animateTo(0f, tween(300, easing = FastOutSlowInEasing))
        onExitComplete()
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = veilAlpha.value }
            .background(
                Brush.radialGradient(
                    colors = listOf(PetrolDeep, PetrolDarker, PetrolNightBg),
                    radius = 1100f
                )
            )
            .testTag("kambio_exit_overlay")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.graphicsLayer {
                alpha = contentAlpha.value
                scaleX = emblemScale.value
                scaleY = emblemScale.value
            }
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(116.dp)
                    .drawBehind {
                        val baseRadius = size.minDimension * 0.36f
                        drawCircle(
                            color = ApricotBright.copy(alpha = 0.42f * contentAlpha.value),
                            radius = baseRadius * ringContract.value,
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF175061))
                        .border(1.8.dp, ApricotBright.copy(alpha = 0.70f), CircleShape)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.kambio_app_icon),
                        contentDescription = "Saliendo de Kambio",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = PureWhite)) {
                        append("Kam")
                    }
                    withStyle(SpanStyle(color = ApricotBright)) {
                        append("bio")
                    }
                },
                style = MaterialTheme.typography.headlineSmall.copy(letterSpacing = (-0.5).sp),
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Hasta pronto",
                style = MaterialTheme.typography.bodySmall,
                color = PureWhite.copy(alpha = 0.72f)
            )
        }
    }
}

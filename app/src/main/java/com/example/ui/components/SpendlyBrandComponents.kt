package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LocalSpendlyColors
import com.example.ui.theme.SpendlyBackground
import com.example.ui.theme.SpendlyCardBackground
import com.example.ui.theme.SpendlyPrimaryGreen
import com.example.ui.theme.SpendlySecondaryText

/**
 * Renders the official Spendly shield symbol from Page 2 of the Brand Identity PDF
 * with zero distortion and consistent container spacing.
 */
@Composable
fun SpendlySymbolBadge(
    modifier: Modifier = Modifier,
    containerSize: Dp = 44.dp,
    symbolPadding: Dp = 6.dp,
    cornerRadius: Dp = 12.dp,
    showContainer: Boolean = true
) {
    val spendlyColors = LocalSpendlyColors.current
    if (showContainer) {
        Surface(
            modifier = modifier.size(containerSize),
            shape = RoundedCornerShape(cornerRadius),
            color = SpendlyCardBackground,
            border = BorderStroke(1.dp, spendlyColors.primaryGreen.copy(alpha = 0.42f))
        ) {
            Image(
                painter = painterResource(id = R.drawable.spendly_official_symbol),
                contentDescription = "Spendly Symbol",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(symbolPadding)
            )
        }
    } else {
        Image(
            painter = painterResource(id = R.drawable.spendly_official_symbol),
            contentDescription = "Spendly Symbol",
            contentScale = ContentScale.Fit,
            modifier = modifier.size(containerSize)
        )
    }
}

/**
 * Renders the official SPENDLY. wordmark from Page 3 of the Brand Identity PDF.
 * Placed inside a dark brand surface if needed so the crisp white letters + mint dot
 * preserve exact official brand contrast regardless of theme mode.
 */
@Composable
fun SpendlyWordmark(
    modifier: Modifier = Modifier,
    height: Dp = 18.dp
) {
    Image(
        painter = painterResource(id = R.drawable.spendly_official_wordmark),
        contentDescription = "SPENDLY.",
        contentScale = ContentScale.Fit,
        modifier = modifier
            .height(height)
            .aspectRatio(980f / 150f)
    )
}

/**
 * Renders the compact official header lockup: Page 2 Symbol + Page 3 Wordmark
 * on an optional official #050B12/#101C29 pill so contrast & proportions never degrade.
 */
@Composable
fun SpendlyHeaderBrandPill(
    modifier: Modifier = Modifier,
    symbolSize: Dp = 28.dp,
    wordmarkHeight: Dp = 14.dp
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = SpendlyBackground,
        border = BorderStroke(1.dp, SpendlyPrimaryGreen.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(id = R.drawable.spendly_official_symbol),
                contentDescription = "Spendly Symbol",
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(symbolSize)
            )
            Spacer(Modifier.width(8.dp))
            SpendlyWordmark(height = wordmarkHeight)
        }
    }
}

/**
 * Renders the exact full Spendly logo lockup from Page 1 (Symbol + SPENDLY. + TRACK • PLAN • SAVE)
 * inside a consistent #050B12 container preserving original 1260:480 proportions.
 */
@Composable
fun SpendlyFullLogoCard(
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 20.dp,
    verticalPadding: Dp = 18.dp
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = SpendlyBackground,
        border = BorderStroke(1.dp, SpendlyPrimaryGreen.copy(alpha = 0.35f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            SpendlyPrimaryGreen.copy(alpha = 0.09f),
                            SpendlyBackground
                        )
                    )
                )
                .padding(horizontal = horizontalPadding, vertical = verticalPadding),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.spendly_official_logo),
                contentDescription = "Spendly Official Logo — Track, Plan, Save",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1260f / 480f)
            )
        }
    }
}

/**
 * Branded full-screen loading view matching the official Spendly #050B12 palette,
 * Page 2 symbol, and Page 3 wordmark.
 */
@Composable
fun SpendlyLoadingScreen(
    message: String = "Preparing your encrypted ledger...",
    modifier: Modifier = Modifier
) {
    val spendlyColors = LocalSpendlyColors.current
    val pulseTransition = rememberInfiniteTransition(label = "spendlyLoadingPulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "symbolScale"
    )
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.78f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "symbolAlpha"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        SpendlyPrimaryGreen.copy(alpha = 0.14f),
                        SpendlyBackground
                    )
                )
            )
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = 300.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = SpendlyCardBackground,
                border = BorderStroke(1.dp, spendlyColors.primaryGreen.copy(alpha = 0.42f)),
                modifier = Modifier
                    .size(92.dp)
                    .scale(pulseScale)
                    .alpha(pulseAlpha)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.spendly_official_symbol),
                    contentDescription = "Spendly Loading",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                )
            }
            Spacer(Modifier.height(20.dp))
            SpendlyWordmark(height = 22.dp)
            Spacer(Modifier.height(14.dp))
            LinearProgressIndicator(
                color = spendlyColors.primaryGreen,
                trackColor = SpendlyCardBackground,
                strokeCap = StrokeCap.Round,
                modifier = Modifier
                    .fillMaxWidth(0.68f)
                    .height(5.dp)
                    .clip(RoundedCornerShape(4.dp))
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = SpendlySecondaryText
            )
        }
    }
}

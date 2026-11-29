package com.kova.app.ui.splash

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.kova.app.R
import com.kova.app.ui.components.AmbientBackdrop
import com.kova.app.ui.theme.KovaCapsule
import com.kova.app.ui.theme.KovaMotionDuration
import com.kova.app.ui.theme.KovaIndigo
import com.kova.app.ui.theme.expressiveSpring
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Landing experience, in two phases:
 *  1. Intro - the Kova tile draws its "K" stroke by stroke while a scalloped
 *     expressive halo blooms behind it, the wordmark cascades in and the
 *     tagline fades up.
 *  2. Hero - a full-screen swipeable pager (brand, library, privacy) built
 *     from expressive capsules: gradient hero tiles, scalloped accents and
 *     a spring-driven page indicator.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SplashScreen(onContinue: () -> Unit) {
    var phase by remember { mutableIntStateOf(0) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        AmbientBackdrop(modifier = Modifier.matchParentSize(), intensity = 0.85f)
        AnimatedContent(
            targetState = phase,
            transitionSpec = {
                (fadeIn(animationSpec = tween(KovaMotionDuration.SLOW)) +
                    scaleIn(
                        initialScale = 0.97f,
                        animationSpec = tween(KovaMotionDuration.SLOW)
                    )) togetherWith fadeOut(animationSpec = tween(KovaMotionDuration.FAST))
            },
            label = "splashPhase"
        ) { current ->
            when (current) {
                0 -> IntroPane(onDone = { phase = 1 })
                else -> HeroPane(onContinue = onContinue)
            }
        }
    }
}

/**
 * A slow-rotating scalloped halo: the signature wavy-edge circle of
 * Material 3 Expressive, drawn on Canvas with a cosine bump radius.
 */
@Composable
fun ScallopHalo(
    haloSize: Dp,
    modifier: Modifier = Modifier,
    alpha: Float = 1f,
    bumps: Int = 10,
    amplitude: Float = 0.06f
) {
    val transition = rememberInfiniteTransition(label = "scallopSpin")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 24000, easing = LinearEasing)
        ),
        label = "scallopAngle"
    )
    val accent = MaterialTheme.colorScheme.primary
    Canvas(
        modifier = modifier
            .size(haloSize)
            .graphicsLayer { this.alpha = alpha }
    ) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val base = min(size.width, size.height) / 2f
        val path = Path()
        val steps = 240
        for (i in 0..steps) {
            val t = (i.toFloat() / steps) * 2f * Math.PI.toFloat()
            val r = base * (1f + amplitude * cos(bumps * t))
            val point = Offset(
                center.x + r * cos(t),
                center.y + r * sin(t)
            )
            if (i == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
        }
        path.close()
        rotate(degrees = angle, pivot = center) {
            drawPath(path = path, color = accent.copy(alpha = 0.16f))
        }
        rotate(degrees = -angle * 0.6f, pivot = center) {
            drawPath(path = path, color = accent.copy(alpha = 0.10f))
        }
    }
}

@Composable
private fun IntroPane(onDone: () -> Unit) {
    val drawProgress = remember { Animatable(0f) }
    val haloAlpha = remember { Animatable(0f) }
    val wordProgress = remember { Animatable(0f) }
    val taglineAlpha = remember { Animatable(0f) }
    val lineProgress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch { drawProgress.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
        launch {
            delay(200)
            haloAlpha.animateTo(1f, tween(560, easing = FastOutSlowInEasing))
        }
        launch {
            delay(450)
            wordProgress.animateTo(1f, tween(650, easing = FastOutSlowInEasing))
        }
        launch {
            delay(950)
            taglineAlpha.animateTo(1f, tween(420))
        }
        launch {
            lineProgress.animateTo(1f, tween(1750, easing = LinearEasing))
        }
        delay(1800)
        onDone()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.weight(1.2f))
        Box(contentAlignment = Alignment.Center) {
            ScallopHalo(haloSize = 300.dp, alpha = haloAlpha.value)
            Box(
                modifier = Modifier
                    .size(240.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.30f),
                                Color.Transparent
                            )
                        )
                    )
            )
            KovaLogo(logoSize = 132.dp, drawFraction = drawProgress.value)
        }
        Spacer(modifier = Modifier.height(30.dp))
        Row {
            "Kova".forEachIndexed { index, char ->
                val letterAlpha = ((wordProgress.value * 4f) - index).coerceIn(0f, 1f)
                Text(
                    text = char.toString(),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.graphicsLayer {
                        alpha = letterAlpha
                        translationY = (1f - letterAlpha) * 30f
                    }
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.tagline),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.graphicsLayer {
                alpha = taglineAlpha.value
                translationY = (1f - taglineAlpha.value) * 16f
            }
        )
        Spacer(modifier = Modifier.weight(1f))
        Box(
            modifier = Modifier
                .padding(horizontal = 64.dp)
                .fillMaxWidth()
                .height(5.dp)
                .clip(KovaCapsule)
                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.14f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .graphicsLayer {
                        scaleX = lineProgress.value
                        alpha = 0.95f
                    }
                    .clip(KovaCapsule)
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
        Spacer(modifier = Modifier.height(44.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HeroPane(onContinue: () -> Unit) {
    val pagerState = rememberPagerState(initialPage = 0) { 3 }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) { page ->
            val offset = (pagerState.currentPage - page) +
                pagerState.currentPageOffsetFraction
            when (page) {
                0 -> BrandPage(parallax = offset)
                1 -> LibraryPage(parallax = offset)
                else -> PrivacyPage(parallax = offset)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp)
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            PageIndicator(
                currentPage = pagerState.currentPage,
                pageCount = 3
            )
            Spacer(modifier = Modifier.height(24.dp))
            Button(
                onClick = onContinue,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp),
                shape = KovaCapsule,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White
                )
            ) {
                Text(
                    text = stringResource(R.string.landing_cta),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

/**
 * The brand hero: a tall gradient capsule tile holding the logo, floating
 * over a rotating scalloped halo - the alarm-clock card energy of
 * Material 3 Expressive, in Kova colors.
 */
@Composable
private fun BrandPage(parallax: Float) {
    val glow = rememberInfiniteTransition(label = "brandGlow")
    val glowAlpha by glow.animateFloat(
        initialValue = 0.18f,
        targetValue = 0.38f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "brandGlowAlpha"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { translationX = parallax * -40f },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.weight(1.0f))
        Box(contentAlignment = Alignment.Center) {
            ScallopHalo(haloSize = 320.dp, alpha = 0.9f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 36.dp)
                    .height(340.dp)
                    .clip(RoundedCornerShape(56.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                            ),
                            start = Offset(0f, 0f),
                            end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(210.dp)
                        .graphicsLayer { alpha = glowAlpha }
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(Color.White.copy(alpha = 0.5f), Color.Transparent)
                            )
                        )
                )
                KovaLogo(logoSize = 150.dp)
            }
        }
        Spacer(modifier = Modifier.height(28.dp))
        Text(
            text = stringResource(R.string.landing_page1_title),
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.tagline),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.weight(1f))
    }
}

@Composable
private fun LibraryPage(parallax: Float) {
    HeroPage(
        illustrationRes = R.drawable.ill_library,
        title = stringResource(R.string.landing_page2_title),
        caption = stringResource(R.string.landing_page2_caption),
        parallax = parallax
    )
}

@Composable
private fun PrivacyPage(parallax: Float) {
    HeroPage(
        illustrationRes = R.drawable.ill_privacy,
        title = stringResource(R.string.landing_page3_title),
        caption = stringResource(R.string.landing_page3_caption),
        parallax = parallax
    )
}

/**
 * Feature hero: the illustration sits inside an expressive extra-large
 * squircle filled with the accent container color, and a capsule chip
 * introduces the page title.
 */
@Composable
private fun HeroPage(
    illustrationRes: Int,
    title: String,
    caption: String,
    parallax: Float
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.weight(1.0f))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 36.dp)
                .height(340.dp)
                .graphicsLayer { translationX = parallax * -56f }
                .clip(RoundedCornerShape(56.dp))
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
            contentAlignment = Alignment.Center
        ) {
            ScallopHalo(haloSize = 240.dp, alpha = 0.55f)
            Image(
                painter = painterResource(illustrationRes),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp)
                    .graphicsLayer {
                        alpha = 1f - (abs(parallax) * 0.35f).coerceAtMost(0.6f)
                    }
            )
        }
        Spacer(modifier = Modifier.height(26.dp))
        Box(
            modifier = Modifier
                .clip(KovaCapsule)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                .padding(horizontal = 18.dp, vertical = 8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.graphicsLayer { translationX = parallax * -28f }
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = caption,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(horizontal = 40.dp)
                .graphicsLayer { translationX = parallax * -20f }
        )
        Spacer(modifier = Modifier.weight(1f))
    }
}

@Composable
private fun PageIndicator(currentPage: Int, pageCount: Int) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(pageCount) { index ->
            val width by animateDpAsState(
                targetValue = if (index == currentPage) 26.dp else 8.dp,
                animationSpec = expressiveSpring(),
                label = "indicatorWidth"
            )
            Box(
                modifier = Modifier
                    .height(9.dp)
                    .width(width)
                    .clip(KovaCapsule)
                    .background(
                        if (index == currentPage) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                        }
                    )
            )
        }
    }
}

/**
 * The Kova logo: a rounded tile filled with the brand diagonal gradient, a
 * subtle top-left highlight streak, a white "K" drawn with rounded strokes
 * and a small accent dot. Drawn entirely with Canvas. [drawFraction] lets
 * the splash intro reveal the "K" stroke by stroke (0 = nothing, 1 = done).
 */
@Composable
fun KovaLogo(logoSize: Dp, modifier: Modifier = Modifier, drawFraction: Float = 1f) {
    Box(
        modifier = modifier.size(logoSize),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val d = size.minDimension
            val corner = d * 0.24f
            val tile = Path().apply {
                addRoundRect(
                    androidx.compose.ui.geometry.RoundRect(
                        rect = androidx.compose.ui.geometry.Rect(0f, 0f, d, d),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(corner, corner)
                    )
                )
            }
            drawPath(
                path = tile,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF7C6CF2),
                        KovaIndigo,
                        Color(0xFF5546C2)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(d, d)
                )
            )
            clipPath(tile) {
                rotate(degrees = -32f, pivot = Offset(d * 0.22f, d * 0.2f)) {
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.18f),
                        topLeft = Offset(d * 0.02f, d * 0.02f),
                        size = Size(d * 0.42f, d * 0.14f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(d * 0.07f, d * 0.07f)
                    )
                }
            }
            val stroke = d * 0.08f
            val cap = StrokeCap.Round
            val stemX = d * 0.34f
            val fraction = drawFraction.coerceIn(0f, 1f)
            val strokes = listOf(
                Offset(stemX, d * 0.26f) to Offset(stemX, d * 0.74f),
                Offset(stemX, d * 0.5f) to Offset(d * 0.62f, d * 0.28f),
                Offset(stemX, d * 0.5f) to Offset(d * 0.62f, d * 0.72f)
            )
            val windows = listOf(
                0f to 0.42f,
                0.42f to 0.70f,
                0.70f to 1f
            )
            strokes.forEachIndexed { index, (from, to) ->
                val windowStart = windows[index].first
                val windowEnd = windows[index].second
                val local =
                    ((fraction - windowStart) / (windowEnd - windowStart)).coerceIn(0f, 1f)
                if (local > 0f) {
                    drawLine(
                        color = Color.White,
                        start = from,
                        end = Offset(
                            lerp(from.x, to.x, local),
                            lerp(from.y, to.y, local)
                        ),
                        strokeWidth = stroke,
                        cap = cap
                    )
                }
            }
            if (fraction >= 0.999f) {
                drawCircle(
                    color = Color.White,
                    radius = d * 0.03f,
                    center = Offset(d * 0.67f, d * 0.71f)
                )
            }
        }
    }
}

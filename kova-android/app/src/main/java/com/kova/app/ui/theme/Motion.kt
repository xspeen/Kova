package com.kova.app.ui.theme

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Whether full Material 3 Expressive motion (springy, physical settling)
 * is enabled. Provided by [KovaTheme] from the user's Settings choice;
 * animations read it instead of hard-coding behavior.
 */
val LocalExpressiveMotion = staticCompositionLocalOf { true }

/** Duration presets aligned with the M3 Expressive motion tokens. */
object KovaMotionDuration {
    const val FAST = 220
    const val NORMAL = 380
    const val SLOW = 560
}

/**
 * The signature Material 3 Expressive spatial spring: a fast, bouncy settle
 * used for elements moving into place (cards, pills, indicators).
 * Falls back to a smooth eased tween when the user turned motion down.
 */
@Composable
inline fun <reified T> expressiveSpring(): FiniteAnimationSpec<T> =
    if (LocalExpressiveMotion.current) {
        spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        )
    } else {
        tween(durationMillis = KovaMotionDuration.FAST, easing = FastOutSlowInEasing)
    }

/**
 * A gentler spring for large surfaces: settles quickly with a hint of
 * bounce, never a rubber-ball overshoot.
 */
@Composable
inline fun <reified T> gentleSpring(): FiniteAnimationSpec<T> =
    if (LocalExpressiveMotion.current) {
        spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessLow
        )
    } else {
        tween(durationMillis = KovaMotionDuration.NORMAL, easing = FastOutSlowInEasing)
    }

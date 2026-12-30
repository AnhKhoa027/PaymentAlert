package vn.paymentalert.app.ui.screens

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Pipeline #24 Counter Motion Final animation specs, matching Payment-Alert-P24.html keyframes:
 * - logoArrival: 820ms, scale 0.82 -> 1.10 -> 0.98 -> 1.0, rot -7 -> +5 -> -2.5 -> 0, alpha 0.4 -> 1.0
 * - slideArrival: 380ms, translateY 7dp -> 0dp, alpha 0.4 -> 1.0, delays 65 / 115 / 160ms
 * - logoChime: 770ms, rot 0 -> -9 -> +8 -> -5 -> +3 -> 0, scale 1 -> 1.07 -> 1.07 -> 1.03 -> 1.02 -> 1.0
 * - logoHalo: 720ms, circular gold border alpha 0.85 -> 0, scale 0.94 -> 1.4
 * - rowNotice: 1200ms, hold highlight 30% then fade to transparent
 * - button press: 130ms scale 0.975
 */
internal object CounterMotionSpec {
    const val LOGO_ARRIVAL_MS = 820
    const val SLIDE_ARRIVAL_MS = 380
    const val HERO_DELAY_MS = 65L
    const val QUICK_DELAY_MS = 115L
    const val LEDGER_DELAY_MS = 160L
    const val LOGO_CHIME_MS = 770
    const val LOGO_HALO_MS = 720
    const val ROW_NOTICE_MS = 1200
    const val PRESS_MS = 130

    val LogoArrivalEasing = CubicBezierEasing(0.19f, 0.75f, 0.3f, 1f)
    val SlideArrivalEasing = CubicBezierEasing(0.2f, 0.75f, 0.3f, 1f)
    val LogoChimeEasing = CubicBezierEasing(0.25f, 0.8f, 0.25f, 1f)
    val LogoPivot = TransformOrigin(0.62f, 0.58f)
}

internal fun Context.isSystemReducedMotion(): Boolean = try {
    Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
} catch (_: Exception) {
    false
}

@Composable
internal fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) { context.isSystemReducedMotion() }
}

@Immutable
internal class HomeEntryMotionState(reducedMotion: Boolean) {
    val logoScale = Animatable(if (reducedMotion) 1f else 0.82f)
    val logoRotation = Animatable(if (reducedMotion) 0f else -7f)
    val logoAlpha = Animatable(if (reducedMotion) 1f else 0.4f)
    val heroProgress = Animatable(if (reducedMotion) 1f else 0f)
    val quickProgress = Animatable(if (reducedMotion) 1f else 0f)
    val ledgerProgress = Animatable(if (reducedMotion) 1f else 0f)

    suspend fun settle() {
        logoScale.snapTo(1f)
        logoRotation.snapTo(0f)
        logoAlpha.snapTo(1f)
        heroProgress.snapTo(1f)
        quickProgress.snapTo(1f)
        ledgerProgress.snapTo(1f)
    }

    suspend fun play() {
        logoScale.snapTo(0.82f)
        logoRotation.snapTo(-7f)
        logoAlpha.snapTo(0.4f)
        heroProgress.snapTo(0f)
        quickProgress.snapTo(0f)
        ledgerProgress.snapTo(0f)
        coroutineScope {
            launch {
                logoScale.animateTo(
                    targetValue = 1f,
                    animationSpec = keyframes {
                        durationMillis = CounterMotionSpec.LOGO_ARRIVAL_MS
                        0.82f at 0 using CounterMotionSpec.LogoArrivalEasing
                        1.10f at (CounterMotionSpec.LOGO_ARRIVAL_MS * 0.38f).toInt() using CounterMotionSpec.LogoArrivalEasing
                        0.98f at (CounterMotionSpec.LOGO_ARRIVAL_MS * 0.66f).toInt() using CounterMotionSpec.LogoArrivalEasing
                        1f at CounterMotionSpec.LOGO_ARRIVAL_MS
                    },
                )
            }
            launch {
                logoRotation.animateTo(
                    targetValue = 0f,
                    animationSpec = keyframes {
                        durationMillis = CounterMotionSpec.LOGO_ARRIVAL_MS
                        (-7f) at 0 using CounterMotionSpec.LogoArrivalEasing
                        5f at (CounterMotionSpec.LOGO_ARRIVAL_MS * 0.38f).toInt() using CounterMotionSpec.LogoArrivalEasing
                        (-2.5f) at (CounterMotionSpec.LOGO_ARRIVAL_MS * 0.66f).toInt() using CounterMotionSpec.LogoArrivalEasing
                        0f at CounterMotionSpec.LOGO_ARRIVAL_MS
                    },
                )
            }
            launch {
                logoAlpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = (CounterMotionSpec.LOGO_ARRIVAL_MS * 0.38f).toInt(),
                        easing = CounterMotionSpec.LogoArrivalEasing,
                    ),
                )
            }
            launch {
                delay(CounterMotionSpec.HERO_DELAY_MS)
                heroProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(CounterMotionSpec.SLIDE_ARRIVAL_MS, easing = CounterMotionSpec.SlideArrivalEasing),
                )
            }
            launch {
                delay(CounterMotionSpec.QUICK_DELAY_MS)
                quickProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(CounterMotionSpec.SLIDE_ARRIVAL_MS, easing = CounterMotionSpec.SlideArrivalEasing),
                )
            }
            launch {
                delay(CounterMotionSpec.LEDGER_DELAY_MS)
                ledgerProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(CounterMotionSpec.SLIDE_ARRIVAL_MS, easing = CounterMotionSpec.SlideArrivalEasing),
                )
            }
        }
    }
}

@Composable
internal fun rememberHomeEntryMotion(
    visitKey: Int,
    reducedMotion: Boolean,
    homeSelected: Boolean,
    lifecycle: Lifecycle,
): HomeEntryMotionState {
    val motion = remember(visitKey, reducedMotion, lifecycle) { HomeEntryMotionState(reducedMotion) }
    LaunchedEffect(motion, homeSelected) {
        if (!homeSelected || reducedMotion) {
            motion.settle()
            return@LaunchedEffect
        }
        var played = false
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (played) return@repeatOnLifecycle
            played = true
            try {
                motion.play()
            } finally {
                withContext(NonCancellable) { motion.settle() }
            }
        }
    }
    return motion
}

internal class IncomingChimeMotionState {
    val rotation = Animatable(0f)
    val scale = Animatable(1f)
    val haloAlpha = Animatable(0f)
    val haloScale = Animatable(0.94f)
    val rowNoticeAlpha = Animatable(0f)
    var transactionId by mutableStateOf<String?>(null)
        private set

    suspend fun play(transactionId: String, reducedMotion: Boolean) {
        this.transactionId = transactionId
        try {
            if (reducedMotion) {
                rowNoticeAlpha.snapTo(1f)
                delay(CounterMotionSpec.ROW_NOTICE_MS.toLong())
            } else {
                animateChime()
            }
        } finally {
            this.transactionId = null
            withContext(NonCancellable) {
                rotation.snapTo(0f)
                scale.snapTo(1f)
                haloAlpha.snapTo(0f)
                haloScale.snapTo(0.94f)
                rowNoticeAlpha.snapTo(0f)
            }
        }
    }

    private suspend fun animateChime() {
        coroutineScope {
            launch {
                rotation.animateTo(
                    targetValue = 0f,
                    animationSpec = keyframes {
                        durationMillis = CounterMotionSpec.LOGO_CHIME_MS
                        0f at 0 using CounterMotionSpec.LogoChimeEasing
                        (-9f) at (CounterMotionSpec.LOGO_CHIME_MS * 0.18f).toInt() using CounterMotionSpec.LogoChimeEasing
                        8f at (CounterMotionSpec.LOGO_CHIME_MS * 0.36f).toInt() using CounterMotionSpec.LogoChimeEasing
                        (-5f) at (CounterMotionSpec.LOGO_CHIME_MS * 0.54f).toInt() using CounterMotionSpec.LogoChimeEasing
                        3f at (CounterMotionSpec.LOGO_CHIME_MS * 0.72f).toInt() using CounterMotionSpec.LogoChimeEasing
                        0f at CounterMotionSpec.LOGO_CHIME_MS
                    },
                )
            }
            launch {
                scale.animateTo(
                    targetValue = 1f,
                    animationSpec = keyframes {
                        durationMillis = CounterMotionSpec.LOGO_CHIME_MS
                        1f at 0 using CounterMotionSpec.LogoChimeEasing
                        1.07f at (CounterMotionSpec.LOGO_CHIME_MS * 0.18f).toInt() using CounterMotionSpec.LogoChimeEasing
                        1.07f at (CounterMotionSpec.LOGO_CHIME_MS * 0.36f).toInt() using CounterMotionSpec.LogoChimeEasing
                        1.03f at (CounterMotionSpec.LOGO_CHIME_MS * 0.54f).toInt() using CounterMotionSpec.LogoChimeEasing
                        1.02f at (CounterMotionSpec.LOGO_CHIME_MS * 0.72f).toInt() using CounterMotionSpec.LogoChimeEasing
                        1f at CounterMotionSpec.LOGO_CHIME_MS
                    },
                )
            }
            launch {
                haloScale.snapTo(0.94f)
                haloAlpha.snapTo(0.85f)
                launch {
                    haloScale.animateTo(1.4f, tween(CounterMotionSpec.LOGO_HALO_MS, easing = FastOutLinearInEasing))
                }
                launch {
                    haloAlpha.animateTo(0f, tween(CounterMotionSpec.LOGO_HALO_MS, easing = FastOutLinearInEasing))
                }
            }
            launch {
                rowNoticeAlpha.animateTo(
                    targetValue = 0f,
                    animationSpec = keyframes {
                        durationMillis = CounterMotionSpec.ROW_NOTICE_MS
                        1f at 0
                        1f at (CounterMotionSpec.ROW_NOTICE_MS * 0.30f).toInt()
                        0f at CounterMotionSpec.ROW_NOTICE_MS
                    },
                )
            }
        }
    }
}

internal fun Modifier.paSlideArrival(progress: Float): Modifier = graphicsLayer {
    val p = progress.coerceIn(0f, 1f)
    alpha = 0.4f + 0.6f * p
    translationY = (1f - p) * 7.dp.toPx()
}

@Composable
internal fun Modifier.paPressScale(
    interactionSource: MutableInteractionSource,
    reducedMotion: Boolean = rememberReducedMotion(),
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val targetScale = if (pressed && !reducedMotion) 0.975f else 1f
    val scale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else CounterMotionSpec.PRESS_MS),
        label = "paPressScale",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

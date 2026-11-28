package fr.spotifeur.presentation.components

import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Movie
import android.graphics.drawable.Animatable2
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.widget.ImageView
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private const val INTRO_ASSET = "srifyy_logo.gif"
private const val FALLBACK_DURATION_MS = 4050L
private const val SAFETY_MARGIN_MS = 350L
private val IntroBackground = Color.Black

/**
 * Full-screen animated intro displaying `srifyy_logo.gif` once per launch on a matching black
 * background while preserving the GIF's 1:1 aspect ratio without stretching or cropping.
 */
@Composable
fun StartupIntroOverlay(onFinished: () -> Unit) {
    val latestOnFinished by rememberUpdatedState(onFinished)
    var completed by remember { mutableStateOf(false) }
    val completeOnce = remember {
        {
            if (!completed) {
                completed = true
                latestOnFinished()
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    var isResumed by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isResumed = true
                Lifecycle.Event.ON_PAUSE -> isResumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(IntroBackground)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
        contentAlignment = Alignment.Center,
    ) {
        val logoSide = minOf(maxWidth, maxHeight)
        Box(
            modifier = Modifier.size(logoSide),
            contentAlignment = Alignment.Center,
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                AnimatedGifViewApi28(
                    isResumed = isResumed,
                    onFinished = completeOnce,
                )
            } else {
                AnimatedGifViewLegacy(
                    isResumed = isResumed,
                    onFinished = completeOnce,
                )
            }
            // Feather the 1:1 GIF perimeter so its #060607 canvas and corner accents blend
            // seamlessly into the full-screen pure black background without a visible box edge.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to IntroBackground,
                            0.055f to Color.Transparent,
                            0.945f to Color.Transparent,
                            1.0f to IntroBackground,
                        ),
                    ),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0.0f to IntroBackground,
                            0.055f to Color.Transparent,
                            0.945f to Color.Transparent,
                            1.0f to IntroBackground,
                        ),
                    ),
            )
        }
    }
}

@RequiresApi(Build.VERSION_CODES.P)
@Composable
private fun AnimatedGifViewApi28(
    isResumed: Boolean,
    onFinished: () -> Unit,
) {
    val context = LocalContext.current
    var drawable by remember { mutableStateOf<AnimatedImageDrawable?>(null) }
    var decodeFailed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val decoded = withContext(Dispatchers.IO) {
            runCatching {
                val source = ImageDecoder.createSource(context.assets, INTRO_ASSET)
                ImageDecoder.decodeDrawable(source) as? AnimatedImageDrawable
            }.getOrNull()
        }
        if (decoded == null) {
            decodeFailed = true
            onFinished()
        } else {
            decoded.repeatCount = 0
            drawable = decoded
        }
    }

    // Safety timer only advances while the screen is resumed, ensuring the full animation completes
    // even if a device drops Animatable2's onAnimationEnd callback.
    LaunchedEffect(drawable, isResumed, decodeFailed) {
        if (drawable == null || decodeFailed || !isResumed) return@LaunchedEffect
        delay(FALLBACK_DURATION_MS + SAFETY_MARGIN_MS)
        onFinished()
    }

    val currentDrawable = drawable
    if (currentDrawable != null) {
        var imageViewRef by remember { mutableStateOf<ImageView?>(null) }

        DisposableEffect(currentDrawable) {
            val callback = object : Animatable2.AnimationCallback() {
                override fun onAnimationEnd(d: Drawable?) {
                    onFinished()
                }
            }
            currentDrawable.registerAnimationCallback(callback)
            onDispose {
                currentDrawable.unregisterAnimationCallback(callback)
                currentDrawable.stop()
                imageViewRef?.setImageDrawable(null)
            }
        }

        LaunchedEffect(currentDrawable, isResumed) {
            if (isResumed) currentDrawable.start() else currentDrawable.stop()
        }

        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                ImageView(ctx).apply {
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    adjustViewBounds = false
                    cropToPadding = false
                    setPadding(0, 0, 0, 0)
                    setImageDrawable(currentDrawable)
                    imageViewRef = this
                }
            },
            update = { view ->
                if (view.drawable !== currentDrawable) {
                    view.setImageDrawable(currentDrawable)
                }
            },
            onRelease = { view ->
                view.setImageDrawable(null)
                if (imageViewRef === view) imageViewRef = null
            },
        )
    }
}

@Suppress("DEPRECATION")
@Composable
private fun AnimatedGifViewLegacy(
    isResumed: Boolean,
    onFinished: () -> Unit,
) {
    val context = LocalContext.current
    var movie by remember { mutableStateOf<Movie?>(null) }
    var elapsedMs by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        val decoded = withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open(INTRO_ASSET).use { Movie.decodeStream(it) }
            }.getOrNull()
        }
        if (decoded == null) {
            onFinished()
        } else {
            movie = decoded
        }
    }

    val currentMovie = movie ?: return
    val durationMs = remember(currentMovie) {
        currentMovie.duration().takeIf { it > 0 } ?: FALLBACK_DURATION_MS.toInt()
    }

    LaunchedEffect(currentMovie, isResumed) {
        if (!isResumed) return@LaunchedEffect
        var lastNanos = 0L
        while (elapsedMs < durationMs) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val deltaMs = ((frameNanos - lastNanos) / 1_000_000L).toInt().coerceIn(0, 100)
                    elapsedMs = (elapsedMs + deltaMs).coerceAtMost(durationMs)
                }
                lastNanos = frameNanos
            }
        }
        onFinished()
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val mw = currentMovie.width().takeIf { it > 0 } ?: return@Canvas
        val mh = currentMovie.height().takeIf { it > 0 } ?: return@Canvas
        val scale = minOf(size.width / mw.toFloat(), size.height / mh.toFloat())
        val dx = (size.width - mw * scale) / 2f
        val dy = (size.height - mh * scale) / 2f
        currentMovie.setTime(elapsedMs)
        drawIntoCanvas { canvas ->
            val native: Canvas = canvas.nativeCanvas
            native.save()
            native.translate(dx, dy)
            native.scale(scale, scale)
            currentMovie.draw(native, 0f, 0f)
            native.restore()
        }
    }
}

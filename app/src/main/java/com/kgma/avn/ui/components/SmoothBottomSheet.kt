package com.kgma.avn.ui.components

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmoothBottomSheet(
    visible: Boolean,
    wrapContent: Boolean = false,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    val backProgress = remember { Animatable(0f) }

    PredictiveBackHandler(enabled = visible) { progress ->
        try {
            progress.collect { event ->
                backProgress.snapTo(event.progress.coerceIn(0f, 1f))
            }
            onDismiss()
        } catch (_: CancellationException) {
            backProgress.animateTo(
                0f,
                spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
            )
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val maxH = maxHeight
        val halfH = maxH * 0.56f
        val fullH = maxH * 0.92f
        val density = LocalDensity.current
        val scope = rememberCoroutineScope()
        val halfOffsetPx = with(density) { (fullH - halfH).toPx() }
        val dismissOffsetPx = with(density) { (fullH - maxH * 0.30f).toPx() }
        val wrapDismissPx = with(density) { 100.dp.toPx() }
        val sheetOffsetPx = remember { Animatable(halfOffsetPx) }
        val wrapOffsetPx = remember { Animatable(0f) }

        LaunchedEffect(visible) {
            if (visible) {
                backProgress.snapTo(0f)
                wrapOffsetPx.snapTo(0f)
                sheetOffsetPx.snapTo(halfOffsetPx)
            }
        }

        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(200, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(180, easing = FastOutSlowInEasing))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val a = (0.45f * (1f - backProgress.value * 0.6f)).coerceIn(0f, 0.45f)
                        drawRect(Color.Black.copy(alpha = a))
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
        }

        AnimatedVisibility(
            visible = visible,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(
                animationSpec = tween(240, easing = FastOutSlowInEasing),
                initialOffsetY = { it }
            ),
            exit = slideOutVertically(
                animationSpec = tween(200, easing = FastOutSlowInEasing),
                targetOffsetY = { it }
            )
        ) {
            val sizeModifier = if (wrapContent) {
                Modifier.fillMaxWidth().heightIn(max = fullH)
            } else {
                Modifier.fillMaxWidth().height(fullH)
            }

            Surface(
                modifier = sizeModifier
                    .graphicsLayer {
                        val p = backProgress.value
                        val s = 1f - (p * 0.05f)
                        scaleX = s
                        scaleY = s
                        val baseOffset = if (wrapContent) wrapOffsetPx.value else sheetOffsetPx.value
                        translationY = baseOffset + (p * 220f)
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = BottomSheetDefaults.ContainerColor,
                tonalElevation = 0.dp
            ) {
                Column(
                    modifier = (if (wrapContent) Modifier.fillMaxWidth() else Modifier.fillMaxSize())
                        .navigationBarsPadding(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(wrapContent, halfOffsetPx, dismissOffsetPx, wrapDismissPx) {
                                detectVerticalDragGestures(
                                    onDragEnd = {
                                        scope.launch {
                                            if (wrapContent) {
                                                if (wrapOffsetPx.value > wrapDismissPx) {
                                                    onDismiss()
                                                } else {
                                                    wrapOffsetPx.animateTo(
                                                        0f,
                                                        spring(
                                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                                            stiffness = Spring.StiffnessMediumLow
                                                        )
                                                    )
                                                }
                                            } else {
                                                val cur = sheetOffsetPx.value
                                                when {
                                                    cur > dismissOffsetPx -> onDismiss()
                                                    cur < halfOffsetPx * 0.5f -> sheetOffsetPx.animateTo(
                                                        0f,
                                                        spring(
                                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                                            stiffness = Spring.StiffnessMediumLow
                                                        )
                                                    )
                                                    else -> sheetOffsetPx.animateTo(
                                                        halfOffsetPx,
                                                        spring(
                                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                                            stiffness = Spring.StiffnessMediumLow
                                                        )
                                                    )
                                                }
                                            }
                                        }
                                    }
                                ) { _, dragAmount ->
                                    scope.launch {
                                        if (wrapContent) {
                                            val next = (wrapOffsetPx.value + dragAmount).coerceAtLeast(0f)
                                            wrapOffsetPx.snapTo(next)
                                        } else {
                                            val next = (sheetOffsetPx.value + dragAmount)
                                                .coerceIn(0f, dismissOffsetPx * 1.15f)
                                            sheetOffsetPx.snapTo(next)
                                        }
                                    }
                                }
                            }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(36.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
                        )
                    }
                    if (wrapContent) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .pointerInput(wrapDismissPx) {
                                    detectVerticalDragGestures(
                                        onDragEnd = {
                                            scope.launch {
                                                if (wrapOffsetPx.value > wrapDismissPx) {
                                                    onDismiss()
                                                } else {
                                                    wrapOffsetPx.animateTo(
                                                        0f,
                                                        spring(
                                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                                            stiffness = Spring.StiffnessMediumLow
                                                        )
                                                    )
                                                }
                                            }
                                        }
                                    ) { _, dragAmount ->
                                        scope.launch {
                                            val next = (wrapOffsetPx.value + dragAmount).coerceAtLeast(0f)
                                            wrapOffsetPx.snapTo(next)
                                        }
                                    }
                                }
                        ) {
                            content()
                        }
                    } else {
                        val nestedConnection = remember(halfOffsetPx, dismissOffsetPx) {
                            object : NestedScrollConnection {
                                override fun onPreScroll(
                                    available: Offset,
                                    source: NestedScrollSource
                                ): Offset {
                                    if (source != NestedScrollSource.UserInput) return Offset.Zero
                                    if (available.y < 0f && sheetOffsetPx.value > 0.5f) {
                                        val prev = sheetOffsetPx.value
                                        val next = (prev + available.y).coerceIn(0f, dismissOffsetPx * 1.15f)
                                        val consumedY = next - prev
                                        scope.launch { sheetOffsetPx.snapTo(next) }
                                        return Offset(0f, consumedY)
                                    }
                                    return Offset.Zero
                                }

                                override fun onPostScroll(
                                    consumed: Offset,
                                    available: Offset,
                                    source: NestedScrollSource
                                ): Offset {
                                    if (source != NestedScrollSource.UserInput) return Offset.Zero
                                    if (available.y > 0f) {
                                        scope.launch {
                                            val next = (sheetOffsetPx.value + available.y)
                                                .coerceIn(0f, dismissOffsetPx * 1.15f)
                                            sheetOffsetPx.snapTo(next)
                                        }
                                        return Offset(0f, available.y)
                                    }
                                    return Offset.Zero
                                }

                                override suspend fun onPreFling(available: Velocity): Velocity {
                                    val cur = sheetOffsetPx.value
                                    if (cur > dismissOffsetPx || (cur > halfOffsetPx * 0.6f && available.y > 1200f)) {
                                        onDismiss()
                                        return available
                                    } else if (cur > 0.5f) {
                                        val target = if (cur < halfOffsetPx * 0.85f || available.y < -400f) 0f else halfOffsetPx
                                        sheetOffsetPx.animateTo(
                                            target,
                                            spring(
                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        )
                                        return available
                                    }
                                    return Velocity.Zero
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .nestedScroll(nestedConnection)
                        ) {
                            content()
                        }
                    }
                }
            }
        }
    }
}

package com.muhabbetkusum.app.ui.components

import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import com.muhabbetkusum.app.engine.BudgieBehaviorEngine
import com.muhabbetkusum.app.model.BudgieAppearance
import com.muhabbetkusum.app.model.BudgieBehavior
import com.muhabbetkusum.app.model.BudgieCareState
import com.muhabbetkusum.app.model.BudgiePose
import com.muhabbetkusum.app.render.RealisticBudgieRenderer

/**
 * Reusable 60 FPS Compose host for RealisticBudgieRenderer.
 * Supports direct tap-to-chirp and finger-stroke-to-pet interactions.
 */
@Composable
fun InteractiveBudgieStage(
    appearance: BudgieAppearance,
    careState: BudgieCareState,
    behaviorEngine: BudgieBehaviorEngine,
    modifier: Modifier = Modifier,
    drawPerch: Boolean = true,
    drawProps: Boolean = true,
    onTapBird: () -> Unit = {},
    onPetStroke: () -> Unit = {},
    onPetFinished: () -> Unit = {},
    onBehaviorChanged: (BudgieBehavior) -> Unit = {},
    onRequestSpontaneousNap: () -> Unit = {}
) {
    val renderer = remember { RealisticBudgieRenderer() }
    val drawRect = remember { RectF() }
    var pose by remember { mutableStateOf(BudgiePose()) }
    var latestCare by remember { mutableStateOf(careState) }
    latestCare = careState

    LaunchedEffect(behaviorEngine) {
        var lastNanos = 0L
        var lastReportedBehavior: BudgieBehavior? = null
        while (true) {
            withFrameNanos { frameNanos ->
                val dt = if (lastNanos == 0L) 0.016f else ((frameNanos - lastNanos) / 1_000_000_000f)
                lastNanos = frameNanos
                val next = behaviorEngine.step(
                    dtSec = dt,
                    careState = latestCare,
                    onRequestSpontaneousNap = onRequestSpontaneousNap
                )
                pose = next
                if (next.behavior != lastReportedBehavior) {
                    lastReportedBehavior = next.behavior
                    onBehaviorChanged(next.behavior)
                }
            }
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(onTap = { onTapBird() })
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = { onPetFinished() },
                    onDragCancel = { onPetFinished() },
                    onDrag = { change, _ ->
                        change.consume()
                        onPetStroke()
                    }
                )
            }
    ) {
        drawRect.set(0f, 0f, size.width, size.height)
        renderer.draw(
            canvas = drawContext.canvas.nativeCanvas,
            bounds = drawRect,
            appearance = appearance,
            pose = pose,
            drawPerch = drawPerch,
            drawProps = drawProps
        )
    }
}

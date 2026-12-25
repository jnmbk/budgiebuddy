package com.muhabbetkusum.app.ui.components

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.viewinterop.AndroidView
import com.muhabbetkusum.app.engine.BudgieBehaviorEngine
import com.muhabbetkusum.app.model.BudgieAppearance
import com.muhabbetkusum.app.model.BudgieBehavior
import com.muhabbetkusum.app.model.BudgieCareState
import com.muhabbetkusum.app.model.BudgiePose
import com.muhabbetkusum.app.render3d.BudgieGLTextureView
import java.util.concurrent.atomic.AtomicReference

/**
 * Reusable 60 FPS Compose host for our real-time transparent OpenGL ES 3D budgerigar engine.
 * Supports direct tap-to-chirp, finger-stroke petting, and optional 2nd companion 3D friend bird.
 */
@Composable
fun InteractiveBudgieStage(
    appearance: BudgieAppearance,
    careState: BudgieCareState,
    behaviorEngine: BudgieBehaviorEngine,
    modifier: Modifier = Modifier,
    companionAppearance: BudgieAppearance? = null,
    companionEngine: BudgieBehaviorEngine? = null,
    drawPerch: Boolean = true,
    drawProps: Boolean = true,
    onTapBird: () -> Unit = {},
    onPetStroke: () -> Unit = {},
    onPetFinished: () -> Unit = {},
    onBehaviorChanged: (BudgieBehavior) -> Unit = {},
    onRequestSpontaneousNap: () -> Unit = {}
) {
    val snapshotRef = remember {
        AtomicReference(
            BudgieGLTextureView.RenderSnapshot(
                appearance = appearance,
                pose = BudgiePose(),
                companionAppearance = companionAppearance,
                companionPose = if (companionAppearance != null) BudgiePose() else null,
                drawPerch = drawPerch,
                drawProps = drawProps
            )
        )
    }

    var latestAppearance by remember { mutableStateOf(appearance) }
    var latestCompanionAppearance by remember { mutableStateOf(companionAppearance) }
    var latestCare by remember { mutableStateOf(careState) }
    latestAppearance = appearance
    latestCompanionAppearance = companionAppearance
    latestCare = careState

    LaunchedEffect(behaviorEngine, companionEngine) {
        var lastNanos = 0L
        var lastReportedBehavior: BudgieBehavior? = null
        while (true) {
            withFrameNanos { frameNanos ->
                val dt = if (lastNanos == 0L) 0.016f else ((frameNanos - lastNanos) / 1_000_000_000f)
                lastNanos = frameNanos
                val nextPose = behaviorEngine.step(
                    dtSec = dt,
                    careState = latestCare,
                    onRequestSpontaneousNap = onRequestSpontaneousNap
                )
                val nextCompPose = if (latestCompanionAppearance != null && companionEngine != null) {
                    companionEngine.forceNightPreview = behaviorEngine.forceNightPreview
                    companionEngine.step(dtSec = dt, careState = latestCare)
                } else null

                snapshotRef.set(
                    BudgieGLTextureView.RenderSnapshot(
                        appearance = latestAppearance,
                        pose = nextPose,
                        companionAppearance = latestCompanionAppearance,
                        companionPose = nextCompPose,
                        drawPerch = drawPerch,
                        drawProps = drawProps,
                        lowPowerFps = nextPose.sleepTuckAmount > 0.85f
                    )
                )

                if (nextPose.behavior != lastReportedBehavior) {
                    lastReportedBehavior = nextPose.behavior
                    onBehaviorChanged(nextPose.behavior)
                }
            }
        }
    }

    var glViewRef by remember { mutableStateOf<BudgieGLTextureView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            glViewRef?.stopRenderThread()
            glViewRef = null
        }
    }

    Box(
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
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                BudgieGLTextureView(ctx).apply {
                    stateProvider = { snapshotRef.get() }
                    glViewRef = this
                }
            },
            update = { view ->
                view.stateProvider = { snapshotRef.get() }
            }
        )
    }
}

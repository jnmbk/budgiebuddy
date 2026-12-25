package com.muhabbetkusum.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.muhabbetkusum.app.engine.BudgieBehaviorEngine
import com.muhabbetkusum.app.engine.BudgieSleepAndCareLogic
import com.muhabbetkusum.app.model.BudgieAppearance
import com.muhabbetkusum.app.model.BudgieBehavior
import com.muhabbetkusum.app.model.BudgieCareState
import com.muhabbetkusum.app.ui.components.InteractiveBudgieStage

@Composable
fun HomeBudgieScreen(
    appearance: BudgieAppearance,
    careState: BudgieCareState,
    behaviorEngine: BudgieBehaviorEngine,
    onTapBird: () -> Unit,
    onPetStroke: () -> Unit,
    onPetFinished: () -> Unit,
    onFeed: () -> Unit,
    onWater: () -> Unit,
    onToggleNap: () -> Unit,
    onTriggerBehavior: (BudgieBehavior) -> Unit,
    onRequestSpontaneousNap: () -> Unit
) {
    var currentBehavior by remember { mutableStateOf(behaviorEngine.currentBehavior) }
    var nightPreview by remember { mutableStateOf(behaviorEngine.forceNightPreview) }

    val isNight = nightPreview || BudgieSleepAndCareLogic.isNightSleepNow(careState)
    val isDayNap = BudgieSleepAndCareLogic.isDayNapActive(careState)

    val stageBrush = if (isNight) {
        Brush.verticalGradient(listOf(Color(0xFF15243E), Color(0xFF213757), Color(0xFF2B4358)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFDBF0FA), Color(0xFFEEF8EE), Color(0xFFDDECD9)))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header row: bird name + live status + quick day/night sleep preview toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = careState.name,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = currentBehavior.labelTr,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                IconButton(onClick = {
                    nightPreview = !nightPreview
                    behaviorEngine.forceNightPreview = nightPreview
                }) {
                    Icon(
                        imageVector = if (nightPreview) Icons.Rounded.WbSunny else Icons.Rounded.NightsStay,
                        contentDescription = "Gece uyku önizleme",
                        tint = if (nightPreview) Color(0xFFE09F24) else MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Interactive Realistic Budgie Stage
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp),
            shape = RoundedCornerShape(28.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(stageBrush)
            ) {
                InteractiveBudgieStage(
                    appearance = appearance,
                    careState = careState,
                    behaviorEngine = behaviorEngine,
                    onTapBird = onTapBird,
                    onPetStroke = onPetStroke,
                    onPetFinished = onPetFinished,
                    onBehaviorChanged = { currentBehavior = it },
                    onRequestSpontaneousNap = onRequestSpontaneousNap
                )

                // Subtle touch hint at bottom of stage
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = if (isNight) Color(0x660B1526) else Color(0xCCFFFFFF)
                ) {
                    Text(
                        text = if (isNight) "Gece uykusunda — hafifçe dokunabilirsin"
                        else "Dokun: Ötsün  •  Parmakla okşa: Kendini sevdirsin",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isNight) Color(0xFFDCE6FA) else Color(0xFF284634)
                    )
                }
            }
        }

        // Primary 4 Care Actions (Yem, Su, Öt, Şekerleme)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CareActionButton(
                label = "Yem Ver",
                icon = Icons.Rounded.Grain,
                accent = Color(0xFFC98524),
                modifier = Modifier.weight(1f),
                onClick = onFeed
            )
            CareActionButton(
                label = "Su Ver",
                icon = Icons.Rounded.WaterDrop,
                accent = Color(0xFF248AC9),
                modifier = Modifier.weight(1f),
                onClick = onWater
            )
            CareActionButton(
                label = "Öt / Oyna",
                icon = Icons.Rounded.MusicNote,
                accent = Color(0xFF2E8B57),
                modifier = Modifier.weight(1f),
                onClick = onTapBird
            )
            CareActionButton(
                label = if (isDayNap) "Uyandır" else "Kestir",
                icon = Icons.Rounded.Bedtime,
                accent = Color(0xFF6B59B8),
                modifier = Modifier.weight(1f),
                onClick = onToggleNap
            )
        }

        // Clean 4-Metric Vitals Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    VitalBar(
                        label = "Tokluk",
                        value = careState.hunger,
                        color = Color(0xFFD69229),
                        modifier = Modifier.weight(1f)
                    )
                    VitalBar(
                        label = "Su",
                        value = careState.thirst,
                        color = Color(0xFF2D95D6),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    VitalBar(
                        label = "Mutluluk",
                        value = careState.happiness,
                        color = Color(0xFFD95B7A),
                        modifier = Modifier.weight(1f)
                    )
                    VitalBar(
                        label = "Enerji",
                        value = careState.energy,
                        color = Color(0xFF3E9C5C),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Authentic Budgerigar Movements Strip (1-tap trigger to watch any natural movement)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Doğal Hareketler",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            val quickBehaviors = remember {
                listOf(
                    "Kafa Salla" to BudgieBehavior.HEAD_BOB,
                    "Kanat Ger" to BudgieBehavior.WING_STRETCH,
                    "Tüy Kabart" to BudgieBehavior.FLUFF_SHUDDER,
                    "Tüy Bakımı" to BudgieBehavior.PREENING,
                    "Tek Ayak" to BudgieBehavior.ONE_FOOT_REST,
                    "Kanat Çırp" to BudgieBehavior.WING_FLAP,
                    "Gaga Gıcırdat" to BudgieBehavior.BEAK_GRINDING,
                    "Esne" to BudgieBehavior.YAWNING
                )
            }
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(end = 8.dp)
            ) {
                items(quickBehaviors) { (title, behavior) ->
                    AssistChip(
                        onClick = { onTriggerBehavior(behavior) },
                        label = { Text(title, style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun CareActionButton(
    label: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier.height(64.dp),
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun VitalBar(
    label: String,
    value: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${(value * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Medium)
        }
        LinearProgressIndicator(
            progress = { value.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = color,
            trackColor = color.copy(alpha = 0.16f)
        )
    }
}

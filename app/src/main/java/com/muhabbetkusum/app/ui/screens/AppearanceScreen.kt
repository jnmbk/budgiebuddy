package com.muhabbetkusum.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.muhabbetkusum.app.engine.BudgieBehaviorEngine
import com.muhabbetkusum.app.model.BodyBuild
import com.muhabbetkusum.app.model.BudgieAppearance
import com.muhabbetkusum.app.model.BudgieCareState
import com.muhabbetkusum.app.model.BudgieCatalog
import com.muhabbetkusum.app.model.BudgieMutationPreset
import com.muhabbetkusum.app.model.CereType
import com.muhabbetkusum.app.model.ColorSwatch
import com.muhabbetkusum.app.model.EyeType
import com.muhabbetkusum.app.model.MutationCategory
import com.muhabbetkusum.app.model.ThroatSpotStyle
import com.muhabbetkusum.app.model.WingPattern
import com.muhabbetkusum.app.ui.components.InteractiveBudgieStage

/**
 * Simple, clean 3D Appearance Picker ("Tipini Seç"):
 * - Live 3D animated preview pinned at top
 * - Simple 1-row Body Build selector (İnce / Orta / İri Jumbo) + optional 2nd Friend switcher
 * - Just 2 tabs: "Hazır Türler" and "Kendi Rengini Seç"
 */
@Composable
fun AppearanceScreen(
    appearance: BudgieAppearance,
    companionAppearance: BudgieAppearance,
    careState: BudgieCareState,
    onAppearanceChange: (BudgieAppearance) -> Unit,
    onCompanionAppearanceChange: (BudgieAppearance) -> Unit,
    onToggleCompanion: (Boolean) -> Unit
) {
    var editingBirdIndex by remember { mutableIntStateOf(0) } // 0 = 1. Kuş, 1 = 2. Kuş (Arkadaş)
    if (!careState.companionEnabled && editingBirdIndex != 0) {
        editingBirdIndex = 0
    }

    val activeAppearance = if (editingBirdIndex == 0) appearance else companionAppearance
    val applyChange: (BudgieAppearance) -> Unit = { updated ->
        if (editingBirdIndex == 0) onAppearanceChange(updated) else onCompanionAppearanceChange(updated)
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedCategory by remember { mutableStateOf(MutationCategory.ALL) }
    val previewEngine = remember { BudgieBehaviorEngine() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header + 2nd friend quick toggle + Randomize
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Kuşunun Tipini Seç",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { onToggleCompanion(!careState.companionEnabled) }) {
                    Icon(Icons.Rounded.GroupAdd, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(if (careState.companionEnabled) "2 Kuş" else "+ Arkadaş")
                }
                TextButton(onClick = {
                    applyChange(BudgieCatalog.randomRealistic().copy(bodyBuild = activeAppearance.bodyBuild))
                }) {
                    Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("Rastgele")
                }
            }
        }

        // If 2nd companion bird is enabled, simple 1. Kuş / 2. Kuş selector
        if (careState.companionEnabled) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = editingBirdIndex == 0,
                    onClick = { editingBirdIndex = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                ) {
                    Text(
                        text = "1. ${careState.name}",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                SegmentedButton(
                    selected = editingBirdIndex == 1,
                    onClick = { editingBirdIndex = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                ) {
                    Text(
                        text = "2. ${careState.companionName}",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Live 3D Animated Preview Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(185.dp),
            shape = RoundedCornerShape(24.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0xFFE3F3FA), Color(0xFFF3FAF3))))
            ) {
                InteractiveBudgieStage(
                    appearance = activeAppearance,
                    careState = careState.copy(hunger = 1f, thirst = 1f),
                    behaviorEngine = previewEngine,
                    drawPerch = true,
                    drawProps = false,
                    onTapBird = { previewEngine.onTap(careState) }
                )
            }
        }

        // Simple 1-row Body Build selector (İnce / Orta / İri Jumbo)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Vücut:",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
            BodyBuild.entries.forEach { build ->
                FilterChip(
                    selected = activeAppearance.bodyBuild == build,
                    onClick = { applyChange(activeAppearance.copy(bodyBuild = build)) },
                    label = { Text(build.displayName, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }

        // Just 2 simple tabs: Ready Mutations vs 5-Part Simple Color Picker
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
            ) {
                Text("Hazır Türler")
            }
            SegmentedButton(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
            ) {
                Text("Kendi Rengini Seç")
            }
        }

        if (selectedTab == 0) {
            PresetsTabContent(
                currentAppearance = activeAppearance,
                selectedCategory = selectedCategory,
                onSelectCategory = { selectedCategory = it },
                onSelectPreset = { preset ->
                    applyChange(preset.appearance.copy(bodyBuild = activeAppearance.bodyBuild))
                }
            )
        } else {
            CustomFiveZoneTabContent(
                appearance = activeAppearance,
                onChange = applyChange
            )
        }
    }
}

@Composable
private fun PresetsTabContent(
    currentAppearance: BudgieAppearance,
    selectedCategory: MutationCategory,
    onSelectCategory: (MutationCategory) -> Unit,
    onSelectPreset: (BudgieMutationPreset) -> Unit
) {
    val filtered = remember(selectedCategory) {
        if (selectedCategory == MutationCategory.ALL) BudgieCatalog.presets
        else BudgieCatalog.presets.filter { it.category == selectedCategory }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(MutationCategory.entries) { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { onSelectCategory(cat) },
                    label = { Text(cat.displayName, style = MaterialTheme.typography.labelMedium) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            val rows = filtered.chunked(2)
            items(rows) { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowItems.forEach { preset ->
                        PresetCard(
                            preset = preset,
                            selected = currentAppearance.presetId == preset.id,
                            modifier = Modifier.weight(1f),
                            onClick = { onSelectPreset(preset) }
                        )
                    }
                    if (rowItems.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetCard(
    preset: BudgieMutationPreset,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val borderColor = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
    Card(
        modifier = modifier
            .border(2.dp, borderColor, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val a = preset.appearance
                listOf(a.headColor, a.upperBodyColor, a.lowerBodyColor, a.wingColor, a.tailColor).forEach { col ->
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(Color(col))
                            .border(0.8.dp, Color(0x33000000), CircleShape)
                    )
                }
            }
            Text(
                text = preset.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = preset.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CustomFiveZoneTabContent(
    appearance: BudgieAppearance,
    onChange: (BudgieAppearance) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 20.dp)
    ) {
        item {
            ColorSwatchRow(
                title = "1. Kafa / Yüz",
                swatches = BudgieCatalog.headSwatches,
                selectedArgb = appearance.headColor,
                onSelect = { onChange(appearance.copy(presetId = "custom", headColor = it)) }
            )
        }
        item {
            ColorSwatchRow(
                title = "2. Üst Gövde / Sırt",
                swatches = BudgieCatalog.bodySwatches,
                selectedArgb = appearance.upperBodyColor,
                onSelect = { onChange(appearance.copy(presetId = "custom", upperBodyColor = it)) }
            )
        }
        item {
            ColorSwatchRow(
                title = "3. Alt Gövde / Karın",
                swatches = BudgieCatalog.bodySwatches,
                selectedArgb = appearance.lowerBodyColor,
                onSelect = { onChange(appearance.copy(presetId = "custom", lowerBodyColor = it)) }
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ColorSwatchRow(
                    title = "4. Kanatlar",
                    swatches = BudgieCatalog.wingSwatches,
                    selectedArgb = appearance.wingColor,
                    onSelect = { onChange(appearance.copy(presetId = "custom", wingColor = it)) }
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(WingPattern.entries) { pattern ->
                        FilterChip(
                            selected = appearance.wingPattern == pattern,
                            onClick = {
                                val spots = if (pattern == WingPattern.CLEARWING) ThroatSpotStyle.NONE
                                else if (pattern == WingPattern.SPANGLE) ThroatSpotStyle.SUBTLE
                                else ThroatSpotStyle.CLASSIC
                                onChange(
                                    appearance.copy(
                                        presetId = "custom",
                                        wingPattern = pattern,
                                        throatSpots = spots
                                    )
                                )
                            },
                            label = { Text(pattern.displayName, style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }
            }
        }
        item {
            ColorSwatchRow(
                title = "5. Kuyruk",
                swatches = BudgieCatalog.tailSwatches,
                selectedArgb = appearance.tailColor,
                onSelect = { onChange(appearance.copy(presetId = "custom", tailColor = it)) }
            )
        }
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Gaga Üstü (Cinsiyet) & Göz",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(CereType.entries) { cere ->
                            FilterChip(
                                selected = appearance.cereType == cere,
                                onClick = { onChange(appearance.copy(presetId = "custom", cereType = cere)) },
                                label = { Text(cere.displayName, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(EyeType.entries) { eye ->
                            FilterChip(
                                selected = appearance.eyeType == eye,
                                onClick = { onChange(appearance.copy(presetId = "custom", eyeType = eye)) },
                                label = { Text(eye.displayName, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorSwatchRow(
    title: String,
    swatches: List<ColorSwatch>,
    selectedArgb: Int,
    onSelect: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(swatches) { swatch ->
                val isSelected = swatch.argb == selectedArgb
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clickable { onSelect(swatch.argb) }
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color(swatch.argb))
                            .border(
                                width = if (isSelected) 3.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else Color(0x33000000),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = swatch.name,
                                tint = if (isLightColor(swatch.argb)) Color(0xFF1A2A20) else Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = swatch.name.split(" ").first(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

private fun isLightColor(argb: Int): Boolean {
    val r = android.graphics.Color.red(argb)
    val g = android.graphics.Color.green(argb)
    val b = android.graphics.Color.blue(argb)
    return (0.299 * r + 0.587 * g + 0.114 * b) > 168
}

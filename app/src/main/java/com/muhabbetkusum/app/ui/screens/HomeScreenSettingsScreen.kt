package com.muhabbetkusum.app.ui.screens

import android.app.WallpaperManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.muhabbetkusum.app.model.BudgieBehavior
import com.muhabbetkusum.app.model.BudgieCareState
import com.muhabbetkusum.app.overlay.BudgieOverlayService
import com.muhabbetkusum.app.wallpaper.BudgieWallpaperService
import com.muhabbetkusum.app.widget.BudgieAppWidgetProvider

@Composable
fun HomeScreenSettingsScreen(
    careState: BudgieCareState,
    overlayActive: Boolean,
    onUpdateCare: ((BudgieCareState) -> BudgieCareState) -> Unit
) {
    val context = LocalContext.current
    var nameDraft by remember(careState.name) { mutableStateOf(careState.name) }
    var guideExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Ana Ekran & Ayarlar",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        // 1. Floating Home Screen Bird Card (Primary Mode)
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Layers, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Yüzen Kuş (Ana Ekran Üstü)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Text(
                    text = "Kuş doğrudan ekranında durur. Dokununca öter, okşayınca kendini sevdirir, basılı tutup taşıyabilir, çift dokunup yem/su verebilirsin.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Küçük" to 0.78f, "Orta" to 1.0f, "Büyük" to 1.24f).forEach { (label, scale) ->
                        FilterChip(
                            selected = kotlin.math.abs(careState.overlaySizeScale - scale) < 0.05f,
                            onClick = { onUpdateCare { it.copy(overlaySizeScale = scale) } },
                            label = { Text(label) }
                        )
                    }
                }

                Button(
                    onClick = {
                        if (overlayActive) {
                            BudgieOverlayService.stop(context)
                        } else if (!Settings.canDrawOverlays(context)) {
                            Toast.makeText(
                                context,
                                "Lütfen 'Diğer uygulamaların üzerinde göster' iznini açın",
                                Toast.LENGTH_LONG
                            ).show()
                            val intent = Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}")
                            )
                            context.startActivity(intent)
                        } else {
                            BudgieOverlayService.start(context)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(if (overlayActive) "Yüzen Kuşu Gizle" else "Ana Ekranda Yüzen Kuşu Başlat")
                }
            }
        }

        // 2. Live Wallpaper & Widget Quick Actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Card(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Wallpaper, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Canlı Duvar Kağıdı", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Ekstra izin olmadan ana ekranda dalda yaşar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FilledTonalButton(
                        onClick = {
                            val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
                                putExtra(
                                    WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                                    ComponentName(context, BudgieWallpaperService::class.java)
                                )
                            }
                            runCatching { context.startActivity(intent) }.onFailure {
                                context.startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER))
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Ayarla")
                    }
                }
            }

            Card(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Widgets, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Ana Ekran Widget'ı", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Dokununca canlanıp öter; kesintisiz hareket için Yüzen Kuş veya Duvar Kağıdı seç.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FilledTonalButton(
                        onClick = {
                            val mgr = AppWidgetManager.getInstance(context)
                            val provider = ComponentName(context, BudgieAppWidgetProvider::class.java)
                            if (mgr.isRequestPinAppWidgetSupported) {
                                mgr.requestPinAppWidget(provider, null, null)
                            } else {
                                Toast.makeText(
                                    context,
                                    "Ana ekranda boş alana basılı tutup Widget'lar menüsünden ekleyebilirsiniz.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Ekle")
                    }
                }
            }
        }

        // 3. Sleep, Sound & Care Preferences
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Uyku, Ses ve Bakım", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = {
                        nameDraft = it.take(18)
                        if (nameDraft.isNotBlank()) {
                            onUpdateCare { s -> s.copy(name = nameDraft.trim()) }
                        }
                    },
                    label = { Text("Kuşunun Adı") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Night sleep hour selectors
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Gece Uyku Saati", style = MaterialTheme.typography.bodyMedium)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilledTonalButton(onClick = {
                            onUpdateCare { it.copy(sleepStartHour = (it.sleepStartHour + 1) % 24) }
                        }) {
                            Text(String.format("%02d:00", careState.sleepStartHour))
                        }
                        Text("–")
                        FilledTonalButton(onClick = {
                            onUpdateCare { it.copy(sleepEndHour = (it.sleepEndHour + 1) % 24) }
                        }) {
                            Text(String.format("%02d:00", careState.sleepEndHour))
                        }
                    }
                }

                SettingSwitchRow(
                    title = "Gündüz arada şekerleme yapsın",
                    checked = careState.daytimeNapsEnabled,
                    onCheckedChange = { enabled -> onUpdateCare { it.copy(daytimeNapsEnabled = enabled) } }
                )

                SettingSwitchRow(
                    title = "Gece sessiz modu (uyurken kısık)",
                    checked = careState.nightQuietMode,
                    onCheckedChange = { enabled -> onUpdateCare { it.copy(nightQuietMode = enabled) } }
                )

                SettingSwitchRow(
                    title = "Yem & su nazik hatırlatmaları",
                    checked = careState.careNotificationsEnabled,
                    onCheckedChange = { enabled -> onUpdateCare { it.copy(careNotificationsEnabled = enabled) } }
                )

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Ses Seviyesi", style = MaterialTheme.typography.bodyMedium)
                        Text("${(careState.soundVolume * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                    }
                    Slider(
                        value = careState.soundVolume,
                        onValueChange = { v -> onUpdateCare { it.copy(soundVolume = v) } },
                        valueRange = 0f..1f
                    )
                }
            }
        }

        // 4. Expandable Authentic Budgerigar Body Language Guide
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { guideExpanded = !guideExpanded },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Muhabbet Kuşu Hareket Rehberi",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Icon(
                        imageVector = if (guideExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null
                    )
                }
                if (guideExpanded) {
                    Spacer(Modifier.height(10.dp))
                    BudgieBehavior.entries.forEachIndexed { idx, b ->
                        if (idx > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                        Text(b.guideTitle, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Text(
                            b.guideDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

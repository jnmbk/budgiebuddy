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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.muhabbetkusum.app.model.ScreenOffNotificationMode
import com.muhabbetkusum.app.overlay.BudgieOverlayService
import com.muhabbetkusum.app.wallpaper.BudgieWallpaperService
import com.muhabbetkusum.app.widget.BudgieAppWidgetProvider

@Composable
fun HomeScreenSettingsScreen(
    careState: BudgieCareState,
    overlayActive: Boolean,
    onUpdateCare: ((BudgieCareState) -> BudgieCareState) -> Unit,
    onRecallFloatingBird: () -> Unit
) {
    val context = LocalContext.current
    var nameDraft by remember(careState.name) { mutableStateOf(careState.name) }
    var companionNameDraft by remember(careState.companionName) { mutableStateOf(careState.companionName) }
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

        // 1. Floating Home Screen 3D Bird Card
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
                    Text("Yüzen 3D Kuş (Ana Ekran Üstü)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Text(
                    text = "Dokun: Ötsün • Okşa: Sevdirsin • Basılı tut: Taşı • Çift dokun: Yem/Su • Üst üste 5 hızlı dokunuş: Uçup 5 dk gizlenir.",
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

                if (overlayActive && careState.isHiddenNow()) {
                    OutlinedButton(
                        onClick = onRecallFloatingBird,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Uçup Giden Kuşu Hemen Geri Çağır")
                    }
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
                        "Gerçek 3D dallarda sürekli hareketli yaşar.",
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
                        "Dokununca canlanıp öter; arka plan şeffaf olabilir.",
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

        // 3. Companion, Widget Transparency, Sleep, Media Sound & Screen-Off Notifications
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Kuşlar, Uyku ve Bildirimler", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = {
                        nameDraft = it.take(18)
                        if (nameDraft.isNotBlank()) {
                            onUpdateCare { s -> s.copy(name = nameDraft.trim()) }
                        }
                    },
                    label = { Text(if (careState.companionEnabled) "1. Kuşun Adı" else "Kuşunun Adı") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                SettingSwitchRow(
                    title = "Yanına bir arkadaş daha ekle (2. Kuş)",
                    subtitle = "Tipini Seç ekranından ikisini de ayrı renklendirebilirsin.",
                    checked = careState.companionEnabled,
                    onCheckedChange = { enabled -> onUpdateCare { it.copy(companionEnabled = enabled) } }
                )

                if (careState.companionEnabled) {
                    OutlinedTextField(
                        value = companionNameDraft,
                        onValueChange = {
                            companionNameDraft = it.take(18)
                            if (companionNameDraft.isNotBlank()) {
                                onUpdateCare { s -> s.copy(companionName = companionNameDraft.trim()) }
                            }
                        },
                        label = { Text("2. Kuşun Adı") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                SettingSwitchRow(
                    title = "Widget için transparan arka plan",
                    subtitle = "Kart kutusunu kaldırıp kuşu doğrudan duvar kağıdının üstünde gösterir.",
                    checked = careState.widgetTransparentBg,
                    onCheckedChange = { enabled -> onUpdateCare { it.copy(widgetTransparentBg = enabled) } }
                )

                HorizontalDivider()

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
                    title = "Kuş sesleri açık",
                    subtitle = "Ses seviyesi doğrudan telefonunun Medya sesine bağlıdır.",
                    checked = careState.soundEnabled,
                    onCheckedChange = { enabled -> onUpdateCare { it.copy(soundEnabled = enabled) } }
                )

                SettingSwitchRow(
                    title = "Gece sessiz modu (uyurken kısık)",
                    checked = careState.nightQuietMode,
                    onCheckedChange = { enabled -> onUpdateCare { it.copy(nightQuietMode = enabled) } }
                )

                HorizontalDivider()

                SettingSwitchRow(
                    title = "Yem & su bildirimleri",
                    checked = careState.careNotificationsEnabled,
                    onCheckedChange = { enabled -> onUpdateCare { it.copy(careNotificationsEnabled = enabled) } }
                )

                if (careState.careNotificationsEnabled) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Ekran kapalıyken bildirim gönderimi",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(ScreenOffNotificationMode.entries) { mode ->
                                FilterChip(
                                    selected = careState.screenOffNotificationMode == mode,
                                    onClick = { onUpdateCare { it.copy(screenOffNotificationMode = mode) } },
                                    label = { Text(mode.displayName, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Expandable Budgerigar Behavior Guide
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
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

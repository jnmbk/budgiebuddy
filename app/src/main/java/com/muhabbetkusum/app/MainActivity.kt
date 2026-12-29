package com.muhabbetkusum.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.core.content.ContextCompat
import com.muhabbetkusum.app.audio.BudgieSoundEngine
import com.muhabbetkusum.app.data.BudgieRepository
import com.muhabbetkusum.app.engine.BudgieBehaviorEngine
import com.muhabbetkusum.app.engine.BudgieSleepAndCareLogic
import com.muhabbetkusum.app.model.BudgieBehavior
import com.muhabbetkusum.app.ui.screens.AppearanceScreen
import com.muhabbetkusum.app.ui.screens.HomeBudgieScreen
import com.muhabbetkusum.app.ui.screens.HomeScreenSettingsScreen
import com.muhabbetkusum.app.widget.BudgieAppWidgetProvider

class MainActivity : ComponentActivity() {

    private lateinit var repo: BudgieRepository
    private lateinit var soundEngine: BudgieSoundEngine
    private lateinit var behaviorEngine: BudgieBehaviorEngine
    private lateinit var companionEngine: BudgieBehaviorEngine
    private var initialTabState = mutableIntStateOf(0)

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* optional care notifications */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        volumeControlStream = AudioManager.STREAM_MUSIC
        enableEdgeToEdge()

        repo = BudgieRepository.getInstance(this)
        repo.refreshVitals()
        soundEngine = BudgieSoundEngine(this)
        behaviorEngine = BudgieBehaviorEngine(
            enableFiveTapFlyAway = false,
            onSoundRequest = { soundType ->
                val care = repo.careState.value
                val isNight = behaviorEngine.forceNightPreview || BudgieSleepAndCareLogic.isNightSleepNow(care)
                soundEngine.play(
                    type = soundType,
                    soundEnabled = care.soundEnabled,
                    isNightQuiet = isNight && care.nightQuietMode
                )
            }
        )
        companionEngine = BudgieBehaviorEngine(
            enableFiveTapFlyAway = false,
            onSoundRequest = { soundType ->
                val care = repo.careState.value
                val isNight = behaviorEngine.forceNightPreview || BudgieSleepAndCareLogic.isNightSleepNow(care)
                soundEngine.play(
                    type = soundType,
                    soundEnabled = care.soundEnabled,
                    isNightQuiet = isNight && care.nightQuietMode
                )
            }
        )

        handleIntent(intent)
        requestNotificationPermissionIfNeeded()

        setContent {
            MuhabbetKusumTheme {
                MainAppContent(
                    repo = repo,
                    behaviorEngine = behaviorEngine,
                    companionEngine = companionEngine,
                    selectedTab = initialTabState.intValue,
                    onTabSelected = { initialTabState.intValue = it },
                    onRefreshWidgets = { BudgieAppWidgetProvider.updateAllWidgets(this) }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        volumeControlStream = AudioManager.STREAM_MUSIC
        repo.refreshVitals()
    }

    override fun onDestroy() {
        soundEngine.release()
        super.onDestroy()
    }

    private fun handleIntent(intent: Intent?) {
        val tab = intent?.getIntExtra(EXTRA_OPEN_TAB, -1) ?: -1
        if (tab in 0..2) {
            initialTabState.intValue = tab
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    companion object {
        const val EXTRA_OPEN_TAB = "extra_open_tab"
    }
}

@Composable
private fun MuhabbetKusumTheme(content: @Composable () -> Unit) {
    val colors = lightColorScheme(
        primary = Color(0xFF2E7D4A),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFD2F0DA),
        onPrimaryContainer = Color(0xFF0E381E),
        secondary = Color(0xFF3E7FA6),
        secondaryContainer = Color(0xFFD6ECF8),
        background = Color(0xFFF6FAF6),
        surface = Color(0xFFFFFFFF),
        surfaceVariant = Color(0xFFE7F0E9)
    )
    MaterialTheme(colorScheme = colors, content = content)
}

@Composable
private fun MainAppContent(
    repo: BudgieRepository,
    behaviorEngine: BudgieBehaviorEngine,
    companionEngine: BudgieBehaviorEngine,
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
    onRefreshWidgets: () -> Unit
) {
    val appearance by repo.appearance.collectAsState()
    val companionAppearance by repo.companionAppearance.collectAsState()
    val careState by repo.careState.collectAsState()
    val overlayActive by repo.overlayActive.collectAsState()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { onTabSelected(0) },
                    icon = { Icon(Icons.Rounded.Pets, contentDescription = "Kuşum") },
                    label = { Text("Kuşum") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { onTabSelected(1) },
                    icon = { Icon(Icons.Rounded.Palette, contentDescription = "Tipini Seç") },
                    label = { Text("Tipini Seç") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { onTabSelected(2) },
                    icon = { Icon(Icons.Rounded.Home, contentDescription = "Ana Ekran") },
                    label = { Text("Ana Ekran") }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> HomeBudgieScreen(
                    appearance = appearance,
                    companionAppearance = if (careState.companionEnabled) companionAppearance else null,
                    careState = careState,
                    behaviorEngine = behaviorEngine,
                    companionEngine = companionEngine,
                    onTapBird = {
                        val woke = behaviorEngine.onTap(careState)
                        if (woke && BudgieSleepAndCareLogic.isDayNapActive(careState)) {
                            repo.wakeFromNap()
                            onRefreshWidgets()
                        }
                    },
                    onPetStroke = { behaviorEngine.onPetStroke(careState) },
                    onPetFinished = {
                        repo.petBird()
                        onRefreshWidgets()
                    },
                    onFeed = {
                        repo.feedBird()
                        val primaryNeedsFlight = behaviorEngine.isOnUpperBranch()
                        behaviorEngine.triggerBehavior(BudgieBehavior.EAT_SEEDS, playSound = true)
                        if (careState.companionEnabled) {
                            companionEngine.triggerBehavior(BudgieBehavior.CURIOUS_TILT, playSound = false)
                            val delay = if (primaryNeedsFlight) 4.4f else 3.2f
                            companionEngine.scheduleBehavior(BudgieBehavior.EAT_SEEDS, delaySec = delay, playSound = true)
                        }
                        onRefreshWidgets()
                    },
                    onWater = {
                        repo.waterBird()
                        val primaryNeedsFlight = behaviorEngine.isOnUpperBranch()
                        behaviorEngine.triggerBehavior(BudgieBehavior.DRINK_WATER, playSound = true)
                        if (careState.companionEnabled) {
                            companionEngine.triggerBehavior(BudgieBehavior.CURIOUS_TILT, playSound = false)
                            val delay = if (primaryNeedsFlight) 4.2f else 3.0f
                            companionEngine.scheduleBehavior(BudgieBehavior.DRINK_WATER, delaySec = delay, playSound = true)
                        }
                        onRefreshWidgets()
                    },
                    onToggleNap = {
                        if (BudgieSleepAndCareLogic.isDayNapActive(careState)) {
                            repo.wakeFromNap()
                            behaviorEngine.triggerBehavior(BudgieBehavior.WING_STRETCH, playSound = true)
                        } else {
                            repo.startDayNap(15)
                            behaviorEngine.triggerBehavior(BudgieBehavior.BEAK_GRINDING, playSound = true)
                        }
                        onRefreshWidgets()
                    },
                    onTriggerBehavior = { behavior ->
                        behaviorEngine.triggerBehavior(behavior, playSound = true)
                    },
                    onRequestSpontaneousNap = {
                        repo.startDayNap(15)
                        onRefreshWidgets()
                    },
                    onRenameBirds = { bird1Name, bird2Name ->
                        repo.updateCareState { it.copy(name = bird1Name, companionName = bird2Name) }
                        onRefreshWidgets()
                    }
                )

                1 -> AppearanceScreen(
                    appearance = appearance,
                    companionAppearance = companionAppearance,
                    careState = careState,
                    onAppearanceChange = { next ->
                        repo.updateAppearance(next)
                        onRefreshWidgets()
                    },
                    onCompanionAppearanceChange = { next ->
                        repo.updateCompanionAppearance(next)
                        onRefreshWidgets()
                    },
                    onToggleCompanion = { enabled ->
                        repo.updateCareState { it.copy(companionEnabled = enabled) }
                        onRefreshWidgets()
                    }
                )

                2 -> HomeScreenSettingsScreen(
                    careState = careState,
                    overlayActive = overlayActive,
                    onUpdateCare = { transform ->
                        repo.updateCareState(transform)
                        onRefreshWidgets()
                    },
                    onRecallFloatingBird = {
                        repo.recallBirdNow()
                    }
                )
            }
        }
    }
}

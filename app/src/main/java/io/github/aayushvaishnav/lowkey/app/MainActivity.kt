package io.github.aayushvaishnav.lowkey.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import io.github.aayushvaishnav.lowkey.LowkeyApp
import io.github.aayushvaishnav.lowkey.app.home.HomeScreen
import io.github.aayushvaishnav.lowkey.app.settings.HistoryManagerScreen
import io.github.aayushvaishnav.lowkey.app.settings.PrivacyAuditScreen
import io.github.aayushvaishnav.lowkey.app.settings.SettingsScreen
import io.github.aayushvaishnav.lowkey.app.settings.ShortcutsScreen
import io.github.aayushvaishnav.lowkey.app.studio.StudioScreen
import io.github.aayushvaishnav.lowkey.app.studio.ThemeEditorScreen
import io.github.aayushvaishnav.lowkey.app.ui.LowkeyColors
import io.github.aayushvaishnav.lowkey.app.ui.LowkeyCompanionTheme
import io.github.aayushvaishnav.lowkey.app.voice.VoiceHubScreen

enum class MainTab(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "Home", Icons.Rounded.Home),
    STUDIO("studio", "Studio", Icons.Rounded.Keyboard),
    VOICE("voice", "Voice AI", Icons.Rounded.Mic),
    SETTINGS("settings", "Settings", Icons.Rounded.Settings),
}

sealed interface SubRoute {
    data object None : SubRoute
    data class ThemeEditor(val themeId: String?) : SubRoute
    data object HistoryManager : SubRoute
    data object Shortcuts : SubRoute
    data object PrivacyAudit : SubRoute
}

class MainActivity : ComponentActivity() {

    private var initialTabState = mutableStateOf(MainTab.HOME)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState != null) {
            val savedTab = savedInstanceState.getString(KEY_SAVED_TAB)?.let {
                runCatching { MainTab.valueOf(it) }.getOrNull()
            }
            if (savedTab != null) {
                initialTabState.value = savedTab
            }
        } else {
            applyIntentTab(intent)
        }

        val app = application as LowkeyApp
        setContent {
            LowkeyCompanionTheme {
                LowkeyCompanionApp(app = app, externalTab = initialTabState.value) {
                    initialTabState.value = it
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_SAVED_TAB, initialTabState.value.name)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyIntentTab(intent)
    }

    private fun applyIntentTab(intent: Intent?) {
        val tab = when (intent?.getStringExtra(EXTRA_START_TAB)) {
            "studio" -> MainTab.STUDIO
            "voice" -> MainTab.VOICE
            "settings" -> MainTab.SETTINGS
            else -> MainTab.HOME
        }
        initialTabState.value = tab
    }

    companion object {
        const val EXTRA_START_TAB = "lowkey_start_tab"
        private const val KEY_SAVED_TAB = "lowkey_saved_tab"
    }
}

private val SubRouteSaver: Saver<SubRoute, String> = Saver(
    save = { route ->
        when (route) {
            SubRoute.None -> "none"
            is SubRoute.ThemeEditor -> "theme:${route.themeId.orEmpty()}"
            SubRoute.HistoryManager -> "history"
            SubRoute.Shortcuts -> "shortcuts"
            SubRoute.PrivacyAudit -> "privacy"
        }
    },
    restore = { raw ->
        when {
            raw == "history" -> SubRoute.HistoryManager
            raw == "shortcuts" -> SubRoute.Shortcuts
            raw == "privacy" -> SubRoute.PrivacyAudit
            raw.startsWith("theme:") -> SubRoute.ThemeEditor(raw.removePrefix("theme:").ifEmpty { null })
            else -> SubRoute.None
        }
    },
)

@Composable
private fun LowkeyCompanionApp(
    app: LowkeyApp,
    externalTab: MainTab,
    onTabChange: (MainTab) -> Unit,
) {
    var subRoute by rememberSaveable(stateSaver = SubRouteSaver) { mutableStateOf<SubRoute>(SubRoute.None) }

    BackHandler(enabled = subRoute != SubRoute.None) {
        subRoute = SubRoute.None
    }

    if (subRoute != SubRoute.None) {
        Scaffold(containerColor = LowkeyColors.OledBlack) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(LowkeyColors.OledBlack),
            ) {
                when (val route = subRoute) {
                    is SubRoute.ThemeEditor -> ThemeEditorScreen(
                        app = app,
                        themeId = route.themeId,
                        onBack = { subRoute = SubRoute.None },
                    )
                    SubRoute.HistoryManager -> HistoryManagerScreen(
                        app = app,
                        onBack = { subRoute = SubRoute.None },
                    )
                    SubRoute.Shortcuts -> ShortcutsScreen(
                        app = app,
                        onBack = { subRoute = SubRoute.None },
                    )
                    SubRoute.PrivacyAudit -> PrivacyAuditScreen(
                        onBack = { subRoute = SubRoute.None },
                    )
                    SubRoute.None -> Unit
                }
            }
        }
        return
    }

    Scaffold(
        containerColor = LowkeyColors.OledBlack,
        bottomBar = {
            NavigationBar(
                containerColor = LowkeyColors.OledBlack,
                contentColor = LowkeyColors.TextPrimary,
            ) {
                MainTab.entries.forEach { tab ->
                    val selected = tab == externalTab
                    NavigationBarItem(
                        selected = selected,
                        onClick = { onTabChange(tab) },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = LowkeyColors.TextPrimary,
                            selectedTextColor = LowkeyColors.TextPrimary,
                            unselectedIconColor = LowkeyColors.TextSecondary,
                            unselectedTextColor = LowkeyColors.TextSecondary,
                            indicatorColor = LowkeyColors.AccentPurple.copy(alpha = 0.25f),
                        ),
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(LowkeyColors.OledBlack),
        ) {
            when (externalTab) {
                MainTab.HOME -> HomeScreen(
                    app = app,
                    onNavigateStudio = { onTabChange(MainTab.STUDIO) },
                    onNavigateVoice = { onTabChange(MainTab.VOICE) },
                    onNavigateHistory = { subRoute = SubRoute.HistoryManager },
                    onNavigatePrivacy = { subRoute = SubRoute.PrivacyAudit },
                )
                MainTab.STUDIO -> StudioScreen(
                    app = app,
                    onOpenThemeEditor = { themeId -> subRoute = SubRoute.ThemeEditor(themeId) },
                )
                MainTab.VOICE -> VoiceHubScreen(app = app)
                MainTab.SETTINGS -> SettingsScreen(
                    app = app,
                    onOpenStudio = { onTabChange(MainTab.STUDIO) },
                    onOpenVoiceHub = { onTabChange(MainTab.VOICE) },
                    onOpenShortcuts = { subRoute = SubRoute.Shortcuts },
                    onOpenHistoryManager = { subRoute = SubRoute.HistoryManager },
                    onOpenPrivacyAudit = { subRoute = SubRoute.PrivacyAudit },
                )
            }
        }
    }
}

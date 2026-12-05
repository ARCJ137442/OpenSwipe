package com.openswipe.ui

import android.os.Bundle
import android.app.ActivityManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.openswipe.OpenSwipeApp
import com.openswipe.diag.Diag
import com.openswipe.util.PermissionHelper
import com.openswipe.R
import com.openswipe.overlay.Edge
import com.openswipe.ui.screen.*
import com.openswipe.ui.theme.OpenSwipeTheme
import com.openswipe.ui.util.edgeLabel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as OpenSwipeApp
        setContent {
            val wallpaperSurfaces by app.wallpaperSurfaces.collectAsState()
            val hideFromRecents by app.hideFromRecents.collectAsState()
            LaunchedEffect(hideFromRecents) { applyRecentsExclusion(hideFromRecents) }
            OpenSwipeTheme(wallpaperSurfaces = wallpaperSurfaces) {
                // Do not restore a saved stack containing the retired Edges destination.
                key("edge_map_navigation") { MainNavigation(app, wallpaperSurfaces) }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val app = application as OpenSwipeApp
        app.setUiForeground(this, true)
        applyRecentsExclusion(app.hideFromRecents.value)
        Diag.note("accessibility", PermissionHelper.isAccessibilityServiceEnabled(this).toString())
    }

    override fun onPause() {
        (application as OpenSwipeApp).setUiForeground(this, false)
        super.onPause()
    }

    /** Same mechanism as cn.skyrin.ntfh: AppTask.setExcludeFromRecents on our own task. */
    private fun applyRecentsExclusion(exclude: Boolean) {
        val manager = getSystemService(ActivityManager::class.java) ?: return
        runCatching { manager.appTasks.firstOrNull()?.setExcludeFromRecents(exclude) }
    }
}

private enum class Destination(val route: String, val label: String) {
    MAP("home", "边缘"),
    SETTINGS("settings", "设置");

    @Composable
    fun Icon() = when (this) {
        MAP -> Icon(painterResource(R.drawable.ic_gesture_24), contentDescription = null)
        SETTINGS -> Icon(Icons.Outlined.Settings, contentDescription = null)
    }
}

private const val PERMISSIONS = "permissions"
private const val EDIT_EDGE = "edge/{side}?partition={partition}"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainNavigation(app: OpenSwipeApp, wallpaperSurfaces: Boolean) {
    val nav = rememberNavController()
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route ?: Destination.MAP.route
    val selectedTab = Destination.entries.firstOrNull { it.route == route }
    val edge = entry?.arguments?.getString("side")?.let(Edge::valueOf)
    val title = when (route) {
        Destination.MAP.route -> "OpenSwipe"
        Destination.SETTINGS.route -> "设置"
        PERMISSIONS -> "权限与后台运行"
        EDIT_EDGE -> edge?.let { "${edgeLabel(it)}边缘" } ?: "边缘"
        else -> "OpenSwipe"
    }
    val config by app.gestureConfigFlow.collectAsState()
    val status = rememberServiceStatus()
    val openPermissions: () -> Unit = { nav.navigate(PERMISSIONS) { launchSingleTop = true } }
    fun switchTo(destination: Destination) {
        if (selectedTab == destination) return
        nav.navigate(destination.route) {
            popUpTo(Destination.MAP.route) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 720.dp
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (selectedTab == Destination.MAP) Icon(painterResource(R.drawable.ic_gesture_24), null,
                                tint = MaterialTheme.colorScheme.primary)
                            Text(title)
                        }
                    },
                    navigationIcon = {
                        if (selectedTab == null) IconButton(onClick = { backDispatcher?.onBackPressed() }) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
                        }
                    },
                )
            },
            bottomBar = {
                if (selectedTab != null && !useRail) NavigationBar {
                    Destination.entries.forEach { destination ->
                        NavigationBarItem(
                            selected = destination == selectedTab, onClick = { switchTo(destination) },
                            icon = { destination.Icon() }, label = { Text(destination.label) },
                        )
                    }
                }
            },
        ) { padding ->
            Row(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
                if (selectedTab != null && useRail) NavigationRail(windowInsets = WindowInsets(0, 0, 0, 0)) {
                    Destination.entries.forEach { destination ->
                        NavigationRailItem(
                            selected = destination == selectedTab, onClick = { switchTo(destination) },
                            icon = { destination.Icon() }, label = { Text(destination.label) },
                        )
                    }
                }
                if (!config.ready) {
                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            CircularProgressIndicator()
                            Text("正在读取设置")
                        }
                    }
                } else NavHost(nav, startDestination = Destination.MAP.route, modifier = Modifier.weight(1f)) {
                    composable(Destination.MAP.route) {
                        HomeScreen(app, config, status, openPermissions) { target, index ->
                            nav.navigate("edge/${target.name}?partition=$index") { launchSingleTop = true }
                        }
                    }
                    composable(Destination.SETTINGS.route) { SettingsScreen(app, config, wallpaperSurfaces, openPermissions) }
                    composable(PERMISSIONS) { PermissionGuideScreen(status, config, onBack = { nav.popBackStack() }) }
                    composable(EDIT_EDGE, arguments = listOf(navArgument("partition") { type = NavType.IntType; defaultValue = 0 })) { back ->
                        val selectedEdge = Edge.valueOf(requireNotNull(back.arguments?.getString("side")))
                        val index = back.arguments?.getInt("partition") ?: 0
                        EdgeSettingsScreen(app, config, config.edges.getValue(selectedEdge), initialIndex = index,
                            onDone = { nav.popBackStack() })
                    }
                }
            }
        }
    }
}

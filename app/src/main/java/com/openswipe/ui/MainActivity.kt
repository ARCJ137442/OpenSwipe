package com.openswipe.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.navigation.compose.*
import com.openswipe.OpenSwipeApp
import com.openswipe.overlay.Edge
import com.openswipe.ui.screen.*
import com.openswipe.ui.theme.OpenSwipeTheme
import com.openswipe.ui.util.edgeLabel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as OpenSwipeApp
        setContent { OpenSwipeTheme { MainNavigation(app) } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainNavigation(app: OpenSwipeApp) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route ?: "home"
    val tabs = listOf("home" to "主页", "edges" to "边缘", "settings" to "设置")
    val glyphs = listOf("⌂","◧","⚙")
    val edge = entry?.arguments?.getString("side")?.let { runCatching { Edge.valueOf(it) }.getOrNull() }
    val title = when (route) {
        "home" -> "OpenSwipe"
        "edges" -> "边缘"
        "settings" -> "设置"
        "permissions" -> "权限设置"
        else -> edge?.let { "${edgeLabel(it)}边缘设置" } ?: "边缘设置"
    }
    Scaffold(topBar = {
        TopAppBar(title = { Text(title) }, navigationIcon = {
            if (tabs.none { it.first == route }) TextButton(onClick = { nav.popBackStack() }) { Text("返回") }
        })
    }, bottomBar = {
        if (tabs.any { it.first == route }) NavigationBar {
            tabs.forEachIndexed { index, (target,label) ->
                NavigationBarItem(selected = target == route, onClick = {
                    nav.navigate(target) { popUpTo("home") { saveState = true }; launchSingleTop = true; restoreState = true }
                }, icon = { Text(glyphs[index]) }, label = { Text(label) })
            }
        }
    }) { padding ->
        val config by app.gestureConfigFlow.collectAsState()
        if (!config.ready) Box(Modifier.padding(padding)) { CircularProgressIndicator() }
        else NavHost(nav, startDestination = "home", modifier = Modifier.padding(padding)) {
            composable("home") { HomeScreen(app, config, { nav.navigate("permissions") }, { nav.navigate("edge/${it.name}") }) }
            composable("permissions") { PermissionGuideScreen(onAllGranted = { nav.popBackStack() }) }
            composable("edges") { EdgesScreen(app, config) { nav.navigate("edge/${it.name}") } }
            composable("edge/{side}") { back ->
                val side = Edge.valueOf(requireNotNull(back.arguments?.getString("side")))
                EdgeSettingsScreen(app, config.edges.getValue(side), !config.configReadError)
            }
            composable("settings") { SettingsScreen(app, config) }
        }
    }
}

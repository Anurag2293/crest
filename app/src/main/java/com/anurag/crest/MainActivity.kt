package com.anurag.crest

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.anurag.crest.ui.ChessRoundScreen
import com.anurag.crest.ui.ChessTab
import com.anurag.crest.ui.CrestTheme
import com.anurag.crest.ui.CricketTab
import com.anurag.crest.ui.F1Tab
import com.anurag.crest.ui.FollowScreen
import com.anurag.crest.ui.FootballTab
import com.anurag.crest.ui.HomeTab
import com.anurag.crest.ui.LocalPalette
import com.anurag.crest.ui.MatchScreen
import com.anurag.crest.ui.ScorecardScreen
import com.anurag.crest.ui.SettingsScreen
import com.anurag.crest.ui.Sky
import com.anurag.crest.ui.TabBar
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val model: CrestModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) { model.refresh(); delay(60_000) }
            }
        }
        setContent { CrestTheme { App(model) } }
    }
}

@Composable
fun App(model: CrestModel) {
    val route = model.stack.last()
    val home = route == Route.Tab(null)
    BackHandler(enabled = !home) { model.back() }

    val surface = LocalPalette.current.surface
    val top: Color = if (home) Sky.at(model.now) else surface
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? ComponentActivity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = top.luminance() > .24f
    }

    val saved = rememberSaveableStateHolder()
    Box(Modifier.fillMaxSize().background(surface)) {
        saved.SaveableStateProvider(route.key()) {
            when (route) {
                is Route.Tab -> when (route.sport) {
                    null -> HomeTab(model)
                    Sport.Cricket -> CricketTab(model)
                    Sport.Football -> FootballTab(model)
                    Sport.Chess -> ChessTab(model)
                    Sport.F1 -> F1Tab(model)
                }
                is Route.Match -> MatchScreen(model, route.event)
                is Route.Card -> ScorecardScreen(model, route.card)
                is Route.ChessRound -> ChessRoundScreen(model, route)
                Route.Follow -> FollowScreen(model)
                Route.Settings -> SettingsScreen(model)
            }
        }
        if (route is Route.Tab) TabBar(route.sport, Modifier.align(Alignment.BottomCenter), model::tab)
    }
}

private fun Route.key(): String = when (this) {
    is Route.Tab -> "tab:$sport"
    is Route.Match -> "match:${event.id}"
    is Route.Card -> "card:${card.id}"
    is Route.ChessRound -> "chess:$tourId"
    Route.Follow -> "follow"
    Route.Settings -> "settings"
}

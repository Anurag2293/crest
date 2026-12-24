package com.anurag.crest

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.anurag.crest.ui.AllTeamsScreen
import com.anurag.crest.ui.CardScreen
import com.anurag.crest.ui.ChessRoundScreen
import com.anurag.crest.ui.CrestTheme
import com.anurag.crest.ui.FullCardScreen
import com.anurag.crest.ui.HomeScreen
import com.anurag.crest.ui.LeagueMatchesScreen
import com.anurag.crest.ui.MatchScreen
import com.anurag.crest.ui.SettingsScreen
import com.anurag.crest.ui.SportScreen
import com.anurag.crest.ui.TeamScreen
import com.anurag.crest.ui.TeamsScreen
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
        setContent { CrestTheme(model.looks) { App(model) } }
    }
}

@Composable
fun App(model: CrestModel) {
    val route = model.stack.last()
    BackHandler(enabled = model.stack.size > 1) { model.back() }
    rememberSaveableStateHolder().SaveableStateProvider(route.key()) {
        when (route) {
            Route.Home -> HomeScreen(model)
            is Route.SportPage -> SportScreen(model, route.sport)
            is Route.TeamPage -> TeamScreen(model, route.team)
            is Route.LeagueMatches -> LeagueMatchesScreen(model, route.league, route.matchday)
            is Route.Match -> MatchScreen(model, route.event)
            is Route.Card -> CardScreen(model, route.card)
            is Route.FullCard -> FullCardScreen(model, route.card)
            is Route.ChessRound -> ChessRoundScreen(model, route)
            Route.Teams -> TeamsScreen(model)
            is Route.AllTeams -> AllTeamsScreen(model, route.sport)
            Route.Settings -> SettingsScreen(model)
        }
    }
}

private fun Route.key(): String = when (this) {
    Route.Home -> "home"
    is Route.SportPage -> "sport:$sport"
    is Route.TeamPage -> "team:${team.id}"
    is Route.LeagueMatches -> "matches:$league"
    is Route.Match -> "match:${event.id}"
    is Route.Card -> "card:${card.id}"
    is Route.FullCard -> "full:${card.id}"
    is Route.ChessRound -> "chess:$tourId"
    Route.Teams -> "teams"
    is Route.AllTeams -> "all:$sport"
    Route.Settings -> "settings"
}

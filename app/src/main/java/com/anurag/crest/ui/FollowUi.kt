package com.anurag.crest.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anurag.crest.BuildConfig
import com.anurag.crest.CrestModel
import com.anurag.crest.Liveries
import com.anurag.crest.NEEDS_KEY
import com.anurag.crest.Route
import com.anurag.crest.Sport
import com.anurag.crest.Team
import com.anurag.crest.data.League
import com.anurag.crest.data.cricketTeam

@Composable
fun FollowScreen(model: CrestModel) {
    val p = LocalPalette.current
    var sport by rememberSaveable { mutableIntStateOf(0) }
    var league by rememberSaveable { mutableIntStateOf(0) }
    var search by rememberSaveable { mutableStateOf("") }
    val teams by key(sport, league) {
        load(model.prefs.footballKey) {
            when (Sport.entries[sport]) {
                Sport.Cricket -> (Liveries.cricketTeams + model.events[Sport.Cricket].orEmpty().flatMap { listOfNotNull(it.home, it.away) } +
                    model.cards.flatMap { c -> c.teams.map { cricketTeam(it + if (c.women) " Women" else "") } }).distinctBy { it.id }
                Sport.Football -> model.learnColors(League.entries[league])
                Sport.Chess -> model.chess.broadcasts().sortedByDescending { it.tier }.map { Team(it.followId, it.name) }
                Sport.F1 -> model.f1.constructors().second.mapNotNull { it.team }
            }
        }
    }
    val football = Sport.entries[sport] == Sport.Football
    val list = teams?.getOrNull().orEmpty().filter { it.name.contains(search.trim(), ignoreCase = true) }
        .sortedByDescending { model.prefs.isFollowed(it.id) }
    LazyVerticalGrid(GridCells.Adaptive(92.dp), Modifier.fillMaxSize().imePadding().navigationBarsPadding(), contentPadding = PaddingValues(bottom = 24.dp)) {
        val full: androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }
        item(span = full) { Header("Follow", "Matches you follow get bigger shields and a star.", back = model::back) }
        item(span = full) { Chips(Sport.entries.map { it.label }, sport) { sport = it; search = "" } }
        if (football) item(span = full) { Chips(League.entries.map { it.label }, league) { league = it } }
        item(span = full) {
            OutlinedTextField(
                search, { search = it }, Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 8.dp), singleLine = true, shape = RoundedCornerShape(16.dp),
                label = { Text(if (Sport.entries[sport] == Sport.Chess) "Search tournaments" else "Search teams") },
            )
        }
        if (list.isEmpty()) item(span = full) {
            when {
                football && model.prefs.footballKey.isEmpty() -> SportNotice(Sport.Football, NEEDS_KEY) { model.open(Route.Settings) }
                teams == null -> Note("Getting teams.")
                search.isNotBlank() -> Note("No match for “${search.trim()}”.")
                else -> Note("The list did not load. Try again in a minute.")
            }
        }
        items(list, { it.id }) { t ->
            val on = model.prefs.isFollowed(t.id)
            Column(
                Modifier.padding(4.dp).clip(RoundedCornerShape(16.dp)).clickable(role = Role.Checkbox) { model.prefs.toggle(t); if (t.id.startsWith("f1:")) model.refresh() }
                    .semantics { selected = on }.padding(vertical = 10.dp, horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Shield(t.id, 52.dp)
                Row(Modifier.padding(top = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (on) { StarShape(true, p.second, 12.dp); Text(" ") }
                    Text(t.name, color = p.ink, fontSize = 13.sp, lineHeight = 16.sp, textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(model: CrestModel) {
    val p = LocalPalette.current
    val context = LocalContext.current
    fun browse(url: String) = runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding().padding(bottom = 24.dp)) {
        Header("Settings", back = model::back)
        KeyField(
            "Football", "Free from football-data.org. Covers 12 competitions, with scores a little delayed.", model.prefs.footballKey,
            model.errors[Sport.Football], model.events[Sport.Football]?.size, { model.prefs.saveFootballKey(it); model.refresh() },
        ) { browse("https://www.football-data.org/client/register") }
        KeyField(
            "Live cricket", "Free from CricketData. 100 requests a day, a few minutes behind play.", model.prefs.cricketKey,
            model.errors[Sport.Cricket], model.events[Sport.Cricket]?.size, { model.prefs.saveCricketKey(it); model.refresh() },
        ) { browse("https://cricketdata.org/signup.aspx") }
        Text("Keys stay on this phone and are left out of backups.", Modifier.padding(horizontal = 22.dp, vertical = 10.dp), color = p.dim, fontSize = 14.sp)
        Section("Where the data comes from")
        listOf(
            Triple("Football", "Football data provided by the Football-Data.org API", "https://www.football-data.org"),
            Triple("Cricket", "Live scores from CricketData. Scorecards from Cricsheet, under the Open Data Commons Attribution License.", "https://cricsheet.org"),
            Triple("Chess", "Lichess broadcasts", "https://lichess.org/broadcast"),
            Triple("Formula 1", "Results from Jolpica F1, under CC BY-NC-SA 4.0. Session times from f1calendar.com, under the MIT License.", "https://github.com/jolpica/jolpica-f1"),
        ).forEach { (sport, credit, url) ->
            Line({ browse(url) }) {
                Column(Modifier.padding(vertical = 4.dp)) {
                    Text(sport, color = p.ink, fontWeight = FontWeight.SemiBold)
                    Text(credit, color = p.dim, fontSize = 14.sp, lineHeight = 19.sp)
                }
            }
        }
        Text("Shields are drawn by Crest and are not official club logos. Crest is not connected to any league, club or data provider.", Modifier.padding(horizontal = 22.dp, vertical = 12.dp), color = p.dim, fontSize = 14.sp)
        Text("Version ${BuildConfig.VERSION_NAME}", Modifier.padding(horizontal = 22.dp), color = p.dim, fontSize = 14.sp)
    }
}

@Composable
private fun KeyField(title: String, about: String, saved: String, error: String?, count: Int?, save: (String) -> Unit, signUp: () -> Unit) {
    val p = LocalPalette.current
    var text by remember(saved) { mutableStateOf(saved) }
    Section(title)
    Text(about, Modifier.padding(horizontal = 22.dp), color = p.dim, fontSize = 15.sp)
    OutlinedTextField(
        text, { text = it }, Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 8.dp), singleLine = true, shape = RoundedCornerShape(16.dp),
        label = { Text("Key") }, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
    )
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        val status = when {
            saved.isEmpty() || text.trim() != saved -> ""
            error != null && error != NEEDS_KEY -> error
            count != null -> "Working, $count matches found."
            else -> "Checking."
        }
        Text(status, Modifier.weight(1f).padding(start = 10.dp), color = p.ink, fontSize = 14.sp)
        if (saved.isEmpty()) TextButton(signUp) { Text("Get a key", color = p.first, fontWeight = FontWeight.Bold) }
        if (text.trim() != saved) TextButton({ save(text) }) { Text(if (text.isBlank()) "Remove key" else "Save key", color = p.first, fontWeight = FontWeight.Bold) }
    }
}

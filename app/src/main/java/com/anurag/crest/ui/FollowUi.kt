package com.anurag.crest.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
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
import com.anurag.crest.Blocks
import com.anurag.crest.BuildConfig
import com.anurag.crest.CrestModel
import com.anurag.crest.NEEDS_KEY
import com.anurag.crest.Route
import com.anurag.crest.Sport
import com.anurag.crest.Team
import com.anurag.crest.TeamColors
import com.anurag.crest.data.Chess
import com.anurag.crest.data.League
import com.anurag.crest.data.cricketTeam

/** Teams to offer for a sport. Followed ones come first. */
private suspend fun CrestModel.choices(sport: Sport, league: League): List<Team> = when (sport) {
    Sport.Cricket -> TeamColors.cricketTeams + events[Sport.Cricket].orEmpty().flatMap { listOfNotNull(it.home, it.away) } +
        cards.flatMap { c -> c.teams.map { cricketTeam(it + if (c.women) " Women" else "") } }
    Sport.Football -> if (prefs.footballKey.isEmpty()) emptyList() else clubs(league)
    Sport.Chess -> chess.broadcasts().sortedByDescending { it.tier }.map { it.team }
    Sport.F1 -> f1.constructors().second.mapNotNull { it.team }
}.distinctBy { it.id }.also { list -> list.forEach(looks::learn) }

/** The first screen a new user sees, and the way back to it from home. */
@Composable
fun TeamsScreen(model: CrestModel) = Page(Color.White) {
    val follows = model.prefs.follows
    LazyColumn(Modifier.fillMaxSize(), contentPadding = bottomSpace()) {
        item {
            TopBar(model::back) {
                IconButton({ model.open(Route.Settings) }) { Icon(Icons.Default.Settings, "Settings") }
                TextAction("Done") { model.back() }
            }
        }
        item { Big("Your teams", 64, Modifier.padding(horizontal = Edge)) }
        item { Text("Tap a logo to follow", Modifier.padding(horizontal = Edge, vertical = 8.dp)) }
        Sport.entries.forEach { sport ->
            item(sport.name) {
                Section(sport.label) { TextAction("See all") { model.open(Route.AllTeams(sport)) } }
                if (sport == Sport.Football && model.prefs.footballKey.isEmpty()) { SportNotice(sport, NEEDS_KEY) { model.open(Route.Settings) }; return@item }
                val all by load(sport, model.prefs.footballKey, model.now) { model.choices(sport, League.PremierLeague) }
                // Followed teams keep their place as others are tapped, so nothing jumps under the finger.
                val first = remember { follows.filter { sportOf(it.id) == sport } }
                val columns = if (sport == Sport.Chess) 2 else 4
                val offered = (first + all?.getOrNull().orEmpty()).distinctBy { it.id }
                val shown = offered.take(maxOf(columns, (first.size + columns - 1) / columns * columns))
                if (shown.isEmpty()) Note(if (all == null) "Getting teams." else "The list did not load. Try again in a minute.")
                shown.chunked(columns).forEach { row ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        row.forEach { TeamCell(it, model, Modifier.weight(1f)) }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun TeamCell(t: Team, model: CrestModel, modifier: Modifier) {
    val on = model.prefs.isFollowed(t.id)
    val has = LocalLooks.current.url(t.id) != null
    val chess = t.id.startsWith("chess:")
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).clickable(role = Role.Checkbox) { model.toggle(t) }
            .semantics { selected = on }.padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().height(70.dp), Alignment.Center) {
            when {
                !has -> Cond(Blocks.shortName(t), 20, align = TextAlign.Center, lines = 3)
                chess -> Logo(t.id, Modifier.size(140.dp, 70.dp).clip(RoundedCornerShape(10.dp)))
                else -> Logo(t.id, Modifier.size(64.dp))
            }
        }
        if (has) Text(
            if (chess) Chess.nameParts(t.name).run { listOf(first, second).filter { it.isNotEmpty() }.joinToString(", ") } else t.name, Modifier.padding(top = 6.dp),
            fontSize = 14.sp, lineHeight = 17.sp, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
            fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
        )
        Spacer(Modifier.padding(top = 6.dp).size(28.dp, 5.dp).background(if (on) Ink else Color.Transparent, RoundedCornerShape(3.dp)))
    }
}

@Composable
fun AllTeamsScreen(model: CrestModel, sport: Sport) = Page(Color.White) {
    var league by rememberSaveable { mutableIntStateOf(0) }
    var search by rememberSaveable { mutableStateOf("") }
    val teams by key(league) { load(model.prefs.footballKey) { model.choices(sport, League.entries[league]) } }
    val list = teams?.getOrNull().orEmpty().filter { it.name.contains(search.trim(), ignoreCase = true) }
    LazyVerticalGrid(GridCells.Fixed(if (sport == Sport.Chess) 2 else 4), Modifier.fillMaxSize().imePadding(), contentPadding = bottomSpace()) {
        val full: LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }
        item(span = full) { TopBar(model::back) { TextAction("Done") { model.back() } } }
        item(span = full) { Big(sport.label, 64, Modifier.padding(horizontal = Edge)) }
        if (sport == Sport.Football) item(span = full) { Chips(League.entries.map { it.label }, league, Modifier.padding(top = 8.dp)) { league = it } }
        item(span = full) {
            OutlinedTextField(
                search, { search = it }, Modifier.fillMaxWidth().padding(horizontal = Edge, vertical = 8.dp), singleLine = true, shape = RoundedCornerShape(16.dp),
                label = { Text(if (sport == Sport.Chess) "Search tournaments" else "Search teams") },
            )
        }
        if (list.isEmpty()) item(span = full) {
            when {
                sport == Sport.Football && model.prefs.footballKey.isEmpty() -> SportNotice(sport, NEEDS_KEY) { model.open(Route.Settings) }
                teams == null -> Note("Getting teams.")
                search.isNotBlank() -> Note("No match for “${search.trim()}”.")
                else -> Note("The list did not load. Try again in a minute.")
            }
        }
        items(list, { it.id }) { TeamCell(it, model, Modifier) }
    }
}

@Composable
fun SettingsScreen(model: CrestModel) = Page(Color.White) {
    val context = LocalContext.current
    fun browse(url: String) = runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding().padding(bottom = 24.dp)) {
        TopBar(model::back)
        Big("Settings", 64, Modifier.padding(horizontal = Edge))
        KeyField(
            "Football", "Free from football-data.org. Covers 12 competitions, with scores a little delayed.", model.prefs.footballKey,
            model.errors[Sport.Football], model.events[Sport.Football]?.size, { model.prefs.saveFootballKey(it); model.refresh() },
        ) { browse("https://www.football-data.org/client/register") }
        KeyField(
            "Live cricket", "Free from CricketData. 100 requests a day, a few minutes behind play.", model.prefs.cricketKey,
            model.errors[Sport.Cricket], model.events[Sport.Cricket]?.size, { model.prefs.saveCricketKey(it); model.refresh() },
        ) { browse("https://cricketdata.org/signup.aspx") }
        Text("Keys stay on this phone and are left out of backups.", Modifier.padding(horizontal = Edge, vertical = 10.dp), color = faint(.75f), fontSize = 14.sp)
        Section("Where the data comes from")
        listOf(
            Triple("Football", "Football data provided by the Football-Data.org API", "https://www.football-data.org"),
            Triple("Cricket", "Live scores from CricketData. Scorecards from Cricsheet, under the Open Data Commons Attribution License.", "https://cricsheet.org"),
            Triple("Chess", "Lichess broadcasts", "https://lichess.org/broadcast"),
            Triple("Formula 1", "Results from Jolpica F1, under CC BY-NC-SA 4.0. Session times from f1calendar.com, under the MIT License.", "https://github.com/jolpica/jolpica-f1"),
            Triple("Logos", "Team logos from football-data.org, Wikipedia and CricketData, and event artwork from Lichess. They belong to their owners and are downloaded to this phone only to show them to you.", "https://en.wikipedia.org"),
        ).forEach { (sport, credit, url) ->
            Line({ browse(url) }) {
                Column(Modifier.padding(vertical = 4.dp)) {
                    Text(sport, fontWeight = FontWeight.SemiBold)
                    Text(credit, color = faint(.75f), fontSize = 14.sp, lineHeight = 19.sp)
                }
            }
        }
        Text("Crest is not connected to any league, club or data provider.", Modifier.padding(horizontal = Edge, vertical = 12.dp), color = faint(.75f), fontSize = 14.sp)
        Text("Version ${BuildConfig.VERSION_NAME}", Modifier.padding(horizontal = Edge), color = faint(.75f), fontSize = 14.sp)
    }
}

@Composable
private fun KeyField(title: String, about: String, saved: String, error: String?, count: Int?, save: (String) -> Unit, signUp: () -> Unit) {
    var text by remember(saved) { mutableStateOf(saved) }
    Section(title)
    Text(about, Modifier.padding(horizontal = Edge), color = faint(.75f), fontSize = 15.sp)
    OutlinedTextField(
        text, { text = it }, Modifier.fillMaxWidth().padding(horizontal = Edge, vertical = 8.dp), singleLine = true, shape = RoundedCornerShape(16.dp),
        label = { Text("Key") }, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
    )
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        val status = when {
            saved.isEmpty() || text.trim() != saved -> ""
            error != null && error != NEEDS_KEY -> error
            count != null -> "Working, $count matches found."
            else -> "Checking."
        }
        Text(status, Modifier.weight(1f).padding(start = 10.dp), fontSize = 14.sp)
        if (saved.isEmpty()) TextButton(signUp) { Text("Get a key", color = Color(0xFF2440D6), fontWeight = FontWeight.Bold) }
        if (text.trim() != saved) TextButton({ save(text) }) { Text(if (text.isBlank()) "Remove key" else "Save key", color = Color(0xFF2440D6), fontWeight = FontWeight.Bold) }
    }
}

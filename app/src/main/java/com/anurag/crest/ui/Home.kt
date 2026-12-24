package com.anurag.crest.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anurag.crest.Block
import com.anurag.crest.CrestModel
import com.anurag.crest.NEEDS_KEY
import com.anurag.crest.Phase
import com.anurag.crest.Route
import com.anurag.crest.Sport

private val card = RoundedCornerShape(28.dp)

fun sportOf(id: String) = when (id.substringBefore(":")) {
    "cricket" -> Sport.Cricket
    "football" -> Sport.Football
    "chess" -> Sport.Chess
    else -> Sport.F1
}

@Composable
fun HomeScreen(model: CrestModel) = Page(Night) {
    val blocks = model.blocks()
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = Edge, end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Cond("Your teams", 34, Modifier.weight(1f))
            IconButton({ model.open(Route.Teams) }) { Icon(Icons.Default.Add, "Choose teams and settings", Modifier.size(28.dp)) }
        }
        LazyColumn(
            Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 6.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()),
        ) {
            if (blocks.isEmpty()) item { Empty(model) }
            // No keys: with them, the list would follow a block down as the order settles.
            itemsIndexed(blocks) { i, b -> TeamBlock(b, model, tall = b.live || i == 0) }
            val sports = blocks.map { sportOf(it.team.id) }.toSet()
            sports.forEach { s -> model.errors[s]?.takeIf { it != NEEDS_KEY }?.let { e -> item { SportNotice(s, e) { model.open(Route.Settings) } } } }
            item { Cond("Every match", 30, Modifier.padding(start = 18.dp, top = 24.dp, bottom = 6.dp)) }
            Sport.entries.chunked(2).forEach { pair ->
                item { Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) { pair.forEach { SportTile(it, Modifier.weight(1f)) { model.open(Route.SportPage(it)) } } } }
            }
        }
    }
}

@Composable
private fun TeamBlock(b: Block, model: CrestModel, tall: Boolean) {
    val looks = LocalLooks.current
    val chess = b.team.id.startsWith("chess:")
    val ground = Color(looks.color(b.team.id))
    val error = model.errors[sportOf(b.team.id)]
    val lines = b.lines.ifEmpty {
        listOf(when { error == NEEDS_KEY -> "Add a free key to see matches"; model.firstLoad -> "Getting the latest"; chess -> "No more rounds"; else -> "Nothing scheduled yet" })
    }
    val panel = if (chess || looks.url(b.team.id) == null) 0.dp else if (tall) 148.dp else 128.dp
    CompositionLocalProvider(LocalGround provides ground, LocalContentColor provides inkOn(ground)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = if (tall) 270.dp else 158.dp).clip(card).drawBehind {
                drawRect(ground)
                if (panel > 0.dp) drawRect(Color.White, Offset(size.width - panel.toPx(), 0f), Size(panel.toPx(), size.height))
            }.clickable {
                when {
                    b.lines.isEmpty() && error == NEEDS_KEY -> model.open(Route.Settings)
                    b.event != null && b.event.phase != Phase.Upcoming && b.event.sport != Sport.F1 -> model.openEvent(b.event)
                    else -> model.openTeam(b.team)
                }
            },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(start = 22.dp, end = 12.dp, top = 18.dp, bottom = 18.dp)) {
                if (b.label != null) Row(Modifier.padding(bottom = 10.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    if (b.live) Spacer(Modifier.size(10.dp).background(LocalContentColor.current, CircleShape))
                    Text(b.label, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                BigFit(b.headline, if (chess) 46 else if (tall) 88 else 66, if (chess) 3 else 2)
                lines.forEachIndexed { i, l -> Text(l, Modifier.padding(top = if (i == 0) 9.dp else 0.dp), maxLines = 3, overflow = TextOverflow.Ellipsis) }
            }
            if (panel > 0.dp) Box(Modifier.width(panel), Alignment.Center) { Logo(b.team.id, Modifier.size(if (tall) 116.dp else 96.dp)) }
            else if (looks.url(b.team.id) != null) Logo(b.team.id, Modifier.padding(end = 14.dp).size(160.dp, 80.dp).clip(RoundedCornerShape(12.dp)))
        }
    }
}

@Composable
private fun SportTile(sport: Sport, modifier: Modifier, onClick: () -> Unit) = Box(
    modifier.height(92.dp).clip(card).background(sport.color).clickable(onClick = onClick).padding(horizontal = 22.dp), Alignment.CenterStart,
) { CompositionLocalProvider(LocalContentColor provides inkOn(sport.color)) { Cond(sport.label, 32) } }

@Composable
private fun Empty(model: CrestModel) = Column(
    Modifier.fillMaxWidth().clip(card).background(Color.White).clickable { model.open(Route.Teams) }.padding(24.dp),
) {
    CompositionLocalProvider(LocalContentColor provides Ink) {
        Cond("Choose your teams", 44, lines = 2)
        Text("Each one gets its own block here, with its next match or live score.", Modifier.padding(top = 10.dp))
    }
}

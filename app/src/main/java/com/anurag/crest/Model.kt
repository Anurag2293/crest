package com.anurag.crest

import java.time.Instant

enum class Phase { Upcoming, Live, Done }

data class Team(val id: String, val name: String)

data class Event(
    val id: String,
    val sport: Sport,
    val start: Instant,
    val phase: Phase,
    val league: String,
    val detail: String,
    val title: String = "",
    val home: Team? = null,
    val away: Team? = null,
    val homeScore: String? = null,
    val awayScore: String? = null,
    /** Ids that make this event count as followed: its teams, and its tournament for chess. */
    val follows: Set<String> = setOfNotNull(home?.id, away?.id),
    /** False for events too minor to show on the home timeline unless followed. */
    val major: Boolean = true,
) {
    val heading: String
        get() = when {
            home == null || away == null -> title
            homeScore != null && awayScore != null -> "${home.name} $homeScore–$awayScore ${away.name}"
            else -> "${home.name} vs ${away.name}"
        }
}

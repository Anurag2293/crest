package com.anurag.crest

import java.time.Instant

enum class Phase { Upcoming, Live, Done }

/** [logo] is an image address, or "wiki:" and the title of a Wikipedia article whose lead image is the logo. */
data class Team(val id: String, val name: String, val logo: String? = null)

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
    /** Cricket's one-line summary, such as "Sri Lanka need 127 runs in 71 balls". */
    val status: String = "",
    /** Ids that make this event count as followed: its teams, and its tournament for chess. */
    val follows: Set<String> = setOfNotNull(home?.id, away?.id),
    /** False for events too minor to list unless followed. */
    val major: Boolean = true,
) {
    val heading: String
        get() = when {
            home == null || away == null -> title
            sport == Sport.Football && homeScore != null && awayScore != null -> "${home.name} $homeScore–$awayScore ${away.name}"
            else -> "${home.name} vs ${away.name}"
        }

    fun other(id: String) = if (home?.id == id) away else home
    fun scoreOf(id: String) = if (home?.id == id) homeScore else awayScore
}

package com.anurag.crest

import java.util.concurrent.ConcurrentHashMap

enum class Pattern { Pale, Fess, Sash, Chevron, Stripes, Quarters }

/** Two colors and a pattern: everything needed to draw a team's shield. */
data class Livery(val field: Long, val charge: Long, val pattern: Pattern)

object Liveries {
    private fun l(field: Long, charge: Long, p: Pattern) = Livery(0xFF000000 or field, 0xFF000000 or charge, p)

    /** Cricket sides that can be followed before they show up in a feed. */
    val cricketTeams: List<Team> get() = cricketNames.map { Team("cricket:" + it.lowercase(), it) }
    private val cricketNames = mutableListOf<String>()

    private val known: Map<String, Livery> = buildMap {
        fun cricket(name: String, l: Livery) { cricketNames += name; put("cricket:" + name.lowercase(), l) }
        cricket("India", l(0x1F6FD0, 0xF28C28, Pattern.Fess))
        cricket("Sri Lanka", l(0x173A8C, 0xF2B632, Pattern.Sash))
        cricket("Australia", l(0xF2C230, 0x14603C, Pattern.Chevron))
        cricket("England", l(0x1B2F6B, 0xD8344A, Pattern.Fess))
        cricket("Pakistan", l(0x0F6B45, 0xE9F2E4, Pattern.Pale))
        cricket("South Africa", l(0x0E7A4B, 0xF2BE2C, Pattern.Chevron))
        cricket("New Zealand", l(0x1C1E22, 0xC9CED6, Pattern.Sash))
        cricket("Bangladesh", l(0x0F6A4E, 0xDB2F3F, Pattern.Fess))
        cricket("West Indies", l(0x7A1A35, 0xF0B93A, Pattern.Stripes))
        cricket("Afghanistan", l(0x1C57A8, 0xD6323E, Pattern.Pale))
        cricket("Ireland", l(0x1B8A55, 0x1D2A55, Pattern.Sash))
        cricket("Zimbabwe", l(0xD02F35, 0xF2CB3C, Pattern.Stripes))
        cricket("Sydney Sixers", l(0xD9348F, 0x2B1B3D, Pattern.Chevron))
        cricket("Sydney Thunder", l(0xA8D43A, 0x22262B, Pattern.Sash))
        cricket("Brisbane Heat", l(0x1FA3A0, 0xF06A9B, Pattern.Sash))
        cricket("Perth Scorchers", l(0xF27A1A, 0x2B2B2E, Pattern.Fess))
        cricket("Melbourne Stars", l(0x3BAF4A, 0x12331C, Pattern.Pale))
        cricket("Melbourne Renegades", l(0xD3232E, 0x1B1B1E, Pattern.Pale))
        cricket("Adelaide Strikers", l(0x1E6FC2, 0xF2F4F7, Pattern.Chevron))
        cricket("Hobart Hurricanes", l(0x5B3A98, 0xE7DFF2, Pattern.Stripes))
        cricket("Mumbai Indians", l(0x1C4FA0, 0xD9B45A, Pattern.Pale))
        cricket("Chennai Super Kings", l(0xF6CF2E, 0x1F4C9A, Pattern.Fess))
        cricket("Royal Challengers Bengaluru", l(0xC61F2D, 0x1A1A1C, Pattern.Sash))
        cricket("Kolkata Knight Riders", l(0x43246E, 0xE0B94D, Pattern.Chevron))
        cricket("Rajasthan Royals", l(0xE64C93, 0x22408F, Pattern.Pale))
        cricket("Sunrisers Hyderabad", l(0xF2701D, 0x1E1B1B, Pattern.Chevron))
        cricket("Delhi Capitals", l(0x1D4FA3, 0xD7303B, Pattern.Fess))
        cricket("Punjab Kings", l(0xD32535, 0xD9DCE0, Pattern.Stripes))
        cricket("Gujarat Titans", l(0x1B2A47, 0xC9A45C, Pattern.Sash))
        cricket("Lucknow Super Giants", l(0x2B5FB0, 0xF28A3A, Pattern.Quarters))
        put("f1:mercedes", l(0x19BFAE, 0x22262B, Pattern.Chevron))
        put("f1:ferrari", l(0xD6182A, 0xF2D438, Pattern.Pale))
        put("f1:red_bull", l(0x1E2A5E, 0xE8B92E, Pattern.Fess))
        put("f1:mclaren", l(0xF58220, 0x26282B, Pattern.Sash))
        put("f1:aston_martin", l(0x0F6B58, 0xC8E04A, Pattern.Fess))
        put("f1:alpine", l(0x1D6FD6, 0xF08CC0, Pattern.Pale))
        put("f1:williams", l(0x1B3FA8, 0x8FD0F2, Pattern.Chevron))
        put("f1:rb", l(0xE9EDF7, 0x2A4BC0, Pattern.Sash))
        put("f1:haas", l(0xECECEE, 0xD5263A, Pattern.Fess))
        put("f1:audi", l(0x25272B, 0xE5322D, Pattern.Stripes))
        put("f1:cadillac", l(0x1B1C20, 0xDADDE3, Pattern.Pale))
    }

    private val named = mapOf(
        "red" to 0xD81E2CL, "white" to 0xF4F4F0L, "blue" to 0x1D4FB8L, "sky blue" to 0x7CB9E8L, "navy blue" to 0x17264FL,
        "navy" to 0x17264FL, "royal blue" to 0x1D4FB8L, "light blue" to 0x8CC4ECL, "dark blue" to 0x17264FL, "black" to 0x1A1A1CL,
        "yellow" to 0xF5CB2EL, "gold" to 0xD9A93AL, "old gold" to 0xE39A2AL, "green" to 0x148048L, "dark green" to 0x0E5434L,
        "claret" to 0x6B1638L, "maroon" to 0x6B1A2CL, "burgundy" to 0x6B1A2CL, "garnet" to 0x8C1A3AL, "purple" to 0x5B3A98L,
        "violet" to 0x5B3A98L, "orange" to 0xF07A22L, "amber" to 0xF2A32AL, "grey" to 0x9BA1ABL, "gray" to 0x9BA1ABL,
        "silver" to 0xC5CAD2L, "pink" to 0xEE8FB8L, "brown" to 0x6E4527L, "carmine" to 0xB01E36L, "crimson" to 0xB01E36L,
        "scarlet" to 0xE0301EL, "cyan" to 0x27B4D8L, "turquoise" to 0x27B8AEL,
    )

    private val learned = ConcurrentHashMap<String, Livery>()

    /** Reads football-data.org's club colors, such as "Red / White". */
    fun learn(id: String, clubColors: String?) { fromNames(id, clubColors)?.let { learned[id] = it } }

    fun fromNames(id: String, clubColors: String?): Livery? {
        val colors = clubColors.orEmpty().split("/", ",").mapNotNull { named[it.trim().lowercase()] }.distinct()
        if (colors.isEmpty()) return null
        val second = colors.getOrNull(1) ?: if (colors[0] == named["white"]) 0x1A1A1CL else 0xF4F4F0L
        return l(colors[0], second, pattern(id))
    }

    fun hasColors(id: String) = known.containsKey(id) || learned.containsKey(id)

    fun of(id: String): Livery = known[id] ?: known[parent(id)] ?: learned[id] ?: when {
        id.startsWith("chess:") -> l(0xEAD7AE, 0x8A5A34, Pattern.Quarters)
        id == "f1" -> l(0xF4F4F0, 0x1A1A1C, Pattern.Quarters)
        else -> {
            val palette = listOf(0x2B55E0L, 0xC23B4AL, 0x1F7F63L, 0x7A4BB0L, 0xC97A1EL, 0x2C8FB0L, 0x8A5A34L)
            val h = hash(id)
            l(palette[h % palette.size], if (h / 7 % 2 == 0) 0xF4F4F0 else 0x17264F, pattern(id))
        }
    }

    /** "cricket:india women" and "cricket:india u19" wear India's colors. */
    private fun parent(id: String) = id.removeSuffix(" women").substringBefore(" under-19").removeSuffix(" u19").removeSuffix(" a")

    private fun hash(id: String) = id.hashCode() and 0x7fffffff
    private fun pattern(id: String) = Pattern.entries[hash(id) / 31 % Pattern.entries.size]
}

package com.anurag.crest

/** The color that fills a team's block and page. */
object TeamColors {
    const val SLATE = 0xFF3A3F4B

    /** Cricket sides that can be followed before they show up in a feed. */
    val cricketTeams = mutableListOf<Team>()

    private val known: Map<String, Long> = buildMap {
        fun cricket(name: String, color: Long, article: String = name) {
            val id = "cricket:" + name.lowercase()
            cricketTeams += Team(id, name, "wiki:$article")
            put(id, color)
        }
        fun nation(name: String, color: Long, article: String = "$name national cricket team") = cricket(name, color, article)
        nation("India", 0x1F6FD0)
        nation("Sri Lanka", 0x173A8C)
        nation("Australia", 0xF2C230)
        nation("England", 0x1B2F6B, "England cricket team")
        nation("Pakistan", 0x0F6B45)
        nation("South Africa", 0x0E7A4B)
        nation("New Zealand", 0x2A2D33)
        nation("Bangladesh", 0x0F6A4E)
        nation("West Indies", 0x7A1A35, "West Indies cricket team")
        nation("Afghanistan", 0x1C57A8)
        nation("Ireland", 0x1B8A55)
        nation("Zimbabwe", 0xC8292F)
        cricket("Sydney Sixers", 0xD9348F)
        cricket("Sydney Thunder", 0xA8D43A)
        cricket("Brisbane Heat", 0x1FA3A0)
        cricket("Perth Scorchers", 0xF27A1A)
        cricket("Melbourne Stars", 0x3BAF4A)
        cricket("Melbourne Renegades", 0xD3232E)
        cricket("Adelaide Strikers", 0x1E6FC2)
        cricket("Hobart Hurricanes", 0x5B3A98)
        cricket("Mumbai Indians", 0x1C4FA0)
        cricket("Chennai Super Kings", 0xF6CF2E)
        cricket("Royal Challengers Bengaluru", 0xC61F2D)
        cricket("Kolkata Knight Riders", 0x43246E)
        cricket("Rajasthan Royals", 0xE64C93)
        cricket("Sunrisers Hyderabad", 0xF2701D)
        cricket("Delhi Capitals", 0x1D4FA3)
        cricket("Punjab Kings", 0xD32535)
        cricket("Gujarat Titans", 0x1B2A47)
        cricket("Lucknow Super Giants", 0x2B5FB0)
        put("f1:mercedes", 0x19BFAE)
        put("f1:ferrari", 0xD6182A)
        put("f1:red_bull", 0x1E2A5E)
        put("f1:mclaren", 0xF58220)
        put("f1:aston_martin", 0x0F6B58)
        put("f1:alpine", 0x1D6FD6)
        put("f1:williams", 0x1B3FA8)
        put("f1:rb", 0x2A4BC0)
        put("f1:haas", 0xC8203A)
        put("f1:audi", 0x34373D)
        put("f1:cadillac", 0x2A2D33)
    }

    private val named = mapOf(
        "red" to 0xD81E2CL, "blue" to 0x1D4FB8L, "sky blue" to 0x7CB9E8L, "navy blue" to 0x17264FL, "navy" to 0x17264FL,
        "royal blue" to 0x1D4FB8L, "light blue" to 0x8CC4ECL, "dark blue" to 0x17264FL, "black" to 0x2A2D33L, "yellow" to 0xF5CB2EL,
        "gold" to 0xD9A93AL, "old gold" to 0xE39A2AL, "green" to 0x148048L, "dark green" to 0x0E5434L, "claret" to 0x6B1638L,
        "maroon" to 0x6B1A2CL, "burgundy" to 0x6B1A2CL, "garnet" to 0x8C1A3AL, "purple" to 0x5B3A98L, "violet" to 0x5B3A98L,
        "orange" to 0xF07A22L, "amber" to 0xF2A32AL, "pink" to 0xEE8FB8L, "brown" to 0x6E4527L, "carmine" to 0xB01E36L,
        "crimson" to 0xB01E36L, "scarlet" to 0xE0301EL, "cyan" to 0x27B4D8L, "turquoise" to 0x27B8AEL,
    )

    fun of(id: String): Long? = (known[id] ?: known[parent(id)])?.let { it or 0xFF000000 }
    fun isListed(id: String) = of(id) != null

    /** Reads football-data.org's club colors, such as "White / Blue". White is skipped, since logos sit on white. */
    fun fromNames(clubColors: String?): Long? =
        clubColors.orEmpty().split("/", ",").firstNotNullOfOrNull { named[it.trim().lowercase()] }?.let { it or 0xFF000000 }

    /** "cricket:india women" and "cricket:india u19" wear India's colors and logo. */
    fun parent(id: String) = id.removeSuffix(" women").substringBefore(" under-19").removeSuffix(" u19").removeSuffix(" a")
}

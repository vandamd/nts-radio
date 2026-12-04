package com.vandam.nts.light

sealed interface Station {
    val id: String
    val title: String
    val url: String

    /** Bundled square artwork shown in the station list. */
    val thumbnail: Int

    data class Live(
        override val id: String,
        override val title: String,
        override val url: String,
        override val thumbnail: Int,
        val channel: Int,
    ) : Station

    data class Mixtape(
        override val id: String,
        override val title: String,
        override val url: String,
        override val thumbnail: Int,
        val alias: String,
        val coverUrl: String,
    ) : Station
}

private fun cover(file: String) = "https://media2.ntslive.co.uk/resize/800x800/$file"

private fun mixtape(alias: String, title: String, stream: String, thumbnail: Int, coverFile: String) =
    Station.Mixtape(
        id = "mixtape-$alias",
        title = title,
        url = "https://stream-mixtape-geo.ntslive.net/$stream",
        thumbnail = thumbnail,
        alias = alias,
        coverUrl = cover(coverFile),
    )

val STATIONS: List<Station> = listOf(
    Station.Live("live-1", "NTS Live 1", "https://stream-relay-geo.ntslive.net/stream", R.drawable.station_live_1, 1),
    Station.Live("live-2", "NTS Live 2", "https://stream-relay-geo.ntslive.net/stream2", R.drawable.station_live_2, 2),
    mixtape("poolside", "Poolside", "mixtape4", R.drawable.station_poolside, "cf5afb01-5a68-4fa0-a1c6-415b35d09ed6_1542931200.jpeg"),
    mixtape("slow-focus", "Slow Focus", "mixtape", R.drawable.station_slow_focus, "01f7cbe6-235f-4e33-8f2f-70152c91edf1_1542931200.jpeg"),
    mixtape("100-percent-hip-hop", "Low Key", "mixtape2", R.drawable.station_mixtape_100_percent_hip_hop, "b667c612-1ef6-4bfd-ae87-0cec0a19629d_1626307200.jpeg"),
    mixtape("memory-lane", "Memory Lane", "mixtape6", R.drawable.station_memory_lane, "f889399d-6277-46e2-9be9-840bbdd25cc5_1560470400.jpeg"),
    mixtape("4-to-the-floor", "4 To The Floor", "mixtape5", R.drawable.station_mixtape_4_to_the_floor, "c3bad52d-418b-4bf6-aff5-eea3b9ff1186_1542931200.jpeg"),
    mixtape("island-time", "Island Time", "mixtape21", R.drawable.station_island_time, "68541b02-903c-4caf-bba2-538d0b9bfedc_1590451200.jpeg"),
    mixtape("the-tube", "The Tube", "mixtape26", R.drawable.station_the_tube, "f3657c6b-aa6b-4ad9-9c12-d9e9cbe7f68d_1626220800.jpeg"),
    mixtape("sheet-music", "Sheet Music", "mixtape35", R.drawable.station_sheet_music, "fe3dc346-2549-44cc-96c7-c3117056aa74_1668038400.jpeg"),
    mixtape("feelings", "Feelings", "mixtape27", R.drawable.station_feelings, "53026366-cf7c-4a57-af5c-c894d2375dc6_1626220800.jpeg"),
    mixtape("expansions", "Expansions", "mixtape3", R.drawable.station_expansions, "acc3ad65-05bd-495d-90cb-f5d81221464b_1542931200.jpeg"),
    mixtape("rap-house", "Rap House", "mixtape22", R.drawable.station_rap_house, "916a2aa3-dcc5-4eb6-abea-b2f1914fb49a_1590451200.jpeg"),
    mixtape("labyrinth", "Labyrinth", "mixtape31", R.drawable.station_labyrinth, "4ce92a36-4942-4f35-9cc4-1d3e6c2be746_1638230400.jpeg"),
    mixtape("sweat", "Sweat", "mixtape24", R.drawable.station_sweat, "f0c77a19-670b-4979-ac6e-e93f6089b5bc_1622592000.png"),
    mixtape("otaku", "Otaku", "mixtape36", R.drawable.station_otaku, "0c693fdb-544c-4b85-9679-3268afa3a273_1668038400.jpeg"),
    mixtape("the-pit", "The Pit", "mixtape34", R.drawable.station_the_pit, "9c9efb53-ce34-4a5e-997b-f8251be464a1_1668038400.jpeg"),
    mixtape("field-recordings", "Field Recordings", "mixtape23", R.drawable.station_field_recordings, "807d8db6-049d-4eeb-8515-57c02b251e73_1622592000.png"),
)

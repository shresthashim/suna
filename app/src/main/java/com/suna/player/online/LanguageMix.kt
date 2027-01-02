package com.suna.player.online

import com.suna.player.data.*
import com.suna.player.domain.searchable
import java.time.LocalDate

internal const val MAX_LANGUAGES = 3

/** Only fixed, public search phrases reach the catalog. Never interpolate a setting or a track label. */
internal enum class SongLanguage(val code: String, val nativeName: String, phrase: String? = null) {
    Nepali("ne", "नेपाली"),
    English("en", "English", "English pop hits"),
    Hindi("hi", "हिन्दी"),
    Punjabi("pa", "ਪੰਜਾਬੀ"),
    Bengali("bn", "বাংলা"),
    Tamil("ta", "தமிழ்"),
    Telugu("te", "తెలుగు"),
    Urdu("ur", "اردو"),
    Marathi("mr", "मराठी"),
    Malayalam("ml", "മലയാളം"),
    Korean("ko", "한국어", "Korean pop songs"),
    Japanese("ja", "日本語", "Japanese pop songs"),
    Mandarin("zh", "中文", "Mandopop hits"),
    Spanish("es", "Español", "Spanish pop hits"),
    French("fr", "Français", "French pop songs"),
    Arabic("ar", "العربية"),
    Portuguese("pt", "Português", "música brasileira"),
    Indonesian("id", "Bahasa Indonesia"),
    Thai("th", "ไทย", "Thai pop songs"),
    German("de", "Deutsch");

    val search = Discovery.Search(phrase ?: "$name songs", Scope.Songs, Provider.YouTube)

    companion object {
        fun choices(saved: Set<String>) = entries.filter { it.code in saved }.take(MAX_LANGUAGES)
            .ifEmpty { listOf(Nepali, English) }
    }
}

internal data class Pick(val result: StreamResult, val language: SongLanguage, val why: String)

/** Round-robin across the listener's selections so one large page never crowds out a smaller one. */
internal fun languageMix(
    pages: Map<SongLanguage, List<StreamResult>>, streams: List<Item>, history: Boolean,
    day: LocalDate = LocalDate.now(),
): List<Pick> {
    val known = streams.filter { it.online && it.provider == Provider.YouTube }.associateBy(Item::uri)
    val preferences = SongPreferences(known.values.toList(), history, day)
    val groups = pages.map { (language, page) ->
        val results = page.filter { it.item.online && it.item.provider == Provider.YouTube &&
            it.item.duration in 30_000..900_000L }.associateBy { it.item.uri }
        val tracks = results.map { (uri, hit) ->
            known[uri]?.let { hit.item.copy(mark = it.mark) } ?: hit.item
        }
        preferences.rank(tracks).map { (track, why) ->
            Pick(results.getValue(track.uri).copy(item = track), language, why)
        }.toMutableList()
    }
    val seen = hashSetOf<String>()
    val labels = hashSetOf<Pair<String, String>>()
    return buildList {
        while (size < RESULT_LIMIT && groups.any { it.isNotEmpty() }) {
            for (group in groups) {
                if (size == RESULT_LIMIT) break
                while (group.isNotEmpty()) {
                    val previous = lastOrNull()?.result?.item?.artist
                    val next = group.indexOfFirst { it.result.item.artist != previous }.coerceAtLeast(0)
                    val pick = group.removeAt(next)
                    val item = pick.result.item
                    if (!seen.add(item.uri) || !labels.add(searchable(item.artist) to searchable(item.title))) continue
                    add(pick)
                    break
                }
            }
        }
    }
}

package com.virallab.STOEngineReviewer.data.repository

import android.content.Context
import com.virallab.STOEngineReviewer.data.model.Deck
import kotlinx.serialization.json.Json

class DeckRepository(private val context: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = false
    }

    private val deckIds: List<String> = (1..17).map { "e$it" }

    @Volatile
    private var cache: List<Deck>? = null

    fun loadAllDecks(): List<Deck> {
        cache?.let { return it }
        val loaded = deckIds.map { id ->
            context.assets.open("decks/$id.json").bufferedReader().use { reader ->
                json.decodeFromString<Deck>(reader.readText())
            }
        }
        cache = loaded
        return loaded
    }

    fun loadDeck(deckId: String): Deck {
        return loadAllDecks().firstOrNull { it.id == deckId }
            ?: context.assets.open("decks/$deckId.json").bufferedReader().use { reader ->
                json.decodeFromString<Deck>(reader.readText())
            }
    }

    companion object {
        /** For tests: parse a deck JSON string. */
        fun parseDeck(jsonString: String): Deck {
            val json = Json { ignoreUnknownKeys = true }
            return json.decodeFromString<Deck>(jsonString)
        }
    }
}

package com.serenity.launcher.domain

import com.serenity.launcher.data.DictionaryApi
import com.serenity.launcher.data.WordDictionary
import com.serenity.launcher.data.WordOfTheDayStore
import com.serenity.launcher.data.model.WordEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Orchestrates the word-of-the-day feature: on each unlock a candidate is
 * picked from the bundled dictionary, enriched from the network API when
 * available, and persisted so it can be shown and looked up later.
 */
class WordOfTheDayRepository(
    private val dictionary: WordDictionary,
    private val api: DictionaryApi,
    private val store: WordOfTheDayStore
) {

    private val advanceMutex = Mutex()

    fun currentWord(): Flow<WordEntry?> = store.current.map { it.entry }

    suspend fun currentStoredEntry(): WordEntry? = currentWord().first()

    suspend fun entryByWord(word: String): WordEntry? = dictionary.entryByWord(word)

    /**
     * Picks a fresh word (never the previous one) and saves it. The bundled
     * definition is saved first so the change is visible immediately on every
     * unlock even offline, then upgraded with richer API data when the network
     * answers (only if the word was not replaced meanwhile).
     *
     * [skipIfAdvancedWithinMs] ignores the call when a word was already picked
     * very recently (e.g. when both the unlock receiver and the home screen
     * detect the same unlock), so a single unlock advances the word exactly
     * once. Concurrent calls are serialized.
     */
    suspend fun advanceWord(skipIfAdvancedWithinMs: Long = 0): WordEntry? =
        advanceMutex.withLock {
            if (skipIfAdvancedWithinMs > 0) {
                val current = store.current.first()
                if (System.currentTimeMillis() - current.pickedAt < skipIfAdvancedWithinMs) {
                    return@withLock current.entry
                }
            }
            val previous = currentStoredEntry()
            val candidate = dictionary.randomEntry(excluding = previous?.word) ?: return@withLock null
            store.save(candidate)
            val enriched = runCatching { api.fetch(candidate.word) }
                .getOrNull()
                ?.takeIf { it.meaning.isNotBlank() }
            if (enriched != null && currentStoredEntry()?.word == candidate.word) {
                store.save(enriched)
            }
            candidate
        }
}
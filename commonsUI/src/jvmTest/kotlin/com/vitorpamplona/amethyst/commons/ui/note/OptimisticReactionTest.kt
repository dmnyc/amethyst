/*
 * Copyright (c) 2025 Vitor Pamplona
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy of
 * this software and associated documentation files (the "Software"), to deal in
 * the Software without restriction, including without limitation the rights to use,
 * copy, modify, merge, publish, distribute, sublicense, and/or sell copies of the
 * Software, and to permit persons to whom the Software is furnished to do so,
 * subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS
 * FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR
 * COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN
 * AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION
 * WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package com.vitorpamplona.amethyst.commons.ui.note

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.vitorpamplona.amethyst.commons.model.User
import com.vitorpamplona.amethyst.commons.model.cache.LocalCache
import com.vitorpamplona.amethyst.commons.ui.theme.AmethystPreviewTheme
import com.vitorpamplona.amethyst.commons.viewmodels.PendingReaction
import com.vitorpamplona.amethyst.commons.viewmodels.mockAccountViewModel
import com.vitorpamplona.quartz.nip01Core.core.Event
import com.vitorpamplona.quartz.nip01Core.crypto.KeyPair
import com.vitorpamplona.quartz.nip01Core.signers.NostrSignerInternal
import com.vitorpamplona.quartz.nip10Notes.TextNoteEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.Rule
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class OptimisticReactionTest {
    @get:Rule(order = 0)
    val mainDispatcherRule =
        object : TestWatcher() {
            override fun starting(description: Description) {
                Dispatchers.setMain(UnconfinedTestDispatcher())
            }

            override fun finished(description: Description) {
                Dispatchers.resetMain()
            }
        }

    @get:Rule(order = 1)
    val compose = createComposeRule()

    @Test
    fun resolveDisplayedReactionOverlaysPendingAddAndRemove() {
        val addRocket = PendingReaction(reaction = "\uD83D\uDE80", isRemoving = false, countDelta = 1, token = 1L)
        assertEquals("\uD83D\uDE80", resolveDisplayedReaction(emptyList(), addRocket))
        assertEquals("\uD83D\uDE80", resolveDisplayedReaction(listOf("+"), addRocket))

        val removeHeart = PendingReaction(reaction = "+", isRemoving = true, countDelta = -1, token = 2L)
        assertNull(resolveDisplayedReaction(listOf("+"), removeHeart))
        assertEquals("\uD83D\uDE80", resolveDisplayedReaction(listOf("+", "\uD83D\uDE80"), removeHeart))

        assertEquals("+", resolveDisplayedReaction(listOf("+"), null))
        assertNull(resolveDisplayedReaction(emptyList(), null))
    }

    @Test
    fun resolveDisplayedReactionCountAvoidsDoubleCountingOnceCommitted() {
        val add = PendingReaction(reaction = "\uD83D\uDE80", isRemoving = false, countDelta = 1, token = 1L)
        assertEquals(1, resolveDisplayedReactionCount(currentCount = 0, hasPendingReactionInCache = false, pending = add))
        assertEquals(1, resolveDisplayedReactionCount(currentCount = 1, hasPendingReactionInCache = true, pending = add))

        val remove = PendingReaction(reaction = "\uD83D\uDE80", isRemoving = true, countDelta = -1, token = 2L)
        assertEquals(0, resolveDisplayedReactionCount(currentCount = 1, hasPendingReactionInCache = true, pending = remove))
        assertEquals(0, resolveDisplayedReactionCount(currentCount = 0, hasPendingReactionInCache = false, pending = remove))
        assertEquals(0, resolveDisplayedReactionCount(currentCount = 0, hasPendingReactionInCache = true, pending = remove))
    }

    @Test
    fun reactToOrDeleteUpdatesUiAndCacheWithoutWaitingForRelayOk() {
        val authorSigner = NostrSignerInternal(KeyPair())
        val signedEvent: Event = runBlocking { authorSigner.sign(TextNoteEvent.build("Hello world")) }
        val note = LocalCache.getOrCreateNote(signedEvent.id)
        val author: User = LocalCache.getOrCreateUser(signedEvent.pubKey)
        note.loadEvent(signedEvent, author, emptyList())

        lateinit var accountViewModel: com.vitorpamplona.amethyst.commons.viewmodels.AccountViewModel
        compose.setContent {
            AmethystPreviewTheme(dark = true) {
                accountViewModel = mockAccountViewModel()
                ObserveLikeIcon(note, accountViewModel) { reaction ->
                    if (reaction != null) {
                        androidx.compose.material3.Text(reaction)
                    }
                }
                ObserveLikeText(note, accountViewModel) { count ->
                    androidx.compose.material3.Text("count:$count")
                }
            }
        }

        compose.onNodeWithText("count:0").assertIsDisplayed()

        // Fire an emoji reaction while tracked broadcasts are enabled (default ALWAYS).
        // Even with no relay ever answering OK, the UI reflects it immediately and LocalCache
        // consumes the signed reaction well before BroadcastTracker's 10s timeout.
        accountViewModel.reactToOrDelete(note, "\uD83D\uDE80")

        compose.onNodeWithText("\uD83D\uDE80").assertIsDisplayed()
        compose.onNodeWithText("count:1").assertIsDisplayed()

        compose.waitUntil(timeoutMillis = 2_000L) {
            note.hasReacted(accountViewModel.userProfile(), "\uD83D\uDE80")
        }
        assertTrue(note.hasReacted(accountViewModel.userProfile(), "\uD83D\uDE80"))
        assertEquals(1, note.countReactions())
    }
}

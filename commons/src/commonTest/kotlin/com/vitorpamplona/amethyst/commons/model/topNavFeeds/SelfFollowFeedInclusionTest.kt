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
package com.vitorpamplona.amethyst.commons.model.topNavFeeds

import com.vitorpamplona.amethyst.commons.model.nip02FollowLists.Kind3FollowListState
import com.vitorpamplona.amethyst.commons.model.serverList.MergedFollowListsState
import com.vitorpamplona.amethyst.commons.model.topNavFeeds.allFollows.AllFollowsByOutboxTopNavFilter
import com.vitorpamplona.amethyst.commons.model.topNavFeeds.allFollows.AllFollowsByProxyTopNavFilter
import com.vitorpamplona.amethyst.commons.model.topNavFeeds.allFollows.AllFollowsFeedFlow
import com.vitorpamplona.amethyst.commons.model.topNavFeeds.allUserFollows.AllUserFollowsByOutboxTopNavFilter
import com.vitorpamplona.amethyst.commons.model.topNavFeeds.allUserFollows.AllUserFollowsByProxyTopNavFilter
import com.vitorpamplona.amethyst.commons.model.topNavFeeds.allUserFollows.AllUserFollowsFeedFlow
import com.vitorpamplona.amethyst.commons.model.topNavFeeds.allUserFollows.Kind3UserFollowsFeedFlow
import com.vitorpamplona.quartz.nip01Core.relay.normalizer.NormalizedRelayUrl
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class SelfFollowFeedInclusionTest {
    private val me = "1".repeat(64)
    private val alice = "2".repeat(64)
    private val bob = "3".repeat(64)
    private val noRelays = MutableStateFlow(emptySet<NormalizedRelayUrl>())
    private val proxyRelays = MutableStateFlow(setOf(NormalizedRelayUrl("wss://proxy.example.com/")))

    private val kind3WithoutSelf =
        Kind3FollowListState.Kind3Follows(
            authors = setOf(alice),
            authorsPlusMe = setOf(alice, me),
        )

    private val mergedWithoutSelf =
        MergedFollowListsState.AllFollows(
            authors = setOf(alice, bob),
            authorsPlusMe = setOf(alice, bob, me),
        )

    @Test
    fun allFollowsFeedFlowIncludesSelfWithoutMutatingAuthors() {
        assertFalse(me in mergedWithoutSelf.authors)

        val outboxFlow = AllFollowsFeedFlow(MutableStateFlow(mergedWithoutSelf), noRelays, noRelays, noRelays)
        val outboxFilter = assertIs<AllFollowsByOutboxTopNavFilter>(outboxFlow.startValue())
        assertTrue(outboxFilter.matchAuthor(me))
        assertTrue(outboxFilter.matchAuthor(alice))
        assertTrue(outboxFilter.matchAuthor(bob))

        val proxyFlow = AllFollowsFeedFlow(MutableStateFlow(mergedWithoutSelf), noRelays, noRelays, proxyRelays)
        val proxyFilter = assertIs<AllFollowsByProxyTopNavFilter>(proxyFlow.startValue())
        assertTrue(proxyFilter.matchAuthor(me))
        assertTrue(proxyFilter.matchAuthor(alice))
    }

    @Test
    fun allUserFollowsFeedFlowIncludesSelfWithoutRequiringKind3SelfFollow() {
        val outboxFlow = AllUserFollowsFeedFlow(MutableStateFlow(mergedWithoutSelf), noRelays, noRelays, noRelays)
        val outboxFilter = assertIs<AllUserFollowsByOutboxTopNavFilter>(outboxFlow.startValue())
        assertTrue(outboxFilter.matchAuthor(me))
        assertTrue(outboxFilter.matchAuthor(alice))

        val proxyFlow = AllUserFollowsFeedFlow(MutableStateFlow(mergedWithoutSelf), noRelays, noRelays, proxyRelays)
        val proxyFilter = assertIs<AllUserFollowsByProxyTopNavFilter>(proxyFlow.startValue())
        assertTrue(proxyFilter.matchAuthor(me))
        assertTrue(proxyFilter.matchAuthor(bob))
    }

    @Test
    fun kind3UserFollowsFeedFlowIncludesSelfWithoutRequiringKind3SelfFollow() {
        assertFalse(me in kind3WithoutSelf.authors)

        val outboxFlow = Kind3UserFollowsFeedFlow(MutableStateFlow(kind3WithoutSelf), noRelays, noRelays, noRelays)
        val outboxFilter = assertIs<AllUserFollowsByOutboxTopNavFilter>(outboxFlow.startValue())
        assertTrue(outboxFilter.matchAuthor(me))
        assertTrue(outboxFilter.matchAuthor(alice))

        val proxyFlow = Kind3UserFollowsFeedFlow(MutableStateFlow(kind3WithoutSelf), noRelays, noRelays, proxyRelays)
        val proxyFilter = assertIs<AllUserFollowsByProxyTopNavFilter>(proxyFlow.startValue())
        assertTrue(proxyFilter.matchAuthor(me))
        assertTrue(proxyFilter.matchAuthor(alice))
    }
}

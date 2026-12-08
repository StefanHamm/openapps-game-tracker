package com.scoredeck.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HostedGameFollowTest {

    private val known = setOf("wizard", "skyjo", "flip7")

    @Test
    fun `host opening a different installed game follows that game`() {
        assertEquals(
            "skyjo",
            HostedGameFollow.gameToFollow(
                isHost = true,
                previousGameId = "wizard",
                nextGameId = "skyjo",
                knownGameIds = known
            )
        )
    }

    @Test
    fun `backing out to the library keeps the hosted game`() {
        assertNull(
            HostedGameFollow.gameToFollow(
                isHost = true,
                previousGameId = "wizard",
                nextGameId = null,
                knownGameIds = known
            )
        )
    }

    @Test
    fun `guests and same-game opens do not retarget`() {
        assertNull(
            HostedGameFollow.gameToFollow(
                isHost = false,
                previousGameId = "wizard",
                nextGameId = "skyjo",
                knownGameIds = known
            )
        )
        assertNull(
            HostedGameFollow.gameToFollow(
                isHost = true,
                previousGameId = "wizard",
                nextGameId = "wizard",
                knownGameIds = known
            )
        )
    }

    @Test
    fun `unknown game ids are ignored`() {
        assertNull(
            HostedGameFollow.gameToFollow(
                isHost = true,
                previousGameId = "wizard",
                nextGameId = "not-installed",
                knownGameIds = known
            )
        )
    }

    @Test
    fun `older guest revisions are dropped`() {
        assertTrue(HostedGameFollow.acceptGuestRevision(lastApplied = 4L, incoming = 4L))
        assertTrue(HostedGameFollow.acceptGuestRevision(lastApplied = 4L, incoming = 5L))
        assertFalse(HostedGameFollow.acceptGuestRevision(lastApplied = 5L, incoming = 4L))
    }
}

package com.scoredeck.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GroupPlayTargetTest {

    private val catalog = listOf("flip7", "wizard", "scrabble")

    @Test
    fun `open game wins over the last played game`() {
        assertEquals(
            "scrabble",
            GroupPlayTarget.resolve(
                selectedGameId = "scrabble",
                lastPlayedGameId = "wizard",
                pluginIds = catalog
            )
        )
    }

    @Test
    fun `last played game is used when nothing is open`() {
        assertEquals(
            "wizard",
            GroupPlayTarget.resolve(
                selectedGameId = null,
                lastPlayedGameId = "wizard",
                pluginIds = catalog
            )
        )
    }

    @Test
    fun `several games and no history does not pick the first plugin`() {
        assertNull(
            GroupPlayTarget.resolve(
                selectedGameId = null,
                lastPlayedGameId = null,
                pluginIds = catalog
            )
        )
    }

    @Test
    fun `unknown ids are ignored`() {
        assertEquals(
            "wizard",
            GroupPlayTarget.resolve(
                selectedGameId = "retired",
                lastPlayedGameId = "wizard",
                pluginIds = catalog
            )
        )
        assertNull(
            GroupPlayTarget.resolve(
                selectedGameId = "retired",
                lastPlayedGameId = "also-retired",
                pluginIds = catalog
            )
        )
    }

    @Test
    fun `a single game app always plays that game`() {
        assertEquals(
            "flip7",
            GroupPlayTarget.resolve(
                selectedGameId = null,
                lastPlayedGameId = null,
                pluginIds = listOf("flip7")
            )
        )
    }
}

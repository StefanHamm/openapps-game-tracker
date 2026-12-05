package com.scoredeck.hub

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HubShelfTest {

    private val catalog = setOf("flip7", "wizard", "scrabble")

    @Test
    fun decode_blankOrNull_isEmpty() {
        assertTrue(HubShelf.decode(null).isEmpty())
        assertTrue(HubShelf.decode("").isEmpty())
        assertTrue(HubShelf.decode("   \n  ").isEmpty())
    }

    @Test
    fun decode_trimsAndDropsDuplicates() {
        assertEquals(
            listOf("flip7", "wizard"),
            HubShelf.decode(" flip7 \n\nwizard\nflip7\n")
        )
    }

    @Test
    fun encode_roundTripsDistinctOrder() {
        val encoded = HubShelf.encode(listOf("flip7", "wizard", "flip7"))
        assertEquals(listOf("flip7", "wizard"), HubShelf.decode(encoded))
    }

    @Test
    fun add_appendsKnownIdsAndIgnoresDuplicates() {
        val once = HubShelf.add(emptyList(), "wizard", catalog)
        val twice = HubShelf.add(once, "wizard", catalog)
        val withFlip = HubShelf.add(twice, " flip7 ", catalog)
        assertEquals(listOf("wizard", "flip7"), withFlip)
        assertEquals(once, twice)
    }

    @Test
    fun add_rejectsUnknownOrBlankIds() {
        assertEquals(emptyList<String>(), HubShelf.add(emptyList(), "spynet", catalog))
        assertEquals(emptyList<String>(), HubShelf.add(emptyList(), "  ", catalog))
    }

    @Test
    fun remove_dropsOnlyTheRequestedId() {
        val current = listOf("flip7", "wizard")
        assertEquals(listOf("flip7"), HubShelf.remove(current, "wizard"))
        assertEquals(current, HubShelf.remove(current, "missing"))
    }

    @Test
    fun move_relocatesItemAndIgnoresInvalidIndices() {
        val current = listOf("flip7", "wizard", "scrabble")
        assertEquals(listOf("wizard", "scrabble", "flip7"), HubShelf.move(current, 0, 2))
        assertEquals(listOf("scrabble", "flip7", "wizard"), HubShelf.move(current, 2, 0))
        assertEquals(current, HubShelf.move(current, 1, 1))
        assertEquals(current, HubShelf.move(current, -1, 1))
        assertEquals(current, HubShelf.move(current, 0, 5))
    }

    @Test
    fun reorder_matchesOrderWhilePreservingCurrentMembership() {
        val current = listOf("flip7", "wizard", "scrabble")
        assertEquals(
            listOf("scrabble", "flip7", "wizard"),
            HubShelf.reorder(current, listOf("scrabble", "flip7", "wizard"))
        )
        // Unknown ids are ignored, duplicates collapsed, and missing current ids stay appended.
        assertEquals(
            listOf("scrabble", "flip7", "wizard"),
            HubShelf.reorder(current, listOf("spynet", "scrabble", "scrabble", "flip7"))
        )
        assertEquals(current, HubShelf.reorder(current, current))
    }

    @Test
    fun acceptLastPlayed_keepsKnownIdsOnly() {
        assertEquals("wizard", HubShelf.acceptLastPlayed(" wizard ", catalog))
        assertNull(HubShelf.acceptLastPlayed(null, catalog))
        assertNull(HubShelf.acceptLastPlayed("  ", catalog))
        assertNull(HubShelf.acceptLastPlayed("retired", catalog))
    }

    @Test
    fun reconcile_keepsOrderAndDropsUnknownIds() {
        assertEquals(
            listOf("wizard", "flip7"),
            HubShelf.reconcile(listOf("wizard", "retired", "flip7", "wizard"), catalog)
        )
    }

    @Test
    fun matchesQuery_isCaseInsensitiveAcrossTitleAndTagline() {
        assertTrue(HubShelf.matchesQuery("Flip 7", "Push your luck", ""))
        assertTrue(HubShelf.matchesQuery("Flip 7", "Push your luck", "  FLIP "))
        assertTrue(HubShelf.matchesQuery("Flip 7", "Push your luck", "luck"))
        assertFalse(HubShelf.matchesQuery("Flip 7", "Push your luck", "wizard"))
    }
}

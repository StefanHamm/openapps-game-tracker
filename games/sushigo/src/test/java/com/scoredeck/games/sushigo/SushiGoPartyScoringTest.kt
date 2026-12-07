package com.scoredeck.games.sushigo

import com.scoredeck.core.model.Player
import com.scoredeck.core.model.PlayerGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Comprehensive verification of Sushi Go Party! rules, official preset menus,
 * 2-8 player scaling, Party card scoring, dessert tiebreakers, and sync compatibility.
 */
class SushiGoPartyScoringTest {

    private fun group(count: Int) = PlayerGroup(
        id = "g_$count",
        name = "Party Table",
        accentColorHex = 0xFFE11D48,
        players = (1..count).map { idx ->
            Player(id = "p$idx", name = "Player$idx", colorHex = 0xFF4F46E5 + idx)
        }
    )

    @Test
    fun `all 8 official presets produce valid 8-slot menus and round-trip matchingPreset`() {
        assertEquals(8, SushiGoPartyPreset.entries.size)
        SushiGoPartyPreset.entries.forEach { preset ->
            val menu = preset.toMenu()
            assertTrue("$preset should be valid", menu.isValid)
            assertEquals(3, menu.appetizers.distinct().size)
            assertEquals(2, menu.specials.distinct().size)
            assertEquals(preset, menu.matchingPreset())
        }
    }

    @Test
    fun `custom menu toggles enforce 3 appetizers and 2 specials`() {
        var menu = SushiGoPartyPreset.MY_FIRST_MEAL.toMenu()
        // Already at 3 appetizers: trying to add a 4th does nothing until one is removed
        val unchanged = menu.toggleAppetizer(SushiGoAppetizerType.EEL)
        assertEquals(menu.appetizers, unchanged.appetizers)

        // Remove Miso Soup -> invalid (2/3)
        menu = menu.toggleAppetizer(SushiGoAppetizerType.MISO_SOUP)
        assertFalse(menu.isValid)
        assertNull(menu.matchingPreset())

        // Add Eel -> valid again (3/3)
        menu = menu.toggleAppetizer(SushiGoAppetizerType.EEL)
        assertTrue(menu.isValid)
        assertTrue(menu.hasAppetizer(SushiGoAppetizerType.EEL))

        // Same for specials (2/2)
        val unchangedSpec = menu.toggleSpecial(SushiGoSpecialType.TAKEOUT_BOX)
        assertEquals(menu.specials, unchangedSpec.specials)
        menu = menu.toggleSpecial(SushiGoSpecialType.TEA)
        assertFalse(menu.isValid)
        menu = menu.toggleSpecial(SushiGoSpecialType.TAKEOUT_BOX)
        assertTrue(menu.isValid)
        assertTrue(menu.hasTakeoutBox)
    }

    @Test
    fun `party hand sizes and round dessert counts match official rulebook for 2 to 8 players`() {
        // Hand sizes: 2-3p=10, 4-5p=9, 6-7p=8, 8p=7
        assertEquals(10, SushiGoScoring.cardsPerRound(2, SushiGoGameMode.PARTY))
        assertEquals(10, SushiGoScoring.cardsPerRound(3, SushiGoGameMode.PARTY))
        assertEquals(9, SushiGoScoring.cardsPerRound(4, SushiGoGameMode.PARTY))
        assertEquals(9, SushiGoScoring.cardsPerRound(5, SushiGoGameMode.PARTY))
        assertEquals(8, SushiGoScoring.cardsPerRound(6, SushiGoGameMode.PARTY))
        assertEquals(8, SushiGoScoring.cardsPerRound(7, SushiGoGameMode.PARTY))
        assertEquals(7, SushiGoScoring.cardsPerRound(8, SushiGoGameMode.PARTY))
        assertNull(SushiGoScoring.cardsPerRound(9, SushiGoGameMode.PARTY))

        // Desserts per round: 2-5p -> 5/3/2; 6-8p -> 7/5/3
        for (p in 2..5) {
            assertEquals(listOf(5, 3, 2), (1..3).map { SushiGoScoring.partyDessertsForRound(p, it) })
        }
        for (p in 6..8) {
            assertEquals(listOf(7, 5, 3), (1..3).map { SushiGoScoring.partyDessertsForRound(p, it) })
        }
        assertNull(SushiGoScoring.partyDessertsForRound(1, 1))
        assertNull(SushiGoScoring.partyDessertsForRound(9, 1))
    }

    @Test
    fun `six to eight player Maki rules award 6 4 2 with tie splitting and place skipping`() {
        // Clear 1st, 2nd, 3rd
        assertEquals(
            mapOf("p1" to 6, "p2" to 4, "p3" to 2, "p4" to 0, "p5" to 0, "p6" to 0),
            SushiGoScoring.computeMakiBonuses(
                mapOf("p1" to 6, "p2" to 5, "p3" to 3, "p4" to 2, "p5" to 1, "p6" to 0),
                useSixToEightRules = true
            )
        )

        // 2-way tie for 1st: split 6 (+3 each), 2nd skipped, next gets 3rd (+2)
        assertEquals(
            mapOf("p1" to 3, "p2" to 3, "p3" to 2, "p4" to 0, "p5" to 0, "p6" to 0),
            SushiGoScoring.computeMakiBonuses(
                mapOf("p1" to 5, "p2" to 5, "p3" to 4, "p4" to 2, "p5" to 1, "p6" to 0),
                useSixToEightRules = true
            )
        )

        // 3-way tie for 1st: split 6 (+2 each), both 2nd & 3rd skipped
        assertEquals(
            mapOf("p1" to 2, "p2" to 2, "p3" to 2, "p4" to 0, "p5" to 0, "p6" to 0),
            SushiGoScoring.computeMakiBonuses(
                mapOf("p1" to 4, "p2" to 4, "p3" to 4, "p4" to 3, "p5" to 1, "p6" to 0),
                useSixToEightRules = true
            )
        )

        // Clear 1st, 2-way tie for 2nd: 1st +6, 2nd split 4 (+2 each), 3rd skipped
        assertEquals(
            mapOf("p1" to 6, "p2" to 2, "p3" to 2, "p4" to 0, "p5" to 0, "p6" to 0),
            SushiGoScoring.computeMakiBonuses(
                mapOf("p1" to 7, "p2" to 4, "p3" to 4, "p4" to 3, "p5" to 1, "p6" to 0),
                useSixToEightRules = true
            )
        )

        // Clear 1st, clear 2nd, 2-way tie for 3rd: 1st +6, 2nd +4, 3rd split 2 (+1 each)
        assertEquals(
            mapOf("p1" to 6, "p2" to 4, "p3" to 1, "p4" to 1, "p5" to 0, "p6" to 0),
            SushiGoScoring.computeMakiBonuses(
                mapOf("p1" to 7, "p2" to 5, "p3" to 3, "p4" to 3, "p5" to 1, "p6" to 0),
                useSixToEightRules = true
            )
        )
    }

    @Test
    fun `temaki gives full plus 4 and minus 4 to tied players and waives penalty in 2 player games`() {
        // 4 players: clear most and fewest
        assertEquals(
            mapOf("p1" to 4, "p2" to 0, "p3" to 0, "p4" to -4),
            SushiGoScoring.computeTemakiBonuses(mapOf("p1" to 3, "p2" to 2, "p3" to 1, "p4" to 0))
        )

        // Tied for most AND tied for fewest -> all tied receive FULL +4 / -4
        assertEquals(
            mapOf("p1" to 4, "p2" to 4, "p3" to -4, "p4" to -4),
            SushiGoScoring.computeTemakiBonuses(mapOf("p1" to 2, "p2" to 2, "p3" to 0, "p4" to 0))
        )

        // All equal -> 0
        assertEquals(
            mapOf("p1" to 0, "p2" to 0, "p3" to 0),
            SushiGoScoring.computeTemakiBonuses(mapOf("p1" to 1, "p2" to 1, "p3" to 1))
        )

        // 2-player game: fewest does NOT lose -4
        assertEquals(
            mapOf("p1" to 4, "p2" to 0),
            SushiGoScoring.computeTemakiBonuses(mapOf("p1" to 3, "p2" to 1), playerCount = 2)
        )
    }

    @Test
    fun `eel tofu miso soup onigiri edamame soy sauce tea and takeout box score accurately`() {
        // Eel: 0 -> 0, 1 -> -3, 2+ -> +7
        assertEquals(listOf(0, -3, 7, 7, 7), (0..4).map { SushiGoScoring.eelPoints(it) })

        // Tofu: 0 -> 0, 1 -> +2, 2 -> +6, 3+ -> 0
        assertEquals(listOf(0, 2, 6, 0, 0), (0..4).map { SushiGoScoring.tofuPoints(it) })

        // Miso Soup: +3 each
        assertEquals(9, SushiGoRoundEntry(misoSoup = 3).misoSoupPoints)

        // Onigiri optimal multi-sets: 1->1, 2->4, 3->9, 4->16
        assertEquals(0, SushiGoScoring.onigiriPoints(0, 0, 0, 0))
        assertEquals(1, SushiGoScoring.onigiriPoints(1, 0, 0, 0))
        assertEquals(4, SushiGoScoring.onigiriPoints(1, 1, 0, 0))
        assertEquals(9, SushiGoScoring.onigiriPoints(1, 1, 1, 0))
        assertEquals(16, SushiGoScoring.onigiriPoints(1, 1, 1, 1))
        // 4 identical circles = four sets of 1 = 4 pts
        assertEquals(4, SushiGoScoring.onigiriPoints(4, 0, 0, 0))
        // 2 circles, 1 triangle, 1 square, 1 rectangle = set of 4 (16) + set of 1 (1) = 17
        assertEquals(17, SushiGoScoring.onigiriPoints(2, 1, 1, 1))
        // 3 circles, 2 triangles, 1 square = set of 3 (9) + set of 2 (4) + set of 1 (1) = 14
        assertEquals(14, SushiGoScoring.onigiriPoints(3, 2, 1, 0))

        // Edamame: solo = 0; 2 players = 1/card; 6 players = capped at 4/card
        assertEquals(
            mapOf("p1" to 0, "p2" to 0, "p3" to 0),
            SushiGoScoring.computeEdamameBonuses(mapOf("p1" to 3, "p2" to 0, "p3" to 0))
        )
        assertEquals(
            mapOf("p1" to 3, "p2" to 1, "p3" to 0),
            SushiGoScoring.computeEdamameBonuses(mapOf("p1" to 3, "p2" to 1, "p3" to 0))
        )
        assertEquals(
            mapOf("p1" to 8, "p2" to 4, "p3" to 4, "p4" to 4, "p5" to 4, "p6" to 4),
            SushiGoScoring.computeEdamameBonuses(
                mapOf("p1" to 2, "p2" to 1, "p3" to 1, "p4" to 1, "p5" to 1, "p6" to 1)
            )
        )

        // Soy Sauce (+4 each), Tea (tea * colorSet), Takeout Box (+2 each)
        val specials = SushiGoRoundEntry(
            soySauce = 2,
            tea = 2,
            teaColorSet = 4,
            takeoutBoxCards = 3
        )
        assertEquals(8, specials.soySaucePoints)
        assertEquals(8, specials.teaPoints)
        assertEquals(6, specials.takeoutBoxPoints)

        // Clearing Tea back to 0 automatically resets teaColorSet to avoid stuck empty state
        val clearedTea = SushiGoRoundEntry(tea = 1, teaColorSet = 5).withCount(SushiGoCardType.TEA, 0)
        assertEquals(0, clearedTea.tea)
        assertEquals(0, clearedTea.teaColorSet)
        assertTrue(clearedTea.isEmpty)

        // Uramaki: single place or lapping multiple places in one round
        val lapped = SushiGoRoundEntry(uramaki1st = 1, uramaki3rd = 1)
        assertEquals(10, lapped.uramakiPoints)
    }

    @Test
    fun `green tea ice cream and fruit score accurately at game end`() {
        // Green Tea Ice Cream: +12 per set of 4
        assertEquals(
            listOf(0, 0, 0, 0, 12, 12, 12, 12, 24),
            (0..8).map { SushiGoScoring.greenTeaIceCreamPoints(it) }
        )

        // Fruit single-type table: 0->-2, 1->0, 2->1, 3->3, 4->6, 5+->10
        assertEquals(
            listOf(-2, 0, 1, 3, 6, 10, 10),
            (0..6).map { SushiGoScoring.fruitTypePoints(it) }
        )
        // Zero of all 3 fruits = -6
        assertEquals(-6, SushiGoScoring.fruitPoints(0, 0, 0))
        // 3 watermelon (+3), 1 pineapple (0), 0 orange (-2) = +1
        assertEquals(1, SushiGoScoring.fruitPoints(3, 1, 0))
        // 5 watermelon (+10), 4 pineapple (+6), 2 orange (+1) = +17
        assertEquals(17, SushiGoScoring.fruitPoints(5, 4, 2))
    }

    @Test
    fun `full 3 round Party match with Master Menu computes Fruit scoring dessert tiebreak undo and stats`() {
        val controller = SushiGoController()
        val menu = SushiGoPartyPreset.MASTER_MENU.toMenu()
        // Master Menu: Temaki | Sashimi, Tofu, Onigiri | Spoon, Takeout Box | Fruit
        controller.startMatch(group(3), SushiGoGameMode.PARTY, menu)

        val init = controller.match.value!!
        assertTrue(init.isPartyMode)
        assertEquals(SushiGoRollType.TEMAKI, init.activeRoll)
        assertEquals(SushiGoDessertType.FRUIT, init.activeDessert)

        // Round 1:
        // p1: 2 Temaki (+4), 2 Tofu (+6), 2 Takeout Box (+4), 2 Watermelon icons -> R1 = 14
        controller.setCardCount("p1", SushiGoCardType.TEMAKI, 2)
        controller.setCardCount("p1", SushiGoCardType.TOFU, 2)
        controller.setCardCount("p1", SushiGoCardType.TAKEOUT_BOX_CARDS, 2)
        controller.setCardCount("p1", SushiGoCardType.FRUIT_WATERMELON, 2)

        // p2: 1 Temaki (0), Onigiri 4 unique shapes (+16), 2 Pineapple + 2 Orange -> R1 = 16
        controller.setCardCount("p2", SushiGoCardType.TEMAKI, 1)
        controller.setCardCount("p2", SushiGoCardType.ONIGIRI_CIRCLE, 1)
        controller.setCardCount("p2", SushiGoCardType.ONIGIRI_TRIANGLE, 1)
        controller.setCardCount("p2", SushiGoCardType.ONIGIRI_SQUARE, 1)
        controller.setCardCount("p2", SushiGoCardType.ONIGIRI_RECTANGLE, 1)
        controller.setCardCount("p2", SushiGoCardType.FRUIT_PINEAPPLE, 2)
        controller.setCardCount("p2", SushiGoCardType.FRUIT_ORANGE, 2)

        // p3: 0 Temaki (-4), 3 Tofu (0 spoiled!), 1 Squid Nigiri (+3) -> R1 = -1
        controller.setCardCount("p3", SushiGoCardType.TOFU, 3)
        controller.setCardCount("p3", SushiGoCardType.SQUID_NIGIRI, 1)

        val r1 = controller.match.value!!
        assertEquals(14, r1.totalScore("p1"))
        assertEquals(16, r1.totalScore("p2"))
        assertEquals(-1, r1.totalScore("p3"))
        // Fruit is NOT applied in Round 1
        assertEquals(0, r1.appliedDessertBonus("p1"))
        controller.nextRound()

        // Round 2:
        // p1 adds 2 Pineapple + 2 Orange (total fruit = 2/2/2 -> +3 at end!)
        controller.setCardCount("p1", SushiGoCardType.FRUIT_PINEAPPLE, 2)
        controller.setCardCount("p1", SushiGoCardType.FRUIT_ORANGE, 2)
        // p2 adds 1 Egg Nigiri (+1) and 0 fruit (total fruit = 0/2/2 -> -2+1+1 = 0 at end!)
        controller.setCardCount("p2", SushiGoCardType.EGG_NIGIRI, 1)
        controller.nextRound()

        // Round 3 (final round — Fruit scoring applies live!)
        // p1: prev 14 + Fruit(2/2/2 = +3) = 17, total fruit icons = 6 (3 cards)
        // p2: prev 17 + Fruit(0/2/2 = 0) = 17, total fruit icons = 4 (2 cards)
        // p3: prev -1 + Fruit(0/0/0 = -6) = -7, total fruit icons = 0
        val r3 = controller.match.value!!
        assertEquals(3, r3.appliedDessertBonus("p1"))
        assertEquals(0, r3.appliedDessertBonus("p2"))
        assertEquals(-6, r3.appliedDessertBonus("p3"))
        assertEquals(17, r3.totalScore("p1"))
        assertEquals(17, r3.totalScore("p2"))
        assertEquals(-7, r3.totalScore("p3"))

        controller.nextRound()
        val finished = controller.match.value!!
        assertTrue(finished.isFinished)
        // Tied at 17-17 -> p1 wins via Fruit dessert tiebreaker (6 icons / 3 cards vs 4 icons / 2 cards)!
        assertTrue(finished.wonByDessertTiebreaker())
        assertFalse(finished.wonByPuddingTiebreaker())
        assertEquals(listOf("p1"), finished.winners().map { it.id })
        assertEquals(3, finished.totalDessertCardCount("p1"))

        // Stats invariant: sum of round deltas equals finalScores for every player
        val record = controller.buildCompletedMatchRecord(completedAtEpochMs = 1_700_000_000_000L)
        assertNotNull(record)
        assertEquals("Sushi Go Party!", record!!.gameTitle)
        finished.players.forEach { p ->
            assertEquals(record.finalScores[p.id], record.rounds.sumOf { it.deltas[p.id] ?: 0 })
        }

        // Rematch preserves Party mode & chosen menu
        controller.rematch()
        val reset = controller.match.value!!
        assertEquals(SushiGoGameMode.PARTY, reset.mode)
        assertEquals(menu, reset.menu)
        assertEquals(1, reset.round)
        assertFalse(reset.isFinished)
    }

    @Test
    fun `points platter match syncs uramaki edamame tea and green tea ice cream across host and guest`() {
        val host = SushiGoController()
        val guest = SushiGoController()
        val menu = SushiGoPartyPreset.POINTS_PLATTER.toMenu()
        // Points Platter: Uramaki | Dumpling, Onigiri, Edamame | Tea, Special Order | Green Tea Ice Cream
        host.startMatch(group(4), SushiGoGameMode.PARTY, menu)

        // Apply remote actions from guest
        assertTrue(
            host.applyRemoteActionJson(
                SushiGoSyncCodec.encodeAction(
                    SushiGoRemoteAction(SushiGoActionType.SET_CARD_COUNT, "p1", SushiGoCardType.URAMAKI_1ST, 1)
                )
            )
        )
        assertTrue(
            host.applyRemoteActionJson(
                SushiGoSyncCodec.encodeAction(
                    SushiGoRemoteAction(SushiGoActionType.ADJUST_CARD, "p1", SushiGoCardType.EDAMAME, 2)
                )
            )
        )
        assertTrue(
            host.applyRemoteActionJson(
                SushiGoSyncCodec.encodeAction(
                    SushiGoRemoteAction(SushiGoActionType.ADJUST_CARD, "p2", SushiGoCardType.EDAMAME, 1)
                )
            )
        )
        assertTrue(
            host.applyRemoteActionJson(
                SushiGoSyncCodec.encodeAction(
                    SushiGoRemoteAction(SushiGoActionType.SET_CARD_COUNT, "p1", SushiGoCardType.TEA, 2)
                )
            )
        )
        assertTrue(
            host.applyRemoteActionJson(
                SushiGoSyncCodec.encodeAction(
                    SushiGoRemoteAction(SushiGoActionType.SET_CARD_COUNT, "p1", SushiGoCardType.TEA_COLOR_SET, 3)
                )
            )
        )
        assertTrue(
            host.applyRemoteActionJson(
                SushiGoSyncCodec.encodeAction(
                    SushiGoRemoteAction(SushiGoActionType.SET_CARD_COUNT, "p1", SushiGoCardType.GREEN_TEA_ICE_CREAM, 4)
                )
            )
        )

        val snapshot = host.exportSyncSnapshotJson()!!
        assertTrue(guest.applySyncSnapshotJson(snapshot))

        val synced = guest.match.value!!
        assertEquals(SushiGoGameMode.PARTY, synced.mode)
        assertEquals(menu, synced.menu)
        // p1: Uramaki 1st (+8) + Edamame (2 * 1 opp = +2) + Tea (2 * 3 = +6) = 16 (Ice Cream not scored in R1)
        assertEquals(16, synced.totalScore("p1"))
        assertEquals(1, synced.totalScore("p2"))
        assertEquals(4, synced.totalGreenTeaIceCream("p1"))

        // Advance to R3 -> 4 Green Tea Ice Cream adds +12 live!
        host.nextRound()
        host.nextRound()
        assertEquals(12, host.match.value!!.appliedDessertBonus("p1"))
        assertEquals(28, host.match.value!!.totalScore("p1"))
    }

    @Test
    fun `legacy classic snapshot without mode or menu decodes cleanly as Classic`() {
        val legacyJson = """
            {
              "groupName": "Old Table",
              "totalRounds": 3,
              "players": [
                {"id": "p1", "name": "Alex", "colorHex": 4283385573},
                {"id": "p2", "name": "Maya", "colorHex": 4278556265}
              ],
              "previousScores": {"p1": 10, "p2": 8},
              "currentEntries": {
                "p1": {"makiIcons": 3, "tempura": 2},
                "p2": {"sashimi": 3}
              },
              "round": 2,
              "isFinished": false,
              "history": []
            }
        """.trimIndent()

        val decoded = SushiGoSyncCodec.decodeMatch(legacyJson)
        assertNotNull(decoded)
        assertEquals(SushiGoGameMode.CLASSIC, decoded!!.mode)
        assertEquals(SushiGoPartyMenu.CLASSIC, decoded.menu)
        assertEquals(10 + 6 + 5, decoded.totalScore("p1"))
        assertEquals(8 + 10, decoded.totalScore("p2"))
    }
}

package com.scoredeck.games.flipseven

import com.scoredeck.core.model.Player
import com.scoredeck.core.model.PlayerGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * How a Flip 7 round score is entered: each tap toggles a card on the player's hand,
 * illegal taps are ignored, and the hand is scored in official order.
 */
class Flip7ScoreInputTest {

    private val sampleGroup = PlayerGroup(
        id = "g1",
        name = "Friday Crew",
        accentColorHex = 0xFF4F46E5,
        players = listOf(
            Player(id = "p1", name = "Alex", colorHex = 0xFF4F46E5),
            Player(id = "p2", name = "Maya", colorHex = 0xFF059669)
        )
    )

    @Test
    fun `number card taps enter and remove round points`() {
        val controller = started()

        // Entry order does not matter; the hand is stored sorted.
        controller.toggleNumberCard("p1", 12)
        controller.toggleNumberCard("p1", 1)
        controller.toggleNumberCard("p1", 4)
        assertEquals(listOf(1, 4, 12), controller.hand("p1").numberCards)
        assertEquals(17, controller.round("p1"))

        // A second tap on the same value removes it.
        controller.toggleNumberCard("p1", 4)
        assertEquals(listOf(1, 12), controller.hand("p1").numberCards)
        assertEquals(13, controller.round("p1"))

        // Tapping before a match has started does nothing.
        val idle = Flip7Controller()
        idle.toggleNumberCard("p1", 8)
        assertNull(idle.match.value)
    }

    @Test
    fun `each player enters a score without changing the other`() {
        val controller = started()

        controller.toggleNumberCard("p1", 3)
        controller.toggleNumberCard("p2", 11)
        assertEquals(3, controller.round("p1"))
        assertEquals(11, controller.round("p2"))

        controller.toggleNumberCard("p1", 3)
        assertEquals(0, controller.round("p1"))
        assertEquals(11, controller.round("p2"))
        assertEquals(listOf(11), controller.hand("p2").numberCards)
    }

    @Test
    fun `invalid card taps do not change the entered score`() {
        val controller = started()
        controller.toggleNumberCard("p1", 8)
        controller.toggleNumberCard("p1", 9)

        controller.toggleNumberCard("p1", 13)
        controller.toggleNumberCard("p1", -1)
        controller.toggleNumberCard("p1", 99)
        controller.toggleNumberCard("missing", 5)
        controller.toggleLucky13("p1")
        controller.applyUnlucky7("p1")
        controller.toggleModifierCard("p1", Flip7ModifierCard.MINUS_4)

        assertEquals(listOf(8, 9), controller.hand("p1").numberCards)
        assertTrue(controller.hand("p1").modifiers.isEmpty())
        assertFalse(controller.hand("p1").hasLucky13)
        assertEquals(17, controller.round("p1"))

        // Seven unique number cards is the cap. An eighth tap is ignored,
        // and Classic mode does not accept a Flip 7 attack target.
        listOf(0, 1, 2, 3, 4).forEach { controller.toggleNumberCard("p1", it) }
        controller.toggleNumberCard("p1", 5)
        controller.setFlip7AttackTarget("p1", "p2")

        assertEquals(listOf(0, 1, 2, 3, 4, 8, 9), controller.hand("p1").numberCards)
        assertNull(controller.hand("p1").flip7AttackTargetId)
        assertFalse(controller.match.value!!.brutalMode)
        // 0+1+2+3+4+8+9 = 27, plus the +15 Flip 7 bonus.
        assertEquals(42, controller.round("p1"))
    }

    @Test
    fun `a busted hand still holds its cards so the next tap edits them`() {
        val controller = started()
        (1..7).forEach { controller.toggleNumberCard("p1", it) }
        assertEquals(43, controller.round("p1"))

        controller.toggleBust("p1")
        assertTrue(controller.hand("p1").busted)
        assertEquals(listOf(1, 2, 3, 4, 5, 6, 7), controller.hand("p1").numberCards)
        assertEquals(0, controller.round("p1"))

        // The seven stored cards still count toward the cap, so a new value is rejected.
        controller.toggleNumberCard("p1", 8)
        assertTrue(controller.hand("p1").busted)
        assertEquals(listOf(1, 2, 3, 4, 5, 6, 7), controller.hand("p1").numberCards)
        assertEquals(0, controller.round("p1"))

        // Tapping a stored card removes that card and clears the bust.
        controller.toggleNumberCard("p1", 7)
        assertFalse(controller.hand("p1").busted)
        assertEquals(listOf(1, 2, 3, 4, 5, 6), controller.hand("p1").numberCards)
        assertEquals(21, controller.round("p1"))

        // Tapping a value that was not stored adds it and also clears a later bust.
        controller.toggleBust("p1")
        controller.toggleNumberCard("p1", 9)
        assertFalse(controller.hand("p1").busted)
        assertEquals(listOf(1, 2, 3, 4, 5, 6, 9), controller.hand("p1").numberCards)
        assertEquals(45, controller.round("p1"))
    }

    @Test
    fun `clear hand drops the entered round score`() {
        val controller = started()
        controller.toggleNumberCard("p1", 6)
        controller.toggleModifierCard("p1", Flip7ModifierCard.DOUBLE)
        controller.toggleBust("p1")
        assertEquals(0, controller.round("p1"))
        assertFalse(controller.hand("p1").isEmpty)

        controller.clearHand("p1")
        assertTrue(controller.hand("p1").isEmpty)
        assertEquals(0, controller.round("p1"))

        controller.clearHand("p1")
        assertTrue(controller.hand("p1").isEmpty)
    }

    @Test
    fun `modifier taps enter and remove points around the number sum`() {
        val controller = started()
        controller.toggleNumberCard("p1", 7)

        controller.toggleModifierCard("p1", Flip7ModifierCard.DOUBLE)
        assertEquals(14, controller.round("p1"))

        controller.toggleModifierCard("p1", Flip7ModifierCard.PLUS_10)
        assertEquals(24, controller.round("p1"))

        controller.toggleModifierCard("p1", Flip7ModifierCard.PLUS_10)
        assertEquals(14, controller.round("p1"))
        assertEquals(listOf(Flip7ModifierCard.DOUBLE), controller.hand("p1").modifiers)

        // Classic ignores a Vengeance modifier tap.
        controller.toggleModifierCard("p1", Flip7ModifierCard.HALF)
        assertFalse(controller.hand("p1").hasHalf)
        assertEquals(14, controller.round("p1"))

        // While busted, a stored modifier still toggles off and the bust clears.
        controller.toggleBust("p1")
        assertEquals(0, controller.round("p1"))
        assertTrue(Flip7ModifierCard.DOUBLE in controller.hand("p1").modifiers)
        controller.toggleModifierCard("p1", Flip7ModifierCard.DOUBLE)
        assertFalse(controller.hand("p1").busted)
        assertTrue(controller.hand("p1").modifiers.isEmpty())
        assertEquals(7, controller.round("p1"))
    }

    @Test
    fun `vengeance special cards enter lucky 13 and replace the hand with unlucky 7`() {
        val controller = started(Flip7DeckMode.VENGEANCE)

        controller.toggleNumberCard("p1", 4)
        controller.toggleLucky13("p1")
        assertTrue(controller.hand("p1").hasLucky13)
        assertEquals(2, controller.hand("p1").numberCardCount(Flip7DeckMode.VENGEANCE))
        assertEquals(17, controller.round("p1"))

        // Lucky 13 counts toward the seven-card cap.
        (1..3).forEach { controller.toggleNumberCard("p1", it) }
        controller.toggleNumberCard("p1", 5)
        controller.toggleNumberCard("p1", 6)
        assertEquals(7, controller.hand("p1").numberCardCount(Flip7DeckMode.VENGEANCE))
        controller.toggleNumberCard("p1", 8)
        assertFalse(8 in controller.hand("p1").numberCards)
        // 1+2+3+4+5+6+13 = 34, plus the +15 Flip 7 bonus.
        assertEquals(49, controller.round("p1"))

        controller.toggleLucky13("p1")
        assertFalse(controller.hand("p1").hasLucky13)
        assertEquals(21, controller.round("p1"))

        controller.toggleNumberCard("p2", 10)
        controller.toggleLucky13("p2")
        controller.toggleModifierCard("p2", Flip7ModifierCard.MINUS_4)
        controller.applyUnlucky7("p2")
        assertEquals(listOf(7), controller.hand("p2").numberCards)
        assertFalse(controller.hand("p2").hasLucky13)
        assertTrue(controller.hand("p2").modifiers.isEmpty())
        assertEquals(7, controller.round("p2"))

        // Applying Unlucky 7 again, when the hand is already only a 7, changes nothing.
        controller.applyUnlucky7("p2")
        assertEquals(listOf(7), controller.hand("p2").numberCards)
        assertEquals(7, controller.round("p2"))

        // Unlucky 7 also clears a bust.
        controller.toggleBust("p2")
        assertEquals(0, controller.round("p2"))
        controller.applyUnlucky7("p2")
        assertFalse(controller.hand("p2").busted)
        assertEquals(7, controller.round("p2"))
    }

    @Test
    fun `brutal mode enters negative points on a bust and accepts a flip 7 target`() {
        val controller = started(Flip7DeckMode.COMBINED, brutalMode = true)

        controller.toggleNumberCard("p2", 5)
        controller.toggleBust("p2")
        controller.toggleModifierCard("p2", Flip7ModifierCard.MINUS_6)
        assertTrue(controller.hand("p2").busted)
        assertEquals(-6, controller.round("p2"))

        controller.toggleModifierCard("p2", Flip7ModifierCard.MINUS_6)
        assertTrue(controller.hand("p2").busted)
        assertEquals(0, controller.round("p2"))

        // A positive modifier is not a Brutal bust hit, so it clears the bust and scores normally.
        controller.toggleModifierCard("p2", Flip7ModifierCard.PLUS_4)
        assertFalse(controller.hand("p2").busted)
        assertEquals(9, controller.round("p2"))

        (1..7).forEach { controller.toggleNumberCard("p1", it) }
        assertEquals(43, controller.round("p1"))

        controller.setFlip7AttackTarget("p1", "p1")
        controller.setFlip7AttackTarget("p1", "nobody")
        assertNull(controller.hand("p1").flip7AttackTargetId)
        assertEquals(43, controller.round("p1"))
        assertEquals(9, controller.round("p2"))

        controller.setFlip7AttackTarget("p1", "p2")
        assertEquals("p2", controller.hand("p1").flip7AttackTargetId)
        assertEquals(28, controller.round("p1"))
        assertEquals(15, controller.match.value!!.incomingFlip7Penalty("p2"))
        assertEquals(-6, controller.round("p2"))

        controller.setFlip7AttackTarget("p1", null)
        assertNull(controller.hand("p1").flip7AttackTargetId)
        assertEquals(43, controller.round("p1"))
        assertEquals(9, controller.round("p2"))

        // Dropping below seven cards rejects a new attack target.
        controller.toggleNumberCard("p1", 7)
        controller.setFlip7AttackTarget("p1", "p2")
        assertNull(controller.hand("p1").flip7AttackTargetId)
        assertEquals(9, controller.round("p2"))
    }

    @Test
    fun `two flip 7 attacks stack on the player who was targeted`() {
        val controller = started(
            deckMode = Flip7DeckMode.VENGEANCE,
            brutalMode = true,
            players = sampleGroup.players + Player(id = "p3", name = "Sam", colorHex = 0xFFB45309)
        )

        (1..7).forEach { value ->
            controller.toggleNumberCard("p1", value)
            controller.toggleNumberCard("p2", value)
        }
        controller.setFlip7AttackTarget("p1", "p3")
        controller.setFlip7AttackTarget("p2", "p3")

        assertEquals(28, controller.round("p1"))
        assertEquals(28, controller.round("p2"))
        assertEquals(30, controller.match.value!!.incomingFlip7Penalty("p3"))
        assertEquals(-30, controller.round("p3"))
    }

    @Test
    fun `entered scores show on the total and the cast board before the round is booked`() {
        val controller = started()
        controller.toggleNumberCard("p2", 12)
        controller.toggleNumberCard("p1", 3)

        assertEquals(3, controller.match.value!!.totalScore("p1"))
        assertEquals(12, controller.match.value!!.totalScore("p2"))

        val board = controller.castScoreboard.value!!
        assertEquals("Flip 7", board.gameTitle)
        assertEquals("Friday Crew", board.groupName)
        assertEquals(1, board.roundNumber)
        assertEquals(200, board.targetScore)

        val maya = board.rankedScores.first { it.player.id == "p2" }
        val alex = board.rankedScores.first { it.player.id == "p1" }
        assertEquals(12, maya.score)
        assertEquals(12, maya.roundDelta)
        assertTrue(maya.isLeader)
        assertEquals(3, alex.score)
        assertEquals(3, alex.roundDelta)
        assertFalse(alex.isLeader)
        assertEquals("p2", board.rankedScores.first().player.id)
    }

    @Test
    fun `booking a round freezes the entered scores`() {
        val controller = started()
        controller.toggleNumberCard("p1", 6)
        controller.toggleNumberCard("p2", 10)
        controller.nextRound()

        val booked = controller.match.value!!
        assertEquals(2, booked.round)
        assertEquals(6, booked.totalScore("p1"))
        assertEquals(10, booked.totalScore("p2"))
        assertEquals(0, booked.roundScore("p1"))
        assertEquals(0, booked.roundScore("p2"))
        assertEquals(6, booked.history.first().deltas["p1"])
        assertEquals(10, booked.history.first().deltas["p2"])

        controller.toggleNumberCard("p1", 2)
        assertEquals(2, controller.round("p1"))
        assertEquals(8, controller.match.value!!.totalScore("p1"))
        assertEquals(10, controller.match.value!!.totalScore("p2"))
        assertEquals(6, controller.match.value!!.history.first().deltas["p1"])
    }

    @Test
    fun `remote actions enter the same scores as local taps`() {
        val controller = started(Flip7DeckMode.VENGEANCE, brutalMode = true)

        fun send(action: Flip7RemoteAction) {
            assertTrue(controller.applyRemoteActionJson(Flip7SyncCodec.encodeAction(action)))
        }

        send(
            Flip7RemoteAction(
                type = Flip7ActionType.TOGGLE_NUMBER_CARD,
                playerId = "p1",
                cardValue = 10
            )
        )
        send(Flip7RemoteAction(type = Flip7ActionType.TOGGLE_LUCKY_13, playerId = "p1"))
        assertEquals(23, controller.round("p1"))

        send(
            Flip7RemoteAction(
                type = Flip7ActionType.TOGGLE_MODIFIER_CARD,
                playerId = "p1",
                modifier = Flip7ModifierCard.MINUS_4
            )
        )
        assertEquals(19, controller.round("p1"))

        send(Flip7RemoteAction(type = Flip7ActionType.APPLY_UNLUCKY_7, playerId = "p1"))
        assertEquals(7, controller.round("p1"))

        (1..6).forEach { value ->
            send(
                Flip7RemoteAction(
                    type = Flip7ActionType.TOGGLE_NUMBER_CARD,
                    playerId = "p1",
                    cardValue = value
                )
            )
        }
        assertEquals(43, controller.round("p1"))

        send(
            Flip7RemoteAction(
                type = Flip7ActionType.SET_FLIP7_ATTACK_TARGET,
                playerId = "p1",
                targetPlayerId = "p2"
            )
        )
        assertEquals(28, controller.round("p1"))
        assertEquals(-15, controller.round("p2"))

        send(Flip7RemoteAction(type = Flip7ActionType.TOGGLE_BUST, playerId = "p1"))
        assertEquals(0, controller.round("p1"))
        assertEquals(0, controller.round("p2"))

        send(Flip7RemoteAction(type = Flip7ActionType.CLEAR_HAND, playerId = "p1"))
        assertTrue(controller.hand("p1").isEmpty)

        assertFalse(controller.applyRemoteActionJson("not-json"))
        assertFalse(
            controller.applyRemoteActionJson(
                Flip7SyncCodec.encodeAction(Flip7RemoteAction(type = Flip7ActionType.TOGGLE_NUMBER_CARD))
            )
        )
        assertFalse(
            controller.applyRemoteActionJson(
                Flip7SyncCodec.encodeAction(
                    Flip7RemoteAction(type = Flip7ActionType.TOGGLE_NUMBER_CARD, playerId = "p1")
                )
            )
        )
        assertFalse(
            controller.applyRemoteActionJson(
                Flip7SyncCodec.encodeAction(
                    Flip7RemoteAction(type = Flip7ActionType.TOGGLE_MODIFIER_CARD, playerId = "p1")
                )
            )
        )
        assertTrue(
            controller.applyRemoteActionJson(
                Flip7SyncCodec.encodeAction(
                    Flip7RemoteAction(
                        type = Flip7ActionType.TOGGLE_NUMBER_CARD,
                        playerId = "missing",
                        cardValue = 5
                    )
                )
            )
        )
        assertEquals(0, controller.round("p1"))
        assertEquals(0, controller.round("p2"))
    }

    @Test
    fun `entered hands score in official order`() {
        data class Case(
            val label: String,
            val hand: Flip7PlayerHand,
            val deckMode: Flip7DeckMode = Flip7DeckMode.CLASSIC,
            val brutalMode: Boolean = false,
            val incomingPenalty: Int = 0,
            val expected: Int,
            val breakdown: String? = null
        )

        val cases = listOf(
            Case(
                label = "plain numbers",
                hand = handOf(4, 9),
                expected = 13
            ),
            Case(
                label = "double then flat",
                hand = handOf(8, modifiers = listOf(Flip7ModifierCard.DOUBLE, Flip7ModifierCard.PLUS_6)),
                expected = 22,
                breakdown = "8×2 +6 = 22"
            ),
            Case(
                label = "half floors",
                hand = handOf(9, modifiers = listOf(Flip7ModifierCard.HALF)),
                deckMode = Flip7DeckMode.VENGEANCE,
                expected = 4,
                breakdown = "9÷2 = 4"
            ),
            Case(
                label = "double and half cancel before flat modifiers",
                hand = handOf(
                    9,
                    modifiers = listOf(
                        Flip7ModifierCard.DOUBLE,
                        Flip7ModifierCard.HALF,
                        Flip7ModifierCard.PLUS_2,
                        Flip7ModifierCard.MINUS_4
                    )
                ),
                deckMode = Flip7DeckMode.COMBINED,
                expected = 7,
                breakdown = "9×2÷2 -2 = 7"
            ),
            Case(
                label = "flip 7 bonus is not scaled",
                hand = handOf(0, 1, 2, 3, 4, 5, 6, modifiers = listOf(Flip7ModifierCard.DOUBLE)),
                expected = 57,
                breakdown = "21×2 +15 = 57"
            ),
            Case(
                label = "six cards have no bonus",
                hand = handOf(1, 2, 3, 4, 5, 6),
                expected = 21
            ),
            Case(
                label = "classic zero still counts toward flip 7",
                hand = handOf(0, 1, 2, 3, 4, 5, 6),
                expected = 36,
                breakdown = "21 +15 = 36"
            ),
            Case(
                label = "bust ignores the stored cards",
                hand = handOf(10, busted = true),
                expected = 0
            ),
            Case(
                label = "brutal bust keeps only negative modifiers",
                hand = handOf(
                    10,
                    modifiers = listOf(Flip7ModifierCard.MINUS_8, Flip7ModifierCard.PLUS_4),
                    busted = true
                ),
                deckMode = Flip7DeckMode.COMBINED,
                brutalMode = true,
                expected = -8,
                breakdown = "0 -8 = -8"
            ),
            Case(
                label = "zero penalty",
                hand = handOf(0, 11),
                deckMode = Flip7DeckMode.VENGEANCE,
                expected = 0,
                breakdown = "0! = 0"
            ),
            Case(
                label = "brutal zero penalty keeps negatives and an incoming attack",
                hand = handOf(0, 11, modifiers = listOf(Flip7ModifierCard.MINUS_2)),
                deckMode = Flip7DeckMode.VENGEANCE,
                brutalMode = true,
                incomingPenalty = 15,
                expected = -17,
                breakdown = "0! -2 -15 = -17"
            ),
            Case(
                label = "standard mode floors a negative total at zero",
                hand = handOf(2, modifiers = listOf(Flip7ModifierCard.MINUS_10)),
                deckMode = Flip7DeckMode.VENGEANCE,
                expected = 0,
                breakdown = "2 -10 = 0"
            ),
            Case(
                label = "brutal mode keeps a negative total",
                hand = handOf(2, modifiers = listOf(Flip7ModifierCard.MINUS_10)),
                deckMode = Flip7DeckMode.VENGEANCE,
                brutalMode = true,
                expected = -8,
                breakdown = "2 -10 = -8"
            ),
            Case(
                label = "redirected flip 7 drops the bonus",
                hand = handOf(1, 2, 3, 4, 5, 6, 7, attackTargetId = "p2"),
                deckMode = Flip7DeckMode.VENGEANCE,
                brutalMode = true,
                expected = 28,
                breakdown = "28 = 28"
            ),
            Case(
                label = "incoming penalty is ignored outside brutal mode",
                hand = handOf(5),
                incomingPenalty = 15,
                expected = 5
            ),
            Case(
                label = "two incoming attacks",
                hand = handOf(4),
                deckMode = Flip7DeckMode.VENGEANCE,
                brutalMode = true,
                incomingPenalty = 30,
                expected = -26,
                breakdown = "4 -30 = -26"
            ),
            Case(
                label = "lucky 13 scores as a second 13",
                hand = handOf(13, lucky13 = true),
                deckMode = Flip7DeckMode.VENGEANCE,
                expected = 26
            ),
            Case(
                label = "classic scoring ignores a lucky 13 flag",
                hand = handOf(5, lucky13 = true),
                expected = 5
            ),
            Case(
                label = "modifier only",
                hand = handOf(modifiers = listOf(Flip7ModifierCard.PLUS_10)),
                expected = 10,
                breakdown = "+10 = 10"
            ),
            Case(
                label = "empty hand",
                hand = Flip7PlayerHand(),
                expected = 0
            )
        )

        cases.forEach { case ->
            assertEquals(
                case.label,
                case.expected,
                case.hand.calculateRoundScore(case.deckMode, case.brutalMode, case.incomingPenalty)
            )
            if (case.breakdown != null) {
                assertEquals(
                    case.label,
                    case.breakdown,
                    case.hand.breakdownText(case.deckMode, case.brutalMode, case.incomingPenalty)
                )
            }
        }
    }

    private fun started(
        deckMode: Flip7DeckMode = Flip7DeckMode.CLASSIC,
        brutalMode: Boolean = false,
        players: List<Player> = sampleGroup.players
    ): Flip7Controller {
        val controller = Flip7Controller()
        controller.startMatch(
            group = sampleGroup.copy(players = players),
            targetScore = 200,
            deckMode = deckMode,
            brutalMode = brutalMode
        )
        return controller
    }

    private fun Flip7Controller.round(playerId: String): Int = match.value!!.roundScore(playerId)

    private fun Flip7Controller.hand(playerId: String): Flip7PlayerHand = match.value!!.handOf(playerId)

    private fun handOf(
        vararg numbers: Int,
        modifiers: List<Flip7ModifierCard> = emptyList(),
        busted: Boolean = false,
        lucky13: Boolean = false,
        attackTargetId: String? = null
    ): Flip7PlayerHand = Flip7PlayerHand(
        numberCards = numbers.toList(),
        modifiers = modifiers,
        busted = busted,
        hasLucky13 = lucky13,
        flip7AttackTargetId = attackTargetId
    )
}

package com.scoredeck.games.wizard

import com.scoredeck.core.model.Player
import com.scoredeck.core.model.PlayerGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WizardControllerTest {

    private val fourPlayerGroup = PlayerGroup(
        id = "g4",
        name = "Wizard Table",
        accentColorHex = 0xFF7C3AED,
        players = listOf(
            Player(id = "p1", name = "Alex", colorHex = 0xFF4F46E5),
            Player(id = "p2", name = "Maya", colorHex = 0xFF059669),
            Player(id = "p3", name = "Liam", colorHex = 0xFFD97706),
            Player(id = "p4", name = "Nora", colorHex = 0xFFE11D48)
        )
    )

    private val threePlayerGroup = PlayerGroup(
        id = "g3",
        name = "Trio",
        accentColorHex = 0xFF4F46E5,
        players = fourPlayerGroup.players.take(3)
    )

    @Test
    fun `standard round counts match 60 card Wizard deck`() {
        assertEquals(20, WizardController.standardRoundCount(3))
        assertEquals(15, WizardController.standardRoundCount(4))
        assertEquals(12, WizardController.standardRoundCount(5))
        assertEquals(10, WizardController.standardRoundCount(6))
        assertEquals(20, WizardController.standardRoundCount(2))
        assertEquals(listOf(15, 10, 7, 5), WizardController.roundCountPresets(4))
        assertEquals(listOf(10, 7, 5), WizardController.roundCountPresets(6))
    }

    @Test
    fun `official Wizard scoring awards exact hits and penalizes misses`() {
        assertEquals(20, WizardPlayerEntry(bid = 0, tricks = 0).calculateScore())
        assertEquals(30, WizardPlayerEntry(bid = 1, tricks = 1).calculateScore())
        assertEquals(60, WizardPlayerEntry(bid = 4, tricks = 4).calculateScore())
        assertEquals(-10, WizardPlayerEntry(bid = 0, tricks = 1).calculateScore())
        assertEquals(-20, WizardPlayerEntry(bid = 3, tricks = 1).calculateScore())
        assertEquals(-30, WizardPlayerEntry(bid = 2, tricks = 5).calculateScore())
        assertNull(WizardPlayerEntry(bid = 2, tricks = null).calculateScore())
        assertNull(WizardPlayerEntry(bid = null, tricks = 2).calculateScore())
    }

    @Test
    fun `bidding tricks validation dealer rotation and previous round work cleanly`() {
        val controller = WizardController()
        controller.startMatch(fourPlayerGroup, totalRounds = 15, bidRule = WizardBidRule.STANDARD)

        val initial = controller.match.value!!
        assertEquals(1, initial.round)
        assertEquals(15, initial.totalRounds)
        assertEquals(WizardRoundPhase.BIDDING, initial.phase)
        assertEquals("p1", initial.dealerId)
        assertEquals("p2", initial.firstBidderId)
        assertFalse(initial.canProceedToTricks)

        // Out-of-range bids are ignored in round 1
        controller.setBid("p1", 2)
        assertNull(controller.match.value?.bidOf("p1"))

        // Enter all bids for Round 1 (standard mode allows total == 1)
        controller.setBid("p2", 1)
        controller.setBid("p3", 0)
        controller.setBid("p4", 0)
        controller.setBid("p1", 0)
        assertTrue(controller.match.value!!.canProceedToTricks)

        // Switching to TRICKS phase succeeds
        controller.setPhase(WizardRoundPhase.TRICKS)
        assertEquals(WizardRoundPhase.TRICKS, controller.match.value?.phase)

        // Scores stay 0 until tricks are entered
        assertEquals(0, controller.match.value?.totalScore("p2"))

        // Enter 3 of 4 tricks; soleRemainingTricksPlayer suggests p1 -> 0
        controller.setTricks("p2", 1) // bid 1, won 1 => +30
        controller.setTricks("p3", 0) // bid 0, won 0 => +20
        controller.setTricks("p4", 0) // bid 0, won 0 => +20
        assertEquals("p1" to 0, controller.match.value?.soleRemainingTricksPlayer()?.let { it.first.id to it.second })

        // Over-allocating tricks prevents committing
        controller.setTricks("p1", 1) // total tricks = 2 != 1
        assertFalse(controller.match.value!!.canCommitRound)
        controller.nextRound()
        assertEquals(1, controller.match.value?.round)

        // Correct p1 tricks to 0 (total tricks == 1) and advance
        controller.setTricks("p1", 0) // bid 0, won 0 => +20
        assertTrue(controller.match.value!!.canCommitRound)
        controller.nextRound()

        val round2 = controller.match.value!!
        assertEquals(2, round2.round)
        assertEquals(WizardRoundPhase.BIDDING, round2.phase)
        assertEquals("p2", round2.dealerId) // Dealer rotated clockwise
        assertEquals("p3", round2.firstBidderId)
        assertEquals(30, round2.totalScore("p2"))
        assertEquals(20, round2.totalScore("p1"))
        assertEquals(1, round2.history.size)

        // Previous round restores round 1 entries & scores in TRICKS phase
        controller.previousRound()
        val restored = controller.match.value!!
        assertEquals(1, restored.round)
        assertEquals(WizardRoundPhase.TRICKS, restored.phase)
        assertTrue(restored.history.isEmpty())
        assertEquals(0, restored.previousScores["p2"])
        assertEquals(1, restored.bidOf("p2"))
        assertEquals(1, restored.tricksOf("p2"))
        assertEquals(30, restored.totalScore("p2"))
    }

    @Test
    fun `hook rule forbids even dealer bids and blocks out of order even sums`() {
        val controller = WizardController()
        controller.startMatch(threePlayerGroup, totalRounds = 5, bidRule = WizardBidRule.FORBID_EVEN)

        // Round 1 (dealer = p1): p2 bids 0, p3 bids 0 => dealer p1 cannot bid 1
        controller.setBid("p2", 0)
        controller.setBid("p3", 0)
        assertEquals(1, controller.match.value?.forbiddenDealerBid())

        // Dealer attempting forbidden bid 1 is rejected
        controller.setBid("p1", 1)
        assertNull(controller.match.value?.bidOf("p1"))

        // Dealer bidding 0 is accepted (total = 0 != 1)
        controller.setBid("p1", 0)
        assertEquals(0, controller.match.value?.bidOf("p1"))
        assertTrue(controller.match.value!!.canProceedToTricks)

        // Out-of-order edit by p2 to 1 creates an even sum (0 + 1 + 0 = 1) -> flagged as violation
        controller.setBid("p2", 1)
        assertTrue(controller.match.value!!.hasEvenBidViolation)
        assertFalse(controller.match.value!!.canProceedToTricks)

        // Phase transition to TRICKS is blocked while violated
        controller.setPhase(WizardRoundPhase.TRICKS)
        assertEquals(WizardRoundPhase.BIDDING, controller.match.value?.phase)
    }

    @Test
    fun `forbid even after round 1 allows even bids in round 1 but restricts round 2`() {
        val controller = WizardController()
        controller.startMatch(
            threePlayerGroup,
            totalRounds = 5,
            bidRule = WizardBidRule.FORBID_EVEN_AFTER_ROUND_1
        )

        // Round 1: even total is allowed
        controller.setBid("p2", 1)
        controller.setBid("p3", 0)
        assertNull(controller.match.value?.forbiddenDealerBid())
        controller.setBid("p1", 0) // sum = 1 == round 1
        assertFalse(controller.match.value!!.hasEvenBidViolation)
        assertTrue(controller.match.value!!.canProceedToTricks)

        controller.setPhase(WizardRoundPhase.TRICKS)
        controller.setTricks("p1", 0)
        controller.setTricks("p2", 1)
        controller.setTricks("p3", 0)
        controller.nextRound()

        // Round 2 (dealer = p2): p3 bids 1, p1 bids 0 => dealer p2 cannot bid 1
        assertEquals(2, controller.match.value?.round)
        assertEquals("p2", controller.match.value?.dealerId)
        controller.setBid("p3", 1)
        controller.setBid("p1", 0)
        assertEquals(1, controller.match.value?.forbiddenDealerBid())
        controller.setBid("p2", 1)
        assertNull(controller.match.value?.bidOf("p2"))
    }

    @Test
    fun `completing final round finishes match supports ties and allows stepping back`() {
        val controller = WizardController()
        controller.startMatch(threePlayerGroup, totalRounds = 2, bidRule = WizardBidRule.STANDARD)

        // Round 1: p1 hits 1/1 (+30), p2 hits 0/0 (+20), p3 misses 1/0 (-10)
        controller.setBid("p1", 1)
        controller.setBid("p2", 0)
        controller.setBid("p3", 1)
        controller.setPhase(WizardRoundPhase.TRICKS)
        controller.setTricks("p1", 1)
        controller.setTricks("p2", 0)
        controller.setTricks("p3", 0)
        controller.nextRound()

        // Round 2 (final): p1 hits 0/0 (+20 => 50), p2 hits 1/1 (+30 => 50), p3 hits 1/1 (+30 => 20)
        assertTrue(controller.match.value!!.isFinalRound)
        controller.setBid("p1", 0)
        controller.setBid("p2", 1)
        controller.setBid("p3", 1)
        controller.setPhase(WizardRoundPhase.TRICKS)
        controller.setTricks("p1", 0)
        controller.setTricks("p2", 1)
        controller.setTricks("p3", 1)
        controller.nextRound()

        val finished = controller.match.value!!
        assertTrue(finished.isFinished)
        assertEquals(2, finished.history.size)
        assertEquals(listOf("p1", "p2"), finished.winners().map { it.id })
        assertEquals(50, finished.totalScore("p1"))
        assertEquals(50, finished.totalScore("p2"))
        assertEquals(20, finished.totalScore("p3"))

        // Stepping back from finished state restores Round 2 for edits
        controller.previousRound()
        val reopened = controller.match.value!!
        assertFalse(reopened.isFinished)
        assertEquals(2, reopened.round)
        assertEquals(WizardRoundPhase.TRICKS, reopened.phase)
        assertEquals(50, reopened.totalScore("p1"))
    }

    @Test
    fun `sync snapshot and remote guest actions round-trip across controllers`() {
        val host = WizardController()
        val guest = WizardController()

        host.startMatch(threePlayerGroup, totalRounds = 10, bidRule = WizardBidRule.FORBID_EVEN)
        host.setBid("p2", 1)
        host.setBid("p3", 1)

        val snapshot = host.exportSyncSnapshotJson()
        assertNotNull(snapshot)
        assertTrue(guest.applySyncSnapshotJson(snapshot!!))
        assertEquals(10, guest.match.value?.totalRounds)
        assertEquals(WizardBidRule.FORBID_EVEN, guest.match.value?.bidRule)
        assertEquals(1, guest.match.value?.bidOf("p2"))

        // Guest enters dealer bid and switches to TRICKS collaboratively
        assertTrue(
            host.applyRemoteActionJson(
                WizardSyncCodec.encodeAction(
                    WizardRemoteAction(type = WizardActionType.SET_BID, playerId = "p1", value = 0)
                )
            )
        )
        assertTrue(
            host.applyRemoteActionJson(
                WizardSyncCodec.encodeAction(
                    WizardRemoteAction(type = WizardActionType.SET_PHASE, phase = WizardRoundPhase.TRICKS)
                )
            )
        )
        assertEquals(WizardRoundPhase.TRICKS, host.match.value?.phase)

        // Guest enters tricks and commits Round 1
        assertTrue(
            host.applyRemoteActionJson(
                WizardSyncCodec.encodeAction(
                    WizardRemoteAction(type = WizardActionType.SET_TRICKS, playerId = "p1", value = 0)
                )
            )
        )
        assertTrue(
            host.applyRemoteActionJson(
                WizardSyncCodec.encodeAction(
                    WizardRemoteAction(type = WizardActionType.SET_TRICKS, playerId = "p2", value = 1)
                )
            )
        )
        assertTrue(
            host.applyRemoteActionJson(
                WizardSyncCodec.encodeAction(
                    WizardRemoteAction(type = WizardActionType.SET_TRICKS, playerId = "p3", value = 0)
                )
            )
        )
        assertTrue(
            host.applyRemoteActionJson(
                WizardSyncCodec.encodeAction(WizardRemoteAction(type = WizardActionType.NEXT_ROUND))
            )
        )

        assertTrue(guest.applySyncSnapshotJson(host.exportSyncSnapshotJson()!!))
        assertEquals(2, guest.match.value?.round)
        assertEquals(20, guest.match.value?.totalScore("p1"))
        assertEquals(30, guest.match.value?.totalScore("p2"))
        assertEquals(-10, guest.match.value?.totalScore("p3"))
    }

    @Test
    fun `match record exports rounds winners and wizard specific highlights`() {
        val controller = WizardController()
        controller.startMatch(threePlayerGroup, totalRounds = 3, bidRule = WizardBidRule.STANDARD)

        // Fresh match has no completed record yet, but live snapshot is available
        assertNull(controller.buildCompletedMatchRecord(completedAtEpochMs = 1000L))
        assertNotNull(controller.buildLiveMatchSnapshot())

        // Round 1: p1 hits 0/0 (+20), p2 hits 1/1 (+30), p3 misses 1/0 (-10)
        controller.setBid("p1", 0); controller.setBid("p2", 1); controller.setBid("p3", 1)
        controller.setPhase(WizardRoundPhase.TRICKS)
        controller.setTricks("p1", 0); controller.setTricks("p2", 1); controller.setTricks("p3", 0)
        controller.nextRound()

        // Round 2: p1 hits 0/0 (+20), p2 hits 2/2 (+40), p3 misses 1/0 (-10)
        controller.setBid("p1", 0); controller.setBid("p2", 2); controller.setBid("p3", 1)
        controller.setPhase(WizardRoundPhase.TRICKS)
        controller.setTricks("p1", 0); controller.setTricks("p2", 2); controller.setTricks("p3", 0)
        controller.nextRound()

        // Round 3: p1 hits 0/0 (+20 => 60), p2 hits 3/3 (+50 => 120), p3 misses 2/0 (-20 => -40)
        controller.setBid("p1", 0); controller.setBid("p2", 3); controller.setBid("p3", 2)
        controller.setPhase(WizardRoundPhase.TRICKS)
        controller.setTricks("p1", 0); controller.setTricks("p2", 3); controller.setTricks("p3", 0)
        controller.nextRound()

        val record = controller.buildCompletedMatchRecord(completedAtEpochMs = 5000L)
        assertNotNull(record)
        record!!
        assertEquals("wizard", record.gameId)
        assertEquals(3, record.rounds.size)
        assertEquals(listOf("p2"), record.winnerIds)
        assertEquals(60, record.finalScores["p1"])
        assertEquals(120, record.finalScores["p2"])
        assertEquals(-40, record.finalScores["p3"])

        val highlightIds = record.extraHighlights.map { it.id }.toSet()
        assertTrue("wizard_oracle" in highlightIds)
        assertTrue("wizard_crystal_ball" in highlightIds)
        assertTrue("wizard_boldest_call" in highlightIds)
        assertTrue("wizard_zero_hero" in highlightIds)
        assertTrue("wizard_most_misses" in highlightIds)
    }

    @Test
    fun `a partial bid is in progress and cannot skip the round`() {
        val controller = WizardController()
        controller.startMatch(threePlayerGroup, totalRounds = 5, bidRule = WizardBidRule.STANDARD)
        assertFalse(controller.match.value!!.hasInProgressEntries)
        assertFalse(controller.match.value!!.canCommitRound)

        controller.setBid("p1", 1)
        val bidding = controller.match.value!!
        assertTrue(bidding.hasInProgressEntries)
        assertFalse(bidding.canCommitRound)

        controller.nextRound()
        assertEquals(1, controller.match.value!!.round)
        assertEquals(1, controller.match.value!!.bidOf("p1"))
    }

    @Test
    fun `plugin descriptor exposes tracked BuildConfig version`() {
        val semVer = Regex("""^\d+\.\d+\.\d+(?:-[0-9A-Za-z.-]+)?$""")
        assertEquals(BuildConfig.TRACKER_VERSION, WizardPlugin.descriptor.version)
        assertTrue(semVer.matches(WizardPlugin.descriptor.version))
    }

    @Test
    fun `bidding phase always uses full number grid and tricks phase uses stepper with dropdown`() {
        assertEquals(WizardInputLayout.NUMBER_GRID, wizardInputLayoutFor(WizardRoundPhase.BIDDING))
        assertEquals(WizardInputLayout.STEPPER_WITH_GRID, wizardInputLayoutFor(WizardRoundPhase.TRICKS))

        // Low-round tricks stepper (Round 1, maxTricks = 1) respects 0..1 bounds relative to bid
        assertNull(wizardStepperNextDown(value = null, forbiddenValue = null, targetBid = 0, isTricksPhase = true, maxValue = 1))
        assertEquals(1, wizardStepperNextUp(round = 1, value = null, forbiddenValue = null, targetBid = 0, isTricksPhase = true))
        assertEquals(0, wizardStepperNextDown(value = null, forbiddenValue = null, targetBid = 1, isTricksPhase = true, maxValue = 1))
        assertNull(wizardStepperNextUp(round = 1, value = null, forbiddenValue = null, targetBid = 1, isTricksPhase = true))

        // Extended mode bombed tricks (maxTricks = 0, targetBid = 2) clamps step-down to 0
        assertEquals(0, wizardStepperNextDown(value = null, forbiddenValue = null, targetBid = 2, isTricksPhase = true, maxValue = 0))
        assertNull(wizardStepperNextUp(round = 0, value = null, forbiddenValue = null, targetBid = 2, isTricksPhase = true))
    }

    @Test
    fun `higher round tricks stepper starts at zero offset and steps relative to called bid`() {
        // Unconfirmed tricks pill starts at "0" relative to called bid (4)
        assertEquals("0", wizardStepperPillText(value = null, forbiddenValue = null, targetBid = 4, isTricksPhase = true))
        assertEquals(5, wizardStepperNextUp(round = 10, value = null, forbiddenValue = null, targetBid = 4, isTricksPhase = true))
        assertEquals(3, wizardStepperNextDown(value = null, forbiddenValue = null, targetBid = 4, isTricksPhase = true))

        // Locking in exact called bid displays "+0", over displays "+N", under displays "-N"
        assertEquals("+0", wizardStepperPillText(value = 4, forbiddenValue = null, targetBid = 4, isTricksPhase = true))
        assertEquals("+1", wizardStepperPillText(value = 5, forbiddenValue = null, targetBid = 4, isTricksPhase = true))
        assertEquals("-1", wizardStepperPillText(value = 3, forbiddenValue = null, targetBid = 4, isTricksPhase = true))
        assertEquals("-4", wizardStepperPillText(value = 0, forbiddenValue = null, targetBid = 4, isTricksPhase = true))

        // Stepping back from +1 returns to exact bid (4); clamping at 0 and round bounds works
        assertEquals(4, wizardStepperNextDown(value = 5, forbiddenValue = null, targetBid = 4, isTricksPhase = true))
        assertEquals(4, wizardStepperNextUp(round = 10, value = 3, forbiddenValue = null, targetBid = 4, isTricksPhase = true))
        assertNull(wizardStepperNextDown(value = null, forbiddenValue = null, targetBid = 0, isTricksPhase = true))
        assertEquals(1, wizardStepperNextUp(round = 10, value = null, forbiddenValue = null, targetBid = 0, isTricksPhase = true))
        assertNull(wizardStepperNextUp(round = 10, value = null, forbiddenValue = null, targetBid = 10, isTricksPhase = true))
        assertEquals(9, wizardStepperNextDown(value = null, forbiddenValue = null, targetBid = 10, isTricksPhase = true))
    }

    @Test
    fun `higher round bidding stepper starts at zero and respects forbidden dealer bid`() {
        assertEquals("0", wizardStepperPillText(value = null, forbiddenValue = null, targetBid = null, isTricksPhase = false))
        assertEquals("—", wizardStepperPillText(value = null, forbiddenValue = 0, targetBid = null, isTricksPhase = false))
        assertEquals("0", wizardStepperPillText(value = 0, forbiddenValue = null, targetBid = null, isTricksPhase = false))
        assertEquals("5", wizardStepperPillText(value = 5, forbiddenValue = null, targetBid = null, isTricksPhase = false))

        assertEquals(1, wizardStepperNextUp(round = 10, value = null, forbiddenValue = null, targetBid = null, isTricksPhase = false))
        assertNull(wizardStepperNextDown(value = null, forbiddenValue = null, targetBid = null, isTricksPhase = false))
        assertEquals(2, wizardStepperNextUp(round = 10, value = null, forbiddenValue = 1, targetBid = null, isTricksPhase = false))
        assertEquals(0, wizardStepperNextDown(value = 2, forbiddenValue = 1, targetBid = null, isTricksPhase = false))
        assertNull(wizardStepperNextDown(value = 1, forbiddenValue = 0, targetBid = null, isTricksPhase = false))
    }

    @Test
    fun `custom max rounds can exceed 60 card deck limit and clamp to valid bounds`() {
        assertEquals(22, WizardController.extendedRoundCount(3))
        assertEquals(16, WizardController.extendedRoundCount(4))
        assertEquals(13, WizardController.extendedRoundCount(5))
        assertEquals(11, WizardController.extendedRoundCount(6))
        assertEquals(8, WizardController.extremeRoundCount(4))
        assertEquals(listOf(16, 15, 10, 7, 5), WizardController.roundCountPresets(4, WizardGameMode.EXTENDED))
        assertEquals(listOf(8, 4, 12, 10), WizardController.roundCountPresets(4, WizardGameMode.EXTREME))

        val controller = WizardController()
        // 4 players normally cap at 15 rounds in 60-card deck, but custom allows 25
        controller.startMatch(fourPlayerGroup, totalRounds = 25, mode = WizardGameMode.STANDARD)
        assertEquals(25, controller.match.value?.totalRounds)

        // Clamps to MIN_ROUNDS..MAX_CUSTOM_ROUNDS
        controller.startMatch(fourPlayerGroup, totalRounds = 0, mode = WizardGameMode.EXTENDED)
        assertEquals(WizardController.MIN_ROUNDS, controller.match.value?.totalRounds)

        controller.startMatch(fourPlayerGroup, totalRounds = 99, mode = WizardGameMode.EXTREME)
        assertEquals(WizardController.MAX_CUSTOM_ROUNDS, controller.match.value?.totalRounds)
    }

    @Test
    fun `extended mode tracks bomb destroyed tricks and cloud bid adjustments without violating hook rule`() {
        val controller = WizardController()
        controller.startMatch(
            threePlayerGroup,
            totalRounds = 10,
            bidRule = WizardBidRule.FORBID_EVEN,
            mode = WizardGameMode.EXTENDED
        )

        // Round 1: play through cleanly to reach Round 2 (2 tricks)
        controller.setBid("p2", 0)
        controller.setBid("p3", 0)
        controller.setBid("p1", 0) // sum 0 != 1
        controller.setPhase(WizardRoundPhase.TRICKS)
        controller.setBombedTricks(1) // Bomb destroys the only trick in Round 1 -> 0 tricks to distribute
        assertEquals(0, controller.match.value?.effectiveRoundTricks)
        controller.setTricks("p1", 0)
        controller.setTricks("p2", 0)
        controller.setTricks("p3", 0)
        assertTrue(controller.match.value!!.canCommitRound)
        controller.nextRound()

        // Round 2 (dealer = p2): bids p3=1, p1=0, p2=0 -> sum 1 != 2 (Hook Rule satisfied)
        assertEquals(2, controller.match.value?.round)
        assertEquals(0, controller.match.value?.bombedTricks)
        controller.setBid("p3", 1)
        controller.setBid("p1", 0)
        controller.setBid("p2", 0)
        controller.setPhase(WizardRoundPhase.TRICKS)

        // Cloud card: p1 adjusts bid by +1 (effective bid becomes 1; total effective bids == 2)
        // Must NOT trigger Hook Rule violation because initial bids were valid
        assertFalse(controller.match.value!!.canAdjustCloud("p1", -1)) // cannot go below 0
        assertTrue(controller.match.value!!.canAdjustCloud("p1", +1))
        controller.adjustCloudBid("p1", +1)
        assertEquals(1, controller.match.value?.effectiveBidOf("p1"))
        assertFalse(controller.match.value!!.hasEvenBidViolation)

        // Bomb destroys 1 of the 2 tricks -> only 1 trick remains to be won
        controller.setBombedTricks(1)
        assertEquals(1, controller.match.value?.effectiveRoundTricks)
        // Entering 2 tricks for a single player is now out of range (max = 1)
        controller.setTricks("p1", 2)
        assertNull(controller.match.value?.tricksOf("p1"))

        controller.setTricks("p1", 1) // effectiveBid=1, tricks=1 -> exact hit (+30)
        controller.setTricks("p2", 0) // effectiveBid=0, tricks=0 -> exact hit (+20)
        // Auto-fill detects sole remaining player p3 -> 0 tricks
        assertEquals("p3" to 0, controller.match.value?.soleRemainingTricksPlayer()?.let { it.first.id to it.second })
        controller.setTricks("p3", 0) // bid=1, tricks=0 -> miss (-10)

        assertTrue(controller.match.value!!.canCommitRound)
        assertEquals(30, controller.match.value?.roundScore("p1"))
        assertEquals(20, controller.match.value?.roundScore("p2"))
        assertEquals(-10, controller.match.value?.roundScore("p3"))
        controller.nextRound()

        // Stepping back restores bombedTricks and cloudAdjustment
        controller.previousRound()
        val restored = controller.match.value!!
        assertEquals(2, restored.round)
        assertEquals(1, restored.bombedTricks)
        assertEquals(1, restored.cloudAdjustmentOf("p1"))
        assertEquals(1, restored.effectiveBidOf("p1"))
    }

    @Test
    fun `extreme mode tracks seals black magician lowest score wins and exports stats`() {
        val controller = WizardController()
        controller.startMatch(
            threePlayerGroup,
            totalRounds = 2,
            mode = WizardGameMode.EXTREME
        )

        val r1 = controller.match.value!!
        assertTrue(r1.isExtremeMode)
        assertTrue(r1.lowestScoreWins)
        assertTrue(r1.canCommitRound)

        // Round 1: p1 becomes Black Magician; p2 gets 1 colored (2) + 2 black (6) = 8; p3 gets 1 white (4) + 2 black (6) = 10
        // Total other black seals = 4 -> Black Magician p1 gets max(0, 4 - 4) = 0 penalty!
        controller.toggleBlackMagician("p1")
        controller.setExtremeSeals("p2", coloredSeals = 1, blackSeals = 2, whiteSeals = 0)
        controller.setExtremeSeals("p3", coloredSeals = 0, blackSeals = 2, whiteSeals = 1)

        assertEquals(0, controller.match.value?.roundScore("p1"))
        assertEquals(8, controller.match.value?.roundScore("p2"))
        assertEquals(10, controller.match.value?.roundScore("p3"))
        assertEquals(setOf("p1"), controller.match.value?.leaderIds())
        assertEquals(1, controller.match.value?.rankOf("p1"))
        assertEquals(2, controller.match.value?.rankOf("p2"))
        assertEquals(3, controller.match.value?.rankOf("p3"))

        // Assigning Black Magician to p2 clears it from p1 and zeroes p2's seals
        controller.toggleBlackMagician("p2")
        assertFalse(controller.match.value!!.entryOf("p1").isBlackMagician)
        assertTrue(controller.match.value!!.entryOf("p2").isBlackMagician)
        assertEquals(0, controller.match.value!!.entryOf("p2").totalExtremeSeals)
        // Other black seals now = 2 (from p3) -> p2 penalty = 4 - 2 = 2
        assertEquals(2, controller.match.value?.roundScore("p2"))

        // Switch back to p1 as Black Magician and restore p2 seals, then commit Round 1
        controller.toggleBlackMagician("p1")
        controller.setExtremeSeals("p2", coloredSeals = 1, blackSeals = 2, whiteSeals = 0)
        controller.nextRound()

        // Round 2 (final): p1 clean (0), p2 clean (0), p3 1 colored (2)
        assertEquals(2, controller.match.value?.round)
        controller.setExtremeSeals("p3", coloredSeals = 1, blackSeals = 0, whiteSeals = 0)
        controller.nextRound()

        val finished = controller.match.value!!
        assertTrue(finished.isFinished)
        assertEquals(0, finished.totalScore("p1"))
        assertEquals(8, finished.totalScore("p2"))
        assertEquals(12, finished.totalScore("p3"))
        assertEquals(listOf("p1"), finished.winners().map { it.id })
        assertEquals(listOf("p1", "p2", "p3"), finished.rankedPlayers().map { it.id })

        val record = controller.buildCompletedMatchRecord(completedAtEpochMs = 9000L)
        assertNotNull(record)
        record!!
        assertTrue(record.lowestScoreWins)
        assertEquals(listOf("p1"), record.winnerIds)
        val highlightIds = record.extraHighlights.map { it.id }.toSet()
        assertTrue("wizard_extreme_spotless" in highlightIds)
        assertTrue("wizard_extreme_shadow_master" in highlightIds)
    }

    @Test
    fun `sync remote actions work for extended and extreme modes`() {
        val hostExt = WizardController()
        val guestExt = WizardController()
        hostExt.startMatch(threePlayerGroup, totalRounds = 18, mode = WizardGameMode.EXTENDED)
        hostExt.setBid("p1", 1)
        hostExt.setBid("p2", 0)
        hostExt.setBid("p3", 0)
        hostExt.setPhase(WizardRoundPhase.TRICKS)

        assertTrue(
            hostExt.applyRemoteActionJson(
                WizardSyncCodec.encodeAction(
                    WizardRemoteAction(type = WizardActionType.SET_BOMBED_TRICKS, value = 1)
                )
            )
        )
        assertTrue(
            hostExt.applyRemoteActionJson(
                WizardSyncCodec.encodeAction(
                    WizardRemoteAction(type = WizardActionType.SET_CLOUD_ADJUSTMENT, playerId = "p1", value = -1)
                )
            )
        )
        assertTrue(guestExt.applySyncSnapshotJson(hostExt.exportSyncSnapshotJson()!!))
        assertEquals(WizardGameMode.EXTENDED, guestExt.match.value?.mode)
        assertEquals(18, guestExt.match.value?.totalRounds)
        assertEquals(1, guestExt.match.value?.bombedTricks)
        assertEquals(-1, guestExt.match.value?.cloudAdjustmentOf("p1"))
        assertEquals(0, guestExt.match.value?.effectiveBidOf("p1"))

        val hostExtreme = WizardController()
        val guestExtreme = WizardController()
        hostExtreme.startMatch(threePlayerGroup, totalRounds = 6, mode = WizardGameMode.EXTREME)
        assertTrue(
            hostExtreme.applyRemoteActionJson(
                WizardSyncCodec.encodeAction(
                    WizardRemoteAction(type = WizardActionType.TOGGLE_BLACK_MAGICIAN, playerId = "p1")
                )
            )
        )
        assertTrue(
            hostExtreme.applyRemoteActionJson(
                WizardSyncCodec.encodeAction(
                    WizardRemoteAction(
                        type = WizardActionType.SET_EXTREME_SEALS,
                        playerId = "p2",
                        coloredSeals = 1,
                        blackSeals = 1,
                        whiteSeals = 1
                    )
                )
            )
        )
        assertTrue(guestExtreme.applySyncSnapshotJson(hostExtreme.exportSyncSnapshotJson()!!))
        assertEquals(WizardGameMode.EXTREME, guestExtreme.match.value?.mode)
        assertEquals(3, guestExtreme.match.value?.roundScore("p1")) // 4 - 1 black seal
        assertEquals(9, guestExtreme.match.value?.roundScore("p2")) // 2 + 3 + 4
    }
}

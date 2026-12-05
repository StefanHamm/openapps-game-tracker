package com.scoredeck.cast

import com.google.android.gms.cast.CastMediaControlIntent
import com.scoredeck.core.model.CastPlayerScore
import com.scoredeck.core.model.CastScoreboardState
import com.scoredeck.core.model.Player
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CastProtocolTest {

    @Test
    fun resolveCastReceiverAppId_usesDefaultWhenUnconfiguredAndCustomWhenSet() {
        assertFalse(ScoreDeckCastOptionsProvider.isCustomReceiverConfigured(""))
        assertFalse(ScoreDeckCastOptionsProvider.isCustomReceiverConfigured("   "))
        assertEquals(
            CastMediaControlIntent.DEFAULT_MEDIA_RECEIVER_APPLICATION_ID,
            ScoreDeckCastOptionsProvider.resolveCastReceiverAppId("")
        )

        assertTrue(ScoreDeckCastOptionsProvider.isCustomReceiverConfigured(" 3AAB2A72 "))
        assertEquals(
            "3AAB2A72",
            ScoreDeckCastOptionsProvider.resolveCastReceiverAppId(" 3AAB2A72 ")
        )
    }

    @Test
    fun buildCastSnapshotPayload_forActiveScoreboard_computesRanksProgressAndDeltas() {
        val state = CastScoreboardState(
            gameTitle = "Flip 7",
            groupName = "Friday Night",
            roundNumber = 3,
            targetScore = 200,
            rankedScores = listOf(
                CastPlayerScore(
                    player = Player(id = "p1", name = "Alex", colorHex = 0xFF0EA5E9L),
                    score = 150,
                    roundDelta = 35,
                    isLeader = true
                ),
                CastPlayerScore(
                    player = Player(id = "p2", name = "Sam", colorHex = 0xFF10B981L),
                    score = 90,
                    roundDelta = -10,
                    isLeader = false
                )
            )
        )

        val payload = buildCastSnapshotPayload(
            scoreboard = state,
            waitingTitle = "Flip 7",
            languageTag = "en-US",
            layoutDirection = CastLayoutDirection.LTR,
            roundLabel = "Round 3",
            targetLabel = "Target 200",
            leaderLabel = "Leading",
            waitingText = "Waiting for game…"
        )

        assertEquals(CastSnapshotPayload.MODE_SCOREBOARD, payload.mode)
        assertEquals("Flip 7", payload.game?.gameTitle)
        assertEquals("Friday Night", payload.game?.groupName)
        assertEquals(listOf("p1", "p2"), payload.game?.orderedPlayerIds)
        assertEquals(listOf("p1"), payload.game?.leaderPlayerIds)
        assertEquals(2, payload.players.size)
        assertEquals(1, payload.players[0].rank)
        assertEquals("#0EA5E9", payload.players[0].avatarColorHex)
        assertEquals("+35", payload.players[0].roundDeltaText)
        assertEquals(0.75f, payload.players[0].progressFraction!!, 0.001f)
        assertEquals(2, payload.players[1].rank)
        assertEquals("#10B981", payload.players[1].avatarColorHex)
        assertEquals("-10", payload.players[1].roundDeltaText)
        assertEquals(0.45f, payload.players[1].progressFraction!!, 0.001f)
    }

    @Test
    fun buildCastSnapshotPayload_whenNoMatch_producesWaitingSnapshot() {
        val payload = buildCastSnapshotPayload(
            scoreboard = null,
            waitingTitle = "ScoreDeck",
            languageTag = "ar",
            layoutDirection = CastLayoutDirection.RTL,
            roundLabel = "",
            targetLabel = null,
            leaderLabel = "Leading",
            waitingText = "Waiting…"
        )

        assertEquals(CastSnapshotPayload.MODE_WAITING, payload.mode)
        assertNull(payload.game)
        assertTrue(payload.players.isEmpty())
        assertEquals(CastLayoutDirection.RTL, payload.presentation.layoutDirection)
        assertEquals("ScoreDeck", payload.presentation.waitingTitle)
    }

    @Test
    fun encodeAndValidateSnapshot_acceptsValidAndRejectsInvalidMessages() {
        val payload = buildCastSnapshotPayload(
            scoreboard = null,
            waitingTitle = "ScoreDeck",
            languageTag = "en",
            layoutDirection = CastLayoutDirection.LTR,
            roundLabel = "",
            targetLabel = null,
            leaderLabel = "Leading",
            waitingText = "Waiting…"
        )
        val valid = CastSnapshotMessage(
            messageId = "sess-1:1",
            gameSessionId = "sess-1",
            revision = 1L,
            payload = payload
        )
        assertTrue(CastProtocolCodec.validateSnapshot(valid).isEmpty())

        val encoded = CastProtocolCodec.encodeSnapshot(valid)
        assertTrue(encoded.contains("\"messageType\":\"snapshot\""))
        assertTrue(encoded.contains("\"gameSessionId\":\"sess-1\""))
        assertTrue(encoded.contains("\"mode\":\"waiting\""))

        val invalid = valid.copy(revision = 0L, messageId = "")
        val errors = CastProtocolCodec.validateSnapshot(invalid)
        assertTrue("revision" in errors)
        assertTrue("messageId" in errors)
    }

    @Test
    fun decodeReceiverMessage_parsesReadySnapshotRequestDiagnosticAndIgnoresMalformed() {
        val ready = CastProtocolCodec.decodeReceiverMessage(
            """
            {
              "protocolVersion": 1,
              "messageType": "ready",
              "messageId": "rx-1:1",
              "receiverInstanceId": "rx-1",
              "receiverBuildId": "scoredeck-receiver-1",
              "supportedProtocol": { "min": 1, "max": 1 },
              "capabilities": ["scoreboard-v1"]
            }
            """.trimIndent()
        ) as? CastReadyMessage
        assertNotNull(ready)
        assertEquals("rx-1", ready!!.receiverInstanceId)
        assertEquals("scoredeck-receiver-1", ready.receiverBuildId)
        assertEquals(listOf("scoreboard-v1"), ready.capabilities)

        val request = CastProtocolCodec.decodeReceiverMessage(
            """
            {
              "protocolVersion": 1,
              "messageType": "snapshot-request",
              "messageId": "rx-1:2",
              "receiverInstanceId": "rx-1",
              "reason": "RECONNECT",
              "lastAppliedGameSessionId": "sess-1",
              "lastAppliedRevision": 4
            }
            """.trimIndent()
        ) as? CastSnapshotRequestMessage
        assertNotNull(request)
        assertEquals(CastSnapshotRequestReason.RECONNECT, request!!.reason)
        assertEquals(4L, request.lastAppliedRevision)

        val diagnostic = CastProtocolCodec.decodeReceiverMessage(
            """
            {
              "protocolVersion": 1,
              "messageType": "diagnostic",
              "messageId": "rx-1:3",
              "severity": "WARNING",
              "code": "UNSUPPORTED_MESSAGE",
              "details": "Unexpected type"
            }
            """.trimIndent()
        ) as? CastDiagnosticMessage
        assertNotNull(diagnostic)
        assertEquals(CastDiagnosticSeverity.WARNING, diagnostic!!.severity)
        assertEquals("UNSUPPORTED_MESSAGE", diagnostic.code)

        assertNull(CastProtocolCodec.decodeReceiverMessage("not-json"))
        assertNull(CastProtocolCodec.decodeReceiverMessage("""{"messageType":"unknown"}"""))
    }

    @Test
    fun deduplicateCastRoutes_stripsCastNearbyPrefixAndKeepsFirstRoute() {
        data class FakeRoute(val id: String, val deviceId: String?)

        val routes = listOf(
            FakeRoute("r1", "chromecast-living-room"),
            FakeRoute("r2", "__cast_nearby__chromecast-living-room"),
            FakeRoute("r3", "chromecast-bedroom"),
            FakeRoute("r4", null)
        )

        val deduped = deduplicateCastRoutes(routes) { it.deviceId }
        assertEquals(listOf("r1", "r3", "r4"), deduped.map { it.id })
        assertEquals("abc", normalizeCastDeviceId("__cast_nearby__abc"))
        assertNull(normalizeCastDeviceId("   "))
    }
}

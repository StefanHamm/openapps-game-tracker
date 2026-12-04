package com.scoredeck.sync

import com.scoredeck.sync.protocol.HostAdvertisement
import com.scoredeck.sync.protocol.SyncMessageType
import com.scoredeck.sync.protocol.SyncWireCodec
import com.scoredeck.sync.protocol.SyncWireMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncWireProtocolTest {

    @Test
    fun `advertisement round trip preserves game id and permissions`() {
        val encoded = SyncWireCodec.encodeAdvertisement(
            HostAdvertisement(
                gameId = "flip7",
                gameTitle = "Flip 7",
                hostName = "Alex Pixel",
                groupName = "Friday Crew",
                allowGuestEdits = true
            )
        )

        val decoded = SyncWireCodec.decodeAdvertisement("ep-1", encoded)
        assertNotNull(decoded)
        assertEquals("ep-1", decoded!!.endpointId)
        assertEquals("flip7", decoded.gameId)
        assertEquals("Flip 7", decoded.gameTitle)
        assertEquals("Alex Pixel", decoded.hostName)
        assertEquals("Friday Crew", decoded.groupName)
        assertTrue(decoded.allowGuestEdits)
    }

    @Test
    fun `advertisement rejects mismatched protocol version`() {
        val encoded = SyncWireCodec.encodeAdvertisement(
            HostAdvertisement(
                protocolVersion = 999,
                gameId = "flip7",
                gameTitle = "Flip 7",
                hostName = "Future"
            )
        )
        assertNull(SyncWireCodec.decodeAdvertisement("ep-2", encoded))
    }

    @Test
    fun `wire message round trip preserves snapshot and view-only flag`() {
        val original = SyncWireMessage(
            type = SyncMessageType.SNAPSHOT,
            gameId = "flip7",
            revision = 7L,
            allowGuestEdits = false,
            senderName = "Host",
            payloadJson = """{"round":3}"""
        )

        val bytes = SyncWireCodec.encodeMessage(original)
        val decoded = SyncWireCodec.decodeMessage(bytes)

        assertNotNull(decoded)
        assertEquals(SyncMessageType.SNAPSHOT, decoded!!.type)
        assertEquals("flip7", decoded.gameId)
        assertEquals(7L, decoded.revision)
        assertFalse(decoded.allowGuestEdits)
        assertEquals("""{"round":3}""", decoded.payloadJson)
    }

    @Test
    fun `core and sync modules expose tracked SemVer versions`() {
        val semVer = Regex("""^\d+\.\d+\.\d+(?:-[0-9A-Za-z.-]+)?$""")
        assertEquals(BuildConfig.MODULE_VERSION, ScoreDeckSyncVersion.VERSION_NAME)
        assertTrue(semVer.matches(ScoreDeckSyncVersion.VERSION_NAME))
        assertTrue(semVer.matches(com.scoredeck.core.model.ScoreDeckCoreVersion.VERSION_NAME))
    }
}

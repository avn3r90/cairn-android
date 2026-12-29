package com.cairn.meshcore.protocol

import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DemoRadioTransportTest {

    @Test
    fun `demo transport completes handshake and returns contacts and messages`() = runTest {
        val demo = DemoRadioTransport("TestNode")
        val collected = mutableListOf<MeshCoreFrame>()

        val job = launch {
            demo.incomingFrames.take(9).toList().forEach {
                collected.add(MeshCoreFrameParser.parse(it))
            }
        }

        demo.connect()
        assertTrue(demo.connectionState.value is TransportState.Connected)

        demo.sendFrame(MeshCoreCommandBuilder.appStart())
        demo.sendFrame(MeshCoreCommandBuilder.deviceQuery())
        demo.sendFrame(MeshCoreCommandBuilder.getContacts())

        job.join()

        assertTrue(collected.any { it is MeshCoreFrame.SelfInfoFrame && it.selfInfo.nodeName == "TestNode" })
        assertTrue(collected.any { it is MeshCoreFrame.DeviceInfoFrame })
        assertTrue(collected.any { it is MeshCoreFrame.ContactsStart && it.totalCount == 5L })
        assertEquals(5, collected.count { it is MeshCoreFrame.Contact })
        assertTrue(collected.any { it is MeshCoreFrame.EndOfContacts })

        demo.disconnect()
        assertTrue(demo.connectionState.value is TransportState.Disconnected)
    }
}

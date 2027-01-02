package com.cairn.meshcore

import com.cairn.meshcore.data.session.RadioSessionManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CustomNotificationPatternTest {

    @Test
    fun wildcardPatternMatchesMultipleCompanionNames() {
        val patterns = "avn3r90*\npilne"
        assertEquals(
            "avn3r90*",
            RadioSessionManager.matchesCustomNotificationPattern("@[avn3r90_L1] test?", "User", patterns)
        )
        assertEquals(
            "avn3r90*",
            RadioSessionManager.matchesCustomNotificationPattern("Hej AVN3R90_gat!", "User", patterns)
        )
        assertEquals(
            "pilne",
            RadioSessionManager.matchesCustomNotificationPattern("To jest PILNE info", "User", patterns)
        )
        assertNull(
            RadioSessionManager.matchesCustomNotificationPattern("Zwykła wiadomość na kanale", "Marek", patterns)
        )
    }
}

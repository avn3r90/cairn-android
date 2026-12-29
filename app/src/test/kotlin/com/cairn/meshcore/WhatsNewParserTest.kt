package com.cairn.meshcore

import com.cairn.meshcore.ui.components.parseLatestWhatsNew
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class WhatsNewParserTest {

    @Test
    fun parsesLatestVersionDateAndSections() {
        val md = """
            # Changelog

            ## [0.0.44] - 2026-12-29
            ### Dodano
            - Przycisk **Sprawdź observerów** w menu wiadomości.
            - Obsługa `mapa.routemeshcore.com` i fallback `liteScope`.

            ### Zmieniono
            - Przeprojektowane okno **Co nowego**
              z podziałem na sekcje.

            ## [0.0.43] - 2026-12-28
            ### Zmieniono
            - Stara zmiana.
        """.trimIndent()

        val entry = parseLatestWhatsNew(md, "0.0.44")
        assertNotNull(entry)
        assertEquals("0.0.44", entry!!.versionLabel)
        assertEquals("2026-12-29", entry.dateLabel)
        assertEquals(2, entry.sections.size)
        assertEquals("Dodano", entry.sections[0].heading)
        assertEquals(2, entry.sections[0].items.size)
        assertEquals("Zmieniono", entry.sections[1].heading)
        assertEquals("Przeprojektowane okno **Co nowego** z podziałem na sekcje.", entry.sections[1].items[0])
    }
}

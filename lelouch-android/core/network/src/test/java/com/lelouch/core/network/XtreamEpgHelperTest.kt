package com.lelouch.core.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class XtreamEpgHelperTest {

    @Test
    fun `parses plain xtream short epg with now and next`() {
        val nowMs = 1_700_003_600_000L
        val json = """
            {
              "epg_listings": [
                {
                  "title": "El Chiringuito de Jugones",
                  "start_timestamp": "1700000000",
                  "stop_timestamp": "1700007200"
                },
                {
                  "title": "La Liga: Resumen",
                  "start_timestamp": "1700007200",
                  "stop_timestamp": "1700010800"
                }
              ]
            }
        """.trimIndent()

        val parsed = XtreamEpgHelper.parseShortEpgJson(json, nowMs)
        assertNotNull(parsed)
        assertEquals("El Chiringuito de Jugones", parsed!!.currentTitle)
        assertEquals(0.5f, parsed.progress, 0.01f)
        assertEquals(60, parsed.remainingMinutes)
        assertEquals("La Liga: Resumen", parsed.nextTitle)
        assertNotNull(parsed.nextStartTime)
    }

    @Test
    fun `returns null on empty or missing listings`() {
        assertNull(XtreamEpgHelper.parseShortEpgJson("""{"epg_listings":[]}"""))
        assertNull(XtreamEpgHelper.parseShortEpgJson("""{}"""))
        assertNull(XtreamEpgHelper.parseShortEpgJson(""))
    }
}

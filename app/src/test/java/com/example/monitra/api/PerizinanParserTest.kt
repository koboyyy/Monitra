package com.example.monitra.api

import com.example.monitra.PerizinanFormatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PerizinanParserTest {

    @Test
    fun parsePerizinanList_parsesFR05Contract() {
        val json = """
            {
              "data": [
                {
                  "id": 12,
                  "santri_id": 5,
                  "jenis": "pulang",
                  "alasan": "Menghadiri acara keluarga",
                  "mulai_pada": "2026-12-12T08:00:00+07:00",
                  "selesai_pada": "2026-12-13T17:00:00+07:00",
                  "status": "menunggu",
                  "realisasi": null,
                  "catatan_keputusan": null
                }
              ],
              "meta": {
                "page": 1,
                "per_page": 20,
                "total": 1
              }
            }
        """.trimIndent()

        val result = PerizinanParser.parsePerizinanList(json)
        assertEquals(1, result.data.size)
        assertEquals(1, result.meta.total)

        val item = result.data.first()
        assertEquals(12, item.id)
        assertEquals(5, item.santriId)
        assertEquals("pulang", item.jenisIzin)
        assertEquals("menunggu", item.status)
        assertEquals("Menghadiri acara keluarga", item.alasan)
        assertNull(item.catatanUstadz)
    }

    @Test
    fun parsePerizinanAction_handlesEmpty204Body() {
        val res = PerizinanParser.parsePerizinanAction("")
        assertEquals("Berhasil memproses perizinan.", res.message)
        assertNull(res.perizinan)
    }

    @Test
    fun formatters_formatRangeAndDurationCorrectly() {
        val range = PerizinanFormatters.formatListRange("2026-12-12T08:00:00", "2026-12-13T17:00:00")
        assertNotNull(range)
        assertEquals("Sabtu, 12 Des 2026 (08:00 WIB) – Ahad, 13 Des 2026 (17:00 WIB)", range)

        val sameDay = PerizinanFormatters.formatListRange("2026-12-03T14:00:00", "2026-12-03T17:00:00")
        assertEquals("Kamis, 3 Des 2026 • 14:00 – 17:00 WIB", sameDay)

        val duration = PerizinanFormatters.formatDuration("2026-12-12T08:00:00", "2026-12-13T17:00:00", null)
        assertEquals("2 Hari (1 Malam)", duration)
    }
}

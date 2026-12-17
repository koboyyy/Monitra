package com.example.monitra.api

import org.junit.Assert.assertEquals
import org.junit.Test

class TagihanParserTest {
    @Test
    fun `parse list reads wali tagihan response`() {
        val response = """
            {
              "data": [{
                "id": 1,
                "santri_id": 7,
                "jenis_tagihan_id": 2,
                "periode": "2026-12",
                "nominal": 150000,
                "total_terbayar": 50000,
                "sisa": 100000,
                "jatuh_tempo": "2026-12-10",
                "status": "sebagian",
                "keterangan": null
              }],
              "meta": {"page": 1, "per_page": 20, "total": 1}
            }
        """.trimIndent()

        val parsed = TagihanParser.parseList(response)

        assertEquals(1, parsed.data.size)
        assertEquals(7, parsed.data.first().santriId)
        assertEquals("2026-12", parsed.data.first().periode)
        assertEquals(100000L, parsed.data.first().sisa)
        assertEquals("sebagian", parsed.data.first().status)
        assertEquals(1, parsed.meta.total)
    }
}

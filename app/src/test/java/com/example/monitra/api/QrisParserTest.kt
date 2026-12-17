package com.example.monitra.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QrisParserTest {
    @Test
    fun `parse pending qris request`() {
        val response = """
            {
              "data": {
                "id": 9,
                "reference": "DEMO-QRIS-ABC123DEF456",
                "tagihan_id": 1,
                "santri_id": 7,
                "jumlah": 50000,
                "status": "pending",
                "mode": "demo",
                "qr_payload": "DEMO|DEMO-QRIS-ABC123DEF456|50000|1",
                "expires_at": "2026-12-17T22:21:00+07:00",
                "paid_at": null,
                "pembayaran_id": null
              }
            }
        """.trimIndent()

        val parsed = QrisParser.parse(response)

        assertEquals(9, parsed.id)
        assertEquals(1, parsed.tagihanId)
        assertEquals(7, parsed.santriId)
        assertEquals(50000L, parsed.jumlah)
        assertEquals("pending", parsed.status)
        assertEquals("DEMO|DEMO-QRIS-ABC123DEF456|50000|1", parsed.qrPayload)
        assertNull(parsed.paidAt)
        assertNull(parsed.pembayaranId)
    }

    @Test
    fun `parse paid qris request`() {
        val response = """
            {
              "data": {
                "id": 9,
                "reference": "DEMO-QRIS-ABC123DEF456",
                "tagihan_id": 1,
                "santri_id": 7,
                "jumlah": 50000,
                "status": "paid",
                "mode": "demo",
                "qr_payload": "DEMO|DEMO-QRIS-ABC123DEF456|50000|1",
                "expires_at": "2026-12-17T22:21:00+07:00",
                "paid_at": "2026-12-17T21:55:00+07:00",
                "pembayaran_id": 12
              }
            }
        """.trimIndent()

        val parsed = QrisParser.parse(response)

        assertEquals("paid", parsed.status)
        assertEquals("2026-12-17T21:55:00+07:00", parsed.paidAt)
        assertEquals(12, parsed.pembayaranId)
    }
}

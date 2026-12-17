package com.example.monitra.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class NotificationParserTest {

    @Test
    fun parseListReadsNotificationFieldsAndPagination() {
        val response = """
            {
              "data": [{
                "id": 7,
                "tipe": "perizinan",
                "judul": "Pengajuan Izin Diproses",
                "isi": "Izin sedang ditinjau.",
                "ref_type": "perizinan",
                "ref_id": 41,
                "is_read": false,
                "read_at": null,
                "push_status": "pending",
                "created_at": "2026-12-17T09:20:00+07:00"
              }],
              "meta": {"page": 1, "per_page": 100, "total": 1}
            }
        """.trimIndent()

        val parsed = NotificationParser.parseList(response)

        assertEquals(1, parsed.data.size)
        assertEquals(7, parsed.data.single().id)
        assertEquals("Pengajuan Izin Diproses", parsed.data.single().judul)
        assertEquals("perizinan", parsed.data.single().refType)
        assertEquals(41, parsed.data.single().refId)
        assertFalse(parsed.data.single().isRead)
        assertNull(parsed.data.single().readAt)
        assertEquals(100, parsed.meta.perPage)
        assertEquals(1, parsed.meta.total)
    }

    @Test
    fun parseReadMutationUsesDataEnvelope() {
        val response = """
            {
              "data": {
                "id": 7,
                "tipe": "perizinan",
                "judul": "Pengajuan Izin Diproses",
                "isi": "Izin sedang ditinjau.",
                "ref_type": "perizinan",
                "ref_id": 41,
                "is_read": true,
                "read_at": "2026-12-17T09:30:00+07:00",
                "push_status": "pending",
                "created_at": "2026-12-17T09:20:00+07:00"
              }
            }
        """.trimIndent()

        val parsed = NotificationParser.parseItem(response)

        assertEquals(7, parsed.id)
        assertEquals(true, parsed.isRead)
        assertEquals("2026-12-17T09:30:00+07:00", parsed.readAt)
    }
}

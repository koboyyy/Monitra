package com.example.monitra.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class RaporParserTest {

    @Test
    fun parseRaporList_extractsItemsAndMeta() {
        val json = """
            {
              "data": [
                {
                  "id": 1,
                  "santri_id": 10,
                  "santri": { "id": 10, "nis": "2024001", "nama": "Ahmad Fauzan", "kelas": { "id": 1, "nama": "VIII A", "tingkat": "SMP" } },
                  "periode_mulai": "2026-12-05",
                  "periode_selesai": "2026-12-11",
                  "status": "terkirim",
                  "skor_karakter": 84.5,
                  "kategori": "Baik",
                  "catatan_ustadz": "Terus tingkatkan kehadiran."
                }
              ],
              "meta": { "page": 1, "per_page": 20, "total": 1 }
            }
        """.trimIndent()

        val result = RaporParser.parseRaporList(json)
        assertEquals(1, result.data.size)
        val item = result.data.first()
        assertEquals(1, item.id)
        assertEquals(10, item.santriId)
        assertEquals("Ahmad Fauzan", item.santriNama)
        assertEquals("VIII A", item.kelasNama)
        assertEquals("terkirim", item.status)
        assertEquals(84.5, item.skorKarakter, 0.01)
        assertEquals("Baik", item.kategori)
        assertEquals("Terus tingkatkan kehadiran.", item.catatanUstadz)
        assertEquals(1, result.meta.total)
    }

    @Test
    fun parseRaporDetail_extractsFourPillars() {
        val json = """
            {
              "data": {
                "id": 1,
                "santri_id": 10,
                "santri_nama": "Ahmad Fauzan",
                "kelas_nama": "VIII A",
                "status": "siap",
                "skor_karakter": 82,
                "catatan_ustadz": "Baik dan konsisten.",
                "pesan_pembuka": "Assalamualaikum.",
                "pilar": {
                  "ibadah": { "skor": 86, "bobot": 30, "keterangan": "Shalat berjamaah rutin." },
                  "kehadiran": { "skor": 84, "bobot": 25, "keterangan": "Hadir 95%." },
                  "tahfidz": { "skor": 78, "bobot": 20, "keterangan": "Setoran Al-Mulk lancar." },
                  "kedisiplinan": { "skor": 76, "bobot": 25, "keterangan": "Tertib apel pagi." }
                }
              }
            }
        """.trimIndent()

        val detail = RaporParser.parseRaporDetail(json)
        assertEquals(82.0, detail.rapor.skorKarakter, 0.01)
        assertEquals(86.0, detail.ibadah.skor, 0.01)
        assertEquals("Shalat berjamaah rutin.", detail.ibadah.keterangan)
        assertEquals(84.0, detail.kehadiran.skor, 0.01)
        assertEquals(78.0, detail.tahfidz.skor, 0.01)
        assertEquals(76.0, detail.disiplin.skor, 0.01)
    }

    @Test
    fun parsePengaturanRapor_extractsFields() {
        val json = """
            {
              "data": {
                "hari": 5,
                "jam": "16:00",
                "pesan_pembuka": "Semoga rapor ini menjadi bekal untuk tumbuh lebih baik setiap minggu.",
                "siapkan_jam_sebelum": 24
              }
            }
        """.trimIndent()

        val pengaturan = RaporParser.parsePengaturanRapor(json)
        assertEquals(5, pengaturan.hari)
        assertEquals("16:00", pengaturan.jam)
        assertEquals(24, pengaturan.siapkanJamSebelum)
        assertNotNull(pengaturan.pesanPembuka)
    }
}

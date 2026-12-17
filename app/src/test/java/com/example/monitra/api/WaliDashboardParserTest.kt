package com.example.monitra.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WaliDashboardParserTest {

    @Test
    fun parseWaliSantriList_parsesChildrenAndMetaCorrectly() {
        val json = """
            {
              "data": [
                {
                  "id": 1,
                  "nis": "20260001",
                  "nama": "Ahmad",
                  "jenis_kelamin": "L",
                  "tempat_lahir": "Bengkalis",
                  "tgl_lahir": "2010-03-12",
                  "alamat": "Bengkalis",
                  "kelas_id": 1,
                  "kelas": {"id": 1, "nama": "Kelas 1A", "tingkat": "1"},
                  "asrama_id": 1,
                  "asrama": {"id": 1, "nama": "Asrama A"},
                  "wali_id": 1,
                  "wali": {"id": 1, "nama": "Bapak Ahmad", "no_hp": "081234567890"},
                  "tgl_masuk": "2025-07-15",
                  "status": "aktif",
                  "foto_path": null,
                  "created_at": "2025-07-15T08:00:00+07:00",
                  "updated_at": "2026-12-10T08:00:00+07:00"
                },
                {
                  "id": 2,
                  "nis": "20260002",
                  "nama": "Fatimah",
                  "jenis_kelamin": "P",
                  "tempat_lahir": "Bengkalis",
                  "tgl_lahir": "2011-06-20",
                  "alamat": "Bengkalis",
                  "kelas_id": 2,
                  "kelas": {"id": 2, "nama": "Kelas 1B", "tingkat": "1"},
                  "asrama_id": 2,
                  "asrama": {"id": 2, "nama": "Asrama B"},
                  "wali_id": 1,
                  "wali": {"id": 1, "nama": "Bapak Ahmad", "no_hp": "081234567890"},
                  "tgl_masuk": "2025-07-15",
                  "status": "aktif",
                  "foto_path": null,
                  "created_at": "2025-07-15T08:00:00+07:00",
                  "updated_at": "2026-12-10T08:00:00+07:00"
                }
              ],
              "meta": {"page": 1, "per_page": 20, "total": 2}
            }
        """.trimIndent()

        val result = WaliDashboardParser.parseWaliSantriList(json)

        assertEquals(2, result.data.size)
        assertEquals(1, result.meta.page)
        assertEquals(20, result.meta.perPage)
        assertEquals(2, result.meta.total)

        val ahmad = result.data[0]
        assertEquals(1, ahmad.id)
        assertEquals("20260001", ahmad.nis)
        assertEquals("Ahmad", ahmad.nama)
        assertEquals("Kelas 1A", ahmad.kelas?.nama)
        assertEquals("Asrama A", ahmad.asrama?.nama)
        assertNull(ahmad.fotoPath)

        val fatimah = result.data[1]
        assertEquals(2, fatimah.id)
        assertEquals("Fatimah", fatimah.nama)
        assertEquals("Kelas 1B", fatimah.kelas?.nama)
    }

    @Test
    fun parseWaliSantriRingkasan_parsesAllSectionsCorrectly() {
        val json = """
            {
              "data": {
                "profil": {
                  "id": 1,
                  "nis": "20260001",
                  "nama": "Ahmad",
                  "status": "aktif",
                  "kelas": {"id": 1, "nama": "Kelas 1A", "tingkat": "1"},
                  "asrama": {"id": 1, "nama": "Asrama A"}
                },
                "ringkasan": {
                  "kehadiran": {
                    "hadir": 24,
                    "terlambat": 2,
                    "izin": 1,
                    "sakit": 0,
                    "alpa": 1,
                    "total_sesi_dicatat": 28,
                    "total_menit_terlambat": 15,
                    "persen_hadir": 92.9,
                    "persentase": 92.9,
                    "persen_hadir_30_hari": 92.9
                  },
                  "pelanggaran": {
                    "jumlah": 1,
                    "jumlah_pelanggaran": 1,
                    "total_poin": 10,
                    "perlu_pembinaan": false
                  },
                  "perizinan": {
                    "berjalan": 0,
                    "izin_aktif": 0,
                    "terlambat_kembali": 0,
                    "terbaru": {"status": "kembali"}
                  },
                  "keuangan": {
                    "jumlah_tagihan": 1,
                    "total_tagihan": 500000,
                    "total_terbayar": 200000,
                    "sisa_tagihan": 300000,
                    "total_tunggakan": 300000,
                    "jumlah_tunggakan": 1,
                    "saldo_uang_saku": 125000,
                    "tagihan_belum_lunas": {"jumlah": 1, "total_sisa": 300000},
                    "tunggakan": {"jumlah": 1, "total_sisa": 300000}
                  },
                  "streak": {
                    "streak_sekarang": 5,
                    "streak_terpanjang": 12,
                    "status": "aktif",
                    "tanggal_mulai_streak": "2026-12-06",
                    "keterangan": "Streak subuh berjamaah sedang berjalan.",
                    "pesan": "Streak subuh berjamaah sedang berjalan."
                  },
                  "notifikasi_terbaru": [
                    {
                      "id": 10,
                      "tipe": "pembayaran_diterima",
                      "judul": "Pembayaran diterima",
                      "isi": "Pembayaran Rp 200.000 untuk Ahmad telah dicatat.",
                      "ref_type": "pembayaran",
                      "ref_id": 5,
                      "is_read": false,
                      "read_at": null,
                      "push_status": "sent",
                      "created_at": "2026-12-10T09:15:00+07:00"
                    }
                  ]
                }
              }
            }
        """.trimIndent()

        val result = WaliDashboardParser.parseWaliSantriRingkasan(json)

        assertEquals(1, result.profil.id)
        assertEquals("Ahmad", result.profil.nama)
        assertEquals("Kelas 1A", result.profil.kelas?.nama)
        assertEquals("Asrama A", result.profil.asrama?.nama)

        assertEquals(24, result.ringkasan.kehadiran.hadir)
        assertEquals(92.9, result.ringkasan.kehadiran.persenHadir30Hari, 0.01)

        assertEquals(10, result.ringkasan.pelanggaran.totalPoin)
        assertFalse(result.ringkasan.pelanggaran.perluPembinaan)

        assertEquals(0, result.ringkasan.perizinan.izinAktif)
        assertEquals("kembali", result.ringkasan.perizinan.terbaru?.status)

        assertEquals(300000L, result.ringkasan.keuangan.tagihanBelumLunas?.totalSisa)
        assertEquals(125000L, result.ringkasan.keuangan.saldoUangSaku)

        assertEquals(5, result.ringkasan.streak.streakSekarang)
        assertEquals("aktif", result.ringkasan.streak.status)

        assertEquals(1, result.ringkasan.notifikasiTerbaru.size)
        val notif = result.ringkasan.notifikasiTerbaru[0]
        assertEquals(10, notif.id)
        assertEquals("Pembayaran diterima", notif.judul)
        assertFalse(notif.isRead)
        assertNull(notif.readAt)
        assertTrue(notif.refId == 5)
    }

    @Test
    fun parseWaliSantriRingkasan_supportsLateReturnAlternateField() {
        val json = """
            {
              "data": {
                "profil": {"id": 1, "nama": "Ahmad", "status": "aktif"},
                "ringkasan": {
                  "perizinan": {
                    "berjalan": 1,
                    "izin_aktif": 1,
                    "izin_terlambat_kembali": 1
                  }
                }
              }
            }
        """.trimIndent()

        val result = WaliDashboardParser.parseWaliSantriRingkasan(json)

        assertEquals(1, result.ringkasan.perizinan.terlambatKembali)
    }
}

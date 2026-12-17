package com.example.monitra.api

import org.json.JSONArray
import org.json.JSONObject

object RaporParser {

    fun parseRaporList(responseBody: String): RaporListResponse {
        val root = JSONObject(responseBody)
        val dataArray = root.optJSONArray("data") ?: JSONArray()
        val items = mutableListOf<RaporMingguanItem>()

        for (i in 0 until dataArray.length()) {
            val obj = dataArray.optJSONObject(i) ?: continue
            val raporObj = obj.optJSONObject("rapor") ?: obj
            items.add(
                parseRaporItem(
                    raporObj,
                    fallbackParent = obj.takeIf { raporObj !== obj }
                )
            )
        }

        val metaObj = root.optJSONObject("meta")
        val meta = if (metaObj != null) {
            PaginationMeta(
                page = metaObj.optInt("page", 1),
                perPage = metaObj.optInt("per_page", items.size.coerceAtLeast(20)),
                total = metaObj.optInt("total", items.size)
            )
        } else {
            PaginationMeta(page = 1, perPage = 20, total = items.size)
        }

        return RaporListResponse(data = items, meta = meta)
    }

    fun parseRaporDetail(responseBody: String): RaporDetailData {
        val root = JSONObject(responseBody)
        val dataObj = root.optJSONObject("data") ?: root
        val raporObj = dataObj.optJSONObject("rapor") ?: dataObj

        val item = parseRaporItem(raporObj, fallbackParent = dataObj)

        val skorObj = dataObj.optJSONObject("skor_karakter")
            ?: dataObj.optJSONObject("skor")
            ?: dataObj.optJSONObject("pilar")
            ?: raporObj.optJSONObject("skor_karakter")
            ?: raporObj.optJSONObject("pilar")
        val skorPilarObj = skorObj?.optJSONObject("pilar") ?: skorObj

        val ibadah = parsePilar(
            parent = dataObj,
            skorObj = skorPilarObj,
            keys = listOf("ibadah", "ibadah_harian", "pilar_ibadah"),
            defaultNama = "Ibadah Harian",
            defaultBobot = 30,
            fallbackSkor = item.skorIbadah
        )
        val kehadiran = parsePilar(
            parent = dataObj,
            skorObj = skorPilarObj,
            keys = listOf("kehadiran", "hadir", "pilar_kehadiran"),
            defaultNama = "Kehadiran",
            defaultBobot = 25,
            fallbackSkor = item.skorKehadiran
        )
        val tahfidz = parsePilar(
            parent = dataObj,
            skorObj = skorPilarObj,
            keys = listOf("tahfidz", "quran", "pilar_tahfidz"),
            defaultNama = "Tahfidz",
            defaultBobot = 20,
            fallbackSkor = item.skorTahfidz
        )
        val disiplin = parsePilar(
            parent = dataObj,
            skorObj = skorPilarObj,
            keys = listOf("kedisiplinan", "disiplin", "pilar_disiplin"),
            defaultNama = "Kedisiplinan",
            defaultBobot = 25,
            fallbackSkor = item.skorDisiplin
        )

        val ringkasanObj = dataObj.optJSONObject("ringkasan") ?: raporObj.optJSONObject("ringkasan")
        val kehadiranRingkasan = ringkasanObj?.optJSONObject("kehadiran") ?: dataObj.optJSONObject("kehadiran")
        val pelanggaranRingkasan = ringkasanObj?.optJSONObject("pelanggaran") ?: dataObj.optJSONObject("pelanggaran")

        val saranWali = dataObj.optNullableStringAny("saran_wali", "saran_positif", "pesan_wali")
            ?: raporObj.optNullableStringAny("saran_wali", "saran_positif", "pesan_wali")

        return RaporDetailData(
            rapor = item,
            ibadah = ibadah,
            kehadiran = kehadiran,
            tahfidz = tahfidz,
            disiplin = disiplin,
            saranWali = saranWali,
            ringkasanHadir = kehadiranRingkasan?.optNullableInt("hadir"),
            ringkasanTerlambat = kehadiranRingkasan?.optNullableInt("terlambat"),
            ringkasanIzin = kehadiranRingkasan?.optNullableInt("izin"),
            ringkasanSakit = kehadiranRingkasan?.optNullableInt("sakit"),
            ringkasanAlpa = kehadiranRingkasan?.optNullableInt("alpa"),
            jumlahPelanggaran = pelanggaranRingkasan?.optNullableInt("jumlah")
                ?: pelanggaranRingkasan?.optNullableInt("jumlah_pelanggaran"),
            totalPoinPelanggaran = pelanggaranRingkasan?.optNullableInt("total_poin")
        )
    }

    fun parseRaporAction(responseBody: String): RaporActionResponse {
        val root = JSONObject(responseBody)
        val message = root.optString("message", "Berhasil memproses rapor.")
        val dataObj = root.optJSONObject("data")
        val rapor = dataObj?.let { parseRaporItem(it) }
        return RaporActionResponse(message = message, rapor = rapor)
    }

    fun parsePengaturanRapor(responseBody: String): PengaturanRaporData {
        val root = JSONObject(responseBody)
        val dataObj = root.optJSONObject("data") ?: root
        return PengaturanRaporData(
            hari = dataObj.optInt("hari", 5),
            jam = dataObj.optString("jam", "16:00"),
            pesanPembuka = dataObj.optString("pesan_pembuka", ""),
            siapkanJamSebelum = dataObj.optInt("siapkan_jam_sebelum", 24)
        )
    }

    private fun parseRaporItem(obj: JSONObject, fallbackParent: JSONObject? = null): RaporMingguanItem {
        val santriObj = obj.optJSONObject("santri") ?: fallbackParent?.optJSONObject("santri")
        val kelasObj = obj.optJSONObject("kelas")
            ?: santriObj?.optJSONObject("kelas")
            ?: fallbackParent?.optJSONObject("kelas")
        val asramaObj = obj.optJSONObject("asrama")
            ?: santriObj?.optJSONObject("asrama")
            ?: fallbackParent?.optJSONObject("asrama")
        val skorObj = obj.optJSONObject("skor_karakter")
            ?: obj.optJSONObject("pilar")
            ?: fallbackParent?.optJSONObject("skor_karakter")
        val skorPilarObj = skorObj?.optJSONObject("pilar") ?: skorObj

        val santriId = obj.optNullableInt("santri_id")
            ?: fallbackParent?.optNullableInt("santri_id")
            ?: santriObj?.optNullableInt("id")
            ?: 0
        val santriNama = obj.optNullableStringAny("santri_nama", "nama_santri")
            ?: santriObj?.optNullableStringAny("nama", "name")
            ?: "-"
        val santriNis = obj.optNullableStringAny("santri_nis", "nis")
            ?: santriObj?.optNullableStringAny("nis")
            ?: ""

        val skorTotal = obj.optNullableDoubleAny("skor_karakter", "skor_total", "skor_akhir", "skor", "nilai_karakter")
            ?: fallbackParent?.optNullableDoubleAny("skor_karakter", "skor_total", "skor_akhir", "skor", "nilai_karakter")
            ?: skorObj?.optNullableDoubleAny("total", "skor", "nilai", "rata_rata")
            ?: 0.0

        val skorIbadah = obj.optNullableDoubleAny("skor_ibadah", "nilai_ibadah")
            ?: skorPilarObj?.optNullableDoubleAny("ibadah", "ibadah_harian")
            ?: skorObj?.optNullableDoubleAny("ibadah", "ibadah_harian")
        val skorKehadiran = obj.optNullableDoubleAny("skor_kehadiran", "nilai_kehadiran", "skor_hadir")
            ?: skorPilarObj?.optNullableDoubleAny("kehadiran", "hadir")
            ?: skorObj?.optNullableDoubleAny("kehadiran", "hadir")
        val skorTahfidz = obj.optNullableDoubleAny("skor_tahfidz", "nilai_tahfidz")
            ?: skorPilarObj?.optNullableDoubleAny("tahfidz")
            ?: skorObj?.optNullableDoubleAny("tahfidz")
        val skorDisiplin = obj.optNullableDoubleAny("skor_disiplin", "skor_kedisiplinan", "nilai_disiplin")
            ?: skorPilarObj?.optNullableDoubleAny("kedisiplinan", "disiplin")
            ?: skorObj?.optNullableDoubleAny("kedisiplinan", "disiplin")

        return RaporMingguanItem(
            id = fallbackParent?.optNullableInt("id")
                ?: obj.optNullableInt("id")
                ?: fallbackParent?.optNullableInt("rapor_id")
                ?: obj.optNullableInt("rapor_id")
                ?: fallbackParent?.optNullableInt("id")
                ?: 0,
            santriId = santriId,
            santriNama = santriNama,
            santriNis = santriNis,
            kelasNama = kelasObj?.optNullableStringAny("nama", "name")
                ?: obj.optNullableStringAny("kelas_nama"),
            asramaNama = asramaObj?.optNullableStringAny("nama", "name")
                ?: obj.optNullableStringAny("asrama_nama"),
            periodeMulai = obj.optNullableStringAny("periode_mulai", "tanggal_mulai"),
            periodeSelesai = obj.optNullableStringAny("periode_selesai", "tanggal_selesai"),
            status = obj.optString("status", "draft"),
            skorKarakter = skorTotal,
            kategori = obj.optNullableStringAny("kategori", "predikat")
                ?: skorObj?.optNullableStringAny("kategori", "predikat"),
            skorIbadah = skorIbadah,
            skorKehadiran = skorKehadiran,
            skorTahfidz = skorTahfidz,
            skorDisiplin = skorDisiplin,
            catatanUstadz = obj.optNullableStringAny("catatan_ustadz", "catatan"),
            pesanPembuka = obj.optNullableStringAny("pesan_pembuka"),
            terkirimAt = obj.optNullableStringAny("terkirim_at", "sent_at"),
            createdAt = obj.optNullableStringAny("created_at")
        )
    }

    private fun parsePilar(
        parent: JSONObject,
        skorObj: JSONObject?,
        keys: List<String>,
        defaultNama: String,
        defaultBobot: Int,
        fallbackSkor: Double?
    ): RaporPilarDetail {
        var pilarObj: JSONObject? = null
        var directScore: Double? = null

        for (key in keys) {
            val fromParent = parent.optJSONObject(key)
            if (fromParent != null) {
                pilarObj = fromParent
                break
            }
            val fromSkor = skorObj?.optJSONObject(key)
            if (fromSkor != null) {
                pilarObj = fromSkor
                break
            }
            if (directScore == null) {
                directScore = skorObj?.optNullableDoubleAny(key) ?: parent.optNullableDoubleAny(key)
            }
        }

        if (pilarObj != null) {
            val skor = pilarObj.optNullableDoubleAny("skor", "nilai", "score", "persentase") ?: fallbackSkor
            val bobot = pilarObj.optNullableInt("bobot") ?: defaultBobot
            val ket = extractPilarKeterangan(pilarObj)
            val nama = pilarObj.optNullableStringAny("nama", "label") ?: defaultNama
            return RaporPilarDetail(nama = nama, skor = skor, bobot = bobot, keterangan = ket)
        }

        return RaporPilarDetail(
            nama = defaultNama,
            skor = directScore ?: fallbackSkor,
            bobot = defaultBobot,
            keterangan = null
        )
    }

    private fun JSONObject.optNullableStringAny(vararg keys: String): String? {
        for (key in keys) {
            if (has(key) && !isNull(key)) {
                val value = optString(key, "").trim()
                if (value.isNotEmpty() && value != "null") return value
            }
        }
        return null
    }

    private fun extractPilarKeterangan(pilarObj: JSONObject): String? {
        for (key in listOf("keterangan", "catatan", "deskripsi", "ringkasan", "arti")) {
            if (!pilarObj.has(key) || pilarObj.isNull(key)) continue

            val value = pilarObj.opt(key)
            val text = extractReadableText(value)
            if (!text.isNullOrBlank()) return text
        }
        return null
    }

    private fun extractReadableText(value: Any?): String? {
        return when (value) {
            is String -> value.trim().takeIf {
                it.isNotEmpty() &&
                    it != "null" &&
                    !it.startsWith("[") &&
                    !it.startsWith("{")
            }
            is JSONArray -> {
                (0 until value.length())
                    .mapNotNull { extractReadableText(value.opt(it)) }
                    .distinct()
                    .joinToString("\n")
                    .takeIf { it.isNotBlank() }
            }
            is JSONObject -> {
                for (key in listOf("ringkasan", "keterangan", "catatan", "deskripsi", "arti", "nama")) {
                    val text = extractReadableText(value.opt(key))
                    if (!text.isNullOrBlank()) return text
                }
                null
            }
            else -> null
        }
    }

    private fun JSONObject.optNullableInt(key: String): Int? {
        if (!has(key) || isNull(key)) return null
        return optInt(key)
    }

    private fun JSONObject.optNullableDoubleAny(vararg keys: String): Double? {
        for (key in keys) {
            if (has(key) && !isNull(key)) {
                val value = optDouble(key, Double.NaN)
                if (!value.isNaN()) return value
            }
        }
        return null
    }
}

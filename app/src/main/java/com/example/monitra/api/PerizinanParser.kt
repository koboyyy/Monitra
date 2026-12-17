package com.example.monitra.api

import org.json.JSONArray
import org.json.JSONObject

object PerizinanParser {

    fun parsePerizinanList(responseBody: String): PerizinanListResponse {
        val root = JSONObject(responseBody)
        val dataArray = root.optJSONArray("data") ?: JSONArray()
        val items = mutableListOf<PerizinanItem>()

        for (i in 0 until dataArray.length()) {
            val obj = dataArray.optJSONObject(i) ?: continue
            items.add(parsePerizinanItem(obj))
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

        return PerizinanListResponse(data = items, meta = meta)
    }

    fun parsePerizinanDetail(responseBody: String): PerizinanItem {
        val root = JSONObject(responseBody)
        val dataObj = root.optJSONObject("data") ?: root
        val itemObj = dataObj.optJSONObject("perizinan") ?: dataObj
        return parsePerizinanItem(itemObj, fallbackParent = dataObj)
    }

    fun parsePerizinanAction(responseBody: String): PerizinanActionResponse {
        if (responseBody.isBlank()) {
            return PerizinanActionResponse(message = "Berhasil memproses perizinan.", perizinan = null)
        }
        val root = JSONObject(responseBody)
        val message = root.optNullableString("message") ?: "Berhasil memproses perizinan."
        val dataObj = root.optJSONObject("data")
        val perizinan = dataObj?.let { parsePerizinanItem(it) }
        return PerizinanActionResponse(message = message, perizinan = perizinan)
    }

    fun parsePerizinanItem(obj: JSONObject, fallbackParent: JSONObject? = null): PerizinanItem {
        val santriObj = obj.optJSONObject("santri") ?: fallbackParent?.optJSONObject("santri")
        val kelasObj = obj.optJSONObject("kelas")
            ?: santriObj?.optJSONObject("kelas")
            ?: fallbackParent?.optJSONObject("kelas")
        val asramaObj = obj.optJSONObject("asrama")
            ?: santriObj?.optJSONObject("asrama")
            ?: fallbackParent?.optJSONObject("asrama")
        val waliObj = obj.optJSONObject("wali") ?: fallbackParent?.optJSONObject("wali")
        val peninjauObj = obj.optJSONObject("peninjau")
            ?: obj.optJSONObject("ustadz")
            ?: obj.optJSONObject("disetujui_oleh_user")

        val id = obj.optInt("id", 0)
        val kodeIzin = obj.optNullableStringAny("kode_izin", "kode", "nomor_izin")
            ?: "IZN-$id"

        val santriId = obj.optInt("santri_id", santriObj?.optInt("id", 0) ?: 0)
        val santriNama = obj.optNullableString("santri_nama")
            ?: santriObj?.optNullableString("nama")
            ?: "Santri"
        val santriNis = obj.optNullableString("santri_nis")
            ?: santriObj?.optNullableString("nis")
        val kelasNama = obj.optNullableString("kelas_nama")
            ?: kelasObj?.optNullableString("nama")
        val asramaNama = obj.optNullableString("asrama_nama")
            ?: asramaObj?.optNullableString("nama")

        val jenisIzin = (obj.optNullableStringAny("jenis", "jenis_izin") ?: "keluar").lowercase()
        val waktuMulai = obj.optNullableStringAny("mulai_pada", "waktu_mulai", "tanggal_mulai", "mulai_at") ?: ""
        val waktuSelesai = obj.optNullableStringAny("selesai_pada", "waktu_selesai", "tanggal_selesai", "selesai_at") ?: ""
        val durasiLabel = obj.optNullableStringAny("durasi_label", "durasi")
        val alasan = obj.optNullableStringAny("alasan", "keterangan") ?: ""

        val lampiranObj = obj.optJSONObject("lampiran")
        val lampiranUrl = obj.optNullableStringAny("lampiran_url", "lampiran_path", "file_url")
            ?: lampiranObj?.optNullableStringAny("url", "path")
            ?: obj.optNullableString("lampiran")
        val lampiranNama = obj.optNullableStringAny("lampiran_nama", "file_name")
            ?: lampiranObj?.optNullableStringAny("nama", "name")
            ?: lampiranUrl?.substringAfterLast('/')?.takeIf { it.isNotBlank() }

        val status = (obj.optNullableString("status") ?: "menunggu").lowercase()
        val diajukanAt = obj.optNullableStringAny("diajukan_at", "created_at")
        val diajukanOleh = obj.optNullableStringAny("diajukan_oleh", "wali_nama")
            ?: waliObj?.optNullableStringAny("nama", "name")
        val diprosesOleh = obj.optNullableStringAny("diproses_oleh", "ustadz_nama", "peninjau_nama")
            ?: peninjauObj?.optNullableStringAny("nama", "name")
        val diprosesAt = obj.optNullableStringAny("diproses_at", "disetujui_at", "ditolak_at", "updated_at")
        val catatanUstadz = obj.optNullableStringAny("catatan_keputusan", "catatan_ustadz", "catatan", "alasan_penolakan")

        return PerizinanItem(
            id = id,
            kodeIzin = kodeIzin,
            santriId = santriId,
            santriNama = santriNama,
            santriNis = santriNis,
            kelasNama = kelasNama,
            asramaNama = asramaNama,
            jenisIzin = jenisIzin,
            waktuMulai = waktuMulai,
            waktuSelesai = waktuSelesai,
            durasiLabel = durasiLabel,
            alasan = alasan,
            lampiranNama = lampiranNama,
            lampiranUrl = lampiranUrl,
            status = status,
            diajukanAt = diajukanAt,
            diajukanOleh = diajukanOleh,
            diprosesOleh = diprosesOleh,
            diprosesAt = diprosesAt,
            catatanUstadz = catatanUstadz
        )
    }

    private fun JSONObject.optNullableString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        val value = optString(key, "").trim()
        return if (value.isEmpty() || value.equals("null", ignoreCase = true)) null else value
    }

    private fun JSONObject.optNullableStringAny(vararg keys: String): String? {
        for (key in keys) {
            val value = optNullableString(key)
            if (value != null) return value
        }
        return null
    }
}

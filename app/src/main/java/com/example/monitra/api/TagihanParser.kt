package com.example.monitra.api

import org.json.JSONArray
import org.json.JSONObject

object TagihanParser {
    fun parseList(responseBody: String): TagihanListResponse {
        val root = JSONObject(responseBody)
        val dataArray = root.optJSONArray("data") ?: JSONArray()
        val data = mutableListOf<TagihanItem>()

        for (i in 0 until dataArray.length()) {
            val item = dataArray.getJSONObject(i)
            val jenisObj = item.optJSONObject("jenis_tagihan")
            data.add(
                TagihanItem(
                    id = item.optInt("id", 0),
                    santriId = item.optInt("santri_id", 0),
                    jenisTagihanId = item.optNullableInt("jenis_tagihan_id"),
                    jenisTagihanNama = jenisObj?.optNullableString("nama")
                        ?: item.optNullableString("jenis_tagihan"),
                    periode = item.optNullableString("periode"),
                    nominal = item.optLong("nominal", 0L),
                    totalTerbayar = item.optLong("total_terbayar", 0L),
                    sisa = item.optLong("sisa", 0L),
                    jatuhTempo = item.optNullableString("jatuh_tempo"),
                    status = item.optString("status", "belum"),
                    keterangan = item.optNullableString("keterangan")
                )
            )
        }

        val metaObj = root.optJSONObject("meta")
        val meta = PaginationMeta(
            page = metaObj?.optInt("page", 1) ?: 1,
            perPage = metaObj?.optInt("per_page", data.size.coerceAtLeast(20)) ?: 20,
            total = metaObj?.optInt("total", data.size) ?: data.size
        )
        return TagihanListResponse(
            data = data,
            meta = meta,
            totalSisa = metaObj?.optLong("total_sisa", 0L) ?: 0L
        )
    }

    private fun JSONObject.optNullableString(key: String): String? =
        if (!has(key) || isNull(key)) null else optString(key)

    private fun JSONObject.optNullableInt(key: String): Int? =
        if (!has(key) || isNull(key)) null else optInt(key)
}

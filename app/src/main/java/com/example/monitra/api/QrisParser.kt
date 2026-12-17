package com.example.monitra.api

import org.json.JSONObject

object QrisParser {
    fun parse(responseBody: String): QrisRequest {
        val data = JSONObject(responseBody).getJSONObject("data")
        return QrisRequest(
            id = data.getInt("id"),
            reference = data.getString("reference"),
            tagihanId = data.getInt("tagihan_id"),
            santriId = data.getInt("santri_id"),
            jumlah = data.getLong("jumlah"),
            status = data.getString("status"),
            mode = data.getString("mode"),
            qrPayload = data.getString("qr_payload"),
            expiresAt = data.optNullableString("expires_at"),
            paidAt = data.optNullableString("paid_at"),
            pembayaranId = data.optNullableInt("pembayaran_id")
        )
    }

    private fun JSONObject.optNullableString(key: String): String? =
        if (!has(key) || isNull(key)) null else optString(key).takeIf(String::isNotBlank)

    private fun JSONObject.optNullableInt(key: String): Int? =
        if (!has(key) || isNull(key)) null else optInt(key)
}

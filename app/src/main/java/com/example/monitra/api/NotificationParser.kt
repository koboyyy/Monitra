package com.example.monitra.api

import org.json.JSONObject

object NotificationParser {

    fun parseList(response: String): NotifikasiListResponse {
        val root = JSONObject(response)
        val meta = root.optJSONObject("meta") ?: JSONObject()

        return NotifikasiListResponse(
            data = root.getJSONArray("data").let { items ->
                List(items.length()) { index -> parseItem(items.getJSONObject(index)) }
            },
            meta = PaginationMeta(
                page = meta.optInt("page", 1),
                perPage = meta.optInt("per_page", 20),
                total = meta.optInt("total", 0)
            )
        )
    }

    fun parseItem(response: String): NotifikasiItem {
        return parseItem(JSONObject(response).getJSONObject("data"))
    }

    fun parseItem(item: JSONObject): NotifikasiItem {
        return NotifikasiItem(
            id = item.getInt("id"),
            tipe = item.optString("tipe", ""),
            judul = item.optString("judul", ""),
            isi = item.optString("isi", ""),
            refType = item.optNullableString("ref_type"),
            refId = item.optNullableInt("ref_id"),
            isRead = item.optBoolean("is_read", false),
            readAt = item.optNullableString("read_at"),
            pushStatus = item.optNullableString("push_status"),
            createdAt = item.optNullableString("created_at")
        )
    }

    private fun JSONObject.optNullableString(name: String): String? =
        if (isNull(name)) null else optString(name).takeIf(String::isNotBlank)

    private fun JSONObject.optNullableInt(name: String): Int? =
        if (isNull(name)) null else optInt(name)
}

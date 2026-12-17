package com.example.monitra.api

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

object StreakLencanaParser {

    fun parseStreakLencana(responseBody: String): StreakLencanaData {
        val jsonRoot = JSONObject(responseBody)
        val dataObj = jsonRoot.optJSONObject("data") ?: jsonRoot

        val profil = dataObj.optJSONObject("profil")?.let { p ->
            SantriProfilData(
                id = p.optInt("id", 0),
                nis = p.optString("nis", ""),
                nama = p.optString("nama", ""),
                status = p.optString("status", ""),
                kelas = p.optJSONObject("kelas")?.let { k ->
                    KelasData(
                        id = k.optInt("id", 0),
                        nama = k.optString("nama", ""),
                        tingkat = k.optString("tingkat", "")
                    )
                },
                asrama = p.optJSONObject("asrama")?.let { a ->
                    AsramaData(
                        id = a.optInt("id", 0),
                        nama = a.optString("nama", "")
                    )
                }
            )
        }

        val streakObj = dataObj.optJSONObject("streak") ?: dataObj
        val streak = StreakRingkasan(
            streakSekarang = streakObj.optInt("streak_sekarang", 0),
            streakTerpanjang = streakObj.optInt("streak_terpanjang", 0),
            status = streakObj.optString("status", ""),
            tanggalMulaiStreak = streakObj.optNullableString("tanggal_mulai_streak"),
            keterangan = streakObj.optNullableString("keterangan"),
            pesan = streakObj.optNullableString("pesan")
        )

        val kalenderObj = dataObj.optJSONObject("kalender")
        val bulanLabel = kalenderObj?.optNullableString("bulan_label")
            ?: dataObj.optNullableString("bulan_label")
        val statusKalender = kalenderObj?.optNullableString("status_label")
            ?: dataObj.optNullableString("status_kalender")

        val kalenderArray = kalenderObj?.optJSONArray("hari")
            ?: dataObj.optJSONArray("kalender")
            ?: dataObj.optJSONArray("riwayat_kalender")
            ?: JSONArray()

        val kalenderList = mutableListOf<StreakKalenderItem>()
        for (i in 0 until kalenderArray.length()) {
            val item = kalenderArray.optJSONObject(i) ?: continue
            val tanggal = item.optString("tanggal", "")
            val hari = item.optInt("hari", parseDayFromDate(tanggal))
            val status = item.optString("status", "belum")
            if (hari > 0) {
                kalenderList.add(StreakKalenderItem(tanggal = tanggal, hari = hari, status = status))
            }
        }

        val lencanaArray = dataObj.optJSONArray("lencana")
            ?: dataObj.optJSONArray("badges")
            ?: JSONArray()

        val lencanaList = mutableListOf<LencanaItem>()
        for (i in 0 until lencanaArray.length()) {
            val item = lencanaArray.optJSONObject(i) ?: continue
            lencanaList.add(
                LencanaItem(
                    kode = item.optString("kode", ""),
                    nama = item.optString("nama", ""),
                    targetHari = item.optInt("target_hari", 0),
                    deskripsi = item.optString("deskripsi", ""),
                    terbuka = item.optBoolean("terbuka", item.optBoolean("unlocked", false)),
                    tanggalDiraih = item.optNullableString("tanggal_diraih")
                )
            )
        }

        val resolvedLencana = if (lencanaList.isNotEmpty()) {
            lencanaList
        } else {
            defaultLencanaForStreak(maxOf(streak.streakSekarang, streak.streakTerpanjang))
        }

        return StreakLencanaData(
            profil = profil,
            streak = streak,
            bulanLabel = bulanLabel,
            statusKalender = statusKalender,
            kalender = kalenderList,
            lencana = resolvedLencana
        )
    }

    fun fromRingkasan(ringkasan: WaliSantriRingkasanData): StreakLencanaData {
        val streak = ringkasan.ringkasan.streak
        val maxHari = maxOf(streak.streakSekarang, streak.streakTerpanjang)
        val ym = YearMonth.now()
        val bulanFormat = DateTimeFormatter.ofPattern("MMMM yyyy", Locale("id", "ID"))
        val bulanLabel = "Kalender ${ym.atDay(1).format(bulanFormat)}"
        val statusLabel = when (streak.status.lowercase(Locale.ROOT)) {
            "beku", "frozen" -> "Beku"
            "terpenuhi", "aktif" -> "Terpenuhi"
            else -> if (streak.streakSekarang > 0) "Terpenuhi" else "Belum Terpenuhi"
        }

        return StreakLencanaData(
            profil = ringkasan.profil,
            streak = streak,
            bulanLabel = bulanLabel,
            statusKalender = statusLabel,
            kalender = buildEstimatedCalendar(ym, streak),
            lencana = defaultLencanaForStreak(maxHari)
        )
    }

    private fun buildEstimatedCalendar(ym: YearMonth, streak: StreakRingkasan): List<StreakKalenderItem> {
        val today = LocalDate.now()
        val startStreak = streak.tanggalMulaiStreak?.let { raw ->
            runCatching { LocalDate.parse(raw.take(10)) }.getOrNull()
        }
        val items = mutableListOf<StreakKalenderItem>()
        for (day in 1..ym.lengthOfMonth()) {
            val date = ym.atDay(day)
            val status = when {
                date.isAfter(today) -> "belum"
                date == today && streak.streakSekarang > 0 -> "aktif"
                startStreak != null && !date.isBefore(startStreak) && !date.isAfter(today) -> "terpenuhi"
                else -> "belum"
            }
            items.add(StreakKalenderItem(tanggal = date.toString(), hari = day, status = status))
        }
        return items
    }

    fun defaultLencanaForStreak(maxHari: Int): List<LencanaItem> {
        return listOf(
            LencanaItem(
                kode = "streak_7",
                nama = "7 Hari Istiqamah",
                targetHari = 7,
                deskripsi = "Capai 7 hari Subuh berjamaah berturut-turut",
                terbuka = maxHari >= 7
            ),
            LencanaItem(
                kode = "streak_14",
                nama = "14 Hari Subuh",
                targetHari = 14,
                deskripsi = "Capai 14 hari Subuh berjamaah berturut-turut",
                terbuka = maxHari >= 14
            ),
            LencanaItem(
                kode = "streak_30",
                nama = "30 Hari Penuh",
                targetHari = 30,
                deskripsi = "Capai 30 hari Subuh berjamaah berturut-turut",
                terbuka = maxHari >= 30
            ),
            LencanaItem(
                kode = "streak_60",
                nama = "60 Hari Tekun",
                targetHari = 60,
                deskripsi = "Capai 60 hari Subuh berjamaah",
                terbuka = maxHari >= 60
            ),
            LencanaItem(
                kode = "streak_100",
                nama = "100 Hari Teladan",
                targetHari = 100,
                deskripsi = "Capai 100 hari Subuh berjamaah berturut-turut untuk membuka lencana ini.",
                terbuka = maxHari >= 100
            )
        )
    }

    private fun parseDayFromDate(tanggal: String): Int {
        return runCatching { LocalDate.parse(tanggal.take(10)).dayOfMonth }.getOrDefault(0)
    }

    private fun JSONObject.optNullableString(key: String): String? {
        return if (isNull(key)) null else optString(key).takeIf { it.isNotBlank() }
    }
}

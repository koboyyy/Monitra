package com.example.monitra.api

import org.json.JSONArray
import org.json.JSONObject

object WaliDashboardParser {

    fun parseWaliSantriList(responseBody: String): WaliSantriListResponse {
        val root = JSONObject(responseBody)
        val dataArray = root.optJSONArray("data") ?: JSONArray()
        val santriList = mutableListOf<SantriData>()

        for (i in 0 until dataArray.length()) {
            val obj = dataArray.getJSONObject(i)
            santriList.add(parseSantri(obj))
        }

        val metaObj = root.optJSONObject("meta")
        val meta = if (metaObj != null) {
            PaginationMeta(
                page = metaObj.optInt("page", 1),
                perPage = metaObj.optInt("per_page", santriList.size.coerceAtLeast(20)),
                total = metaObj.optInt("total", santriList.size)
            )
        } else {
            PaginationMeta(page = 1, perPage = 20, total = santriList.size)
        }

        return WaliSantriListResponse(data = santriList, meta = meta)
    }

    fun parseWaliSantriRingkasan(responseBody: String): WaliSantriRingkasanData {
        val root = JSONObject(responseBody)
        val dataObj = root.getJSONObject("data")
        val profilObj = dataObj.getJSONObject("profil")
        val ringkasanObj = dataObj.getJSONObject("ringkasan")

        val profil = SantriProfilData(
            id = profilObj.optInt("id", 0),
            nis = profilObj.optString("nis", ""),
            nama = profilObj.optString("nama", ""),
            status = profilObj.optString("status", "aktif"),
            kelas = profilObj.optJSONObject("kelas")?.let(::parseKelas),
            asrama = profilObj.optJSONObject("asrama")?.let(::parseAsrama)
        )

        val kehadiranObj = ringkasanObj.optJSONObject("kehadiran") ?: JSONObject()
        val kehadiran = KehadiranRingkasan(
            hadir = kehadiranObj.optInt("hadir", 0),
            terlambat = kehadiranObj.optInt("terlambat", 0),
            izin = kehadiranObj.optInt("izin", 0),
            sakit = kehadiranObj.optInt("sakit", 0),
            alpa = kehadiranObj.optInt("alpa", 0),
            totalSesiDicatat = kehadiranObj.optInt("total_sesi_dicatat", 0),
            totalMenitTerlambat = kehadiranObj.optInt("total_menit_terlambat", 0),
            persenHadir = kehadiranObj.optDouble("persen_hadir", 0.0),
            persentase = kehadiranObj.optDouble("persentase", 0.0),
            persenHadir30Hari = kehadiranObj.optDouble("persen_hadir_30_hari", 0.0)
        )

        val pelanggaranObj = ringkasanObj.optJSONObject("pelanggaran") ?: JSONObject()
        val pelanggaran = PelanggaranRingkasan(
            jumlah = pelanggaranObj.optInt("jumlah", 0),
            jumlahPelanggaran = pelanggaranObj.optInt("jumlah_pelanggaran", 0),
            totalPoin = pelanggaranObj.optInt("total_poin", 0),
            perluPembinaan = pelanggaranObj.optBoolean("perlu_pembinaan", false)
        )

        val perizinanObj = ringkasanObj.optJSONObject("perizinan") ?: JSONObject()
        val terbaruObj = perizinanObj.optJSONObject("terbaru")
        val terlambatKembali = if (perizinanObj.has("terlambat_kembali")) {
            perizinanObj.optInt("terlambat_kembali", 0)
        } else {
            perizinanObj.optInt("izin_terlambat_kembali", 0)
        }
        val perizinan = PerizinanRingkasan(
            berjalan = perizinanObj.optInt("berjalan", 0),
            izinAktif = perizinanObj.optInt("izin_aktif", 0),
            terlambatKembali = terlambatKembali,
            terbaru = terbaruObj?.let { PerizinanTerbaru(status = it.optNullableString("status")) }
        )

        val keuanganObj = ringkasanObj.optJSONObject("keuangan") ?: JSONObject()
        val keuangan = KeuanganRingkasan(
            jumlahTagihan = keuanganObj.optInt("jumlah_tagihan", 0),
            totalTagihan = keuanganObj.optLong("total_tagihan", 0L),
            totalTerbayar = keuanganObj.optLong("total_terbayar", 0L),
            sisaTagihan = keuanganObj.optLong("sisa_tagihan", 0L),
            totalTunggakan = keuanganObj.optLong("total_tunggakan", 0L),
            jumlahTunggakan = keuanganObj.optInt("jumlah_tunggakan", 0),
            saldoUangSaku = keuanganObj.optLong("saldo_uang_saku", 0L),
            tagihanBelumLunas = keuanganObj.optJSONObject("tagihan_belum_lunas")?.let(::parseTagihanSummary),
            tunggakan = keuanganObj.optJSONObject("tunggakan")?.let(::parseTagihanSummary)
        )

        val streakObj = ringkasanObj.optJSONObject("streak") ?: JSONObject()
        val streak = StreakRingkasan(
            streakSekarang = streakObj.optInt("streak_sekarang", 0),
            streakTerpanjang = streakObj.optInt("streak_terpanjang", 0),
            status = streakObj.optString("status", ""),
            tanggalMulaiStreak = streakObj.optNullableString("tanggal_mulai_streak"),
            keterangan = streakObj.optNullableString("keterangan"),
            pesan = streakObj.optNullableString("pesan")
        )

        val notifArray = ringkasanObj.optJSONArray("notifikasi_terbaru") ?: JSONArray()
        val notifikasiList = mutableListOf<NotifikasiItem>()
        for (i in 0 until notifArray.length()) {
            val n = notifArray.getJSONObject(i)
            notifikasiList.add(
                NotifikasiItem(
                    id = n.optInt("id", 0),
                    tipe = n.optString("tipe", ""),
                    judul = n.optString("judul", ""),
                    isi = n.optString("isi", ""),
                    refType = n.optNullableString("ref_type"),
                    refId = n.optNullableInt("ref_id"),
                    isRead = n.optBoolean("is_read", false),
                    readAt = n.optNullableString("read_at"),
                    pushStatus = n.optNullableString("push_status"),
                    createdAt = n.optNullableString("created_at")
                )
            )
        }

        return WaliSantriRingkasanData(
            profil = profil,
            ringkasan = SantriRingkasanDetail(
                kehadiran = kehadiran,
                pelanggaran = pelanggaran,
                perizinan = perizinan,
                keuangan = keuangan,
                streak = streak,
                notifikasiTerbaru = notifikasiList
            )
        )
    }

    private fun parseSantri(obj: JSONObject): SantriData {
        return SantriData(
            id = obj.optInt("id", 0),
            nis = obj.optString("nis", ""),
            nama = obj.optString("nama", ""),
            jenisKelamin = obj.optNullableString("jenis_kelamin"),
            tempatLahir = obj.optNullableString("tempat_lahir"),
            tglLahir = obj.optNullableString("tgl_lahir"),
            alamat = obj.optNullableString("alamat"),
            kelasId = obj.optNullableInt("kelas_id"),
            kelas = obj.optJSONObject("kelas")?.let(::parseKelas),
            asramaId = obj.optNullableInt("asrama_id"),
            asrama = obj.optJSONObject("asrama")?.let(::parseAsrama),
            waliId = obj.optNullableInt("wali_id"),
            wali = obj.optJSONObject("wali")?.let { w ->
                WaliInfoData(
                    id = w.optInt("id", 0),
                    nama = w.optString("nama", ""),
                    noHp = w.optNullableString("no_hp")
                )
            },
            tglMasuk = obj.optNullableString("tgl_masuk"),
            status = obj.optString("status", "aktif"),
            fotoPath = obj.optNullableString("foto_path"),
            createdAt = obj.optNullableString("created_at"),
            updatedAt = obj.optNullableString("updated_at")
        )
    }

    private fun parseKelas(obj: JSONObject): KelasData = KelasData(
        id = obj.optInt("id", 0),
        nama = obj.optString("nama", ""),
        tingkat = obj.optString("tingkat", "")
    )

    private fun parseAsrama(obj: JSONObject): AsramaData = AsramaData(
        id = obj.optInt("id", 0),
        nama = obj.optString("nama", "")
    )

    private fun parseTagihanSummary(obj: JSONObject): TagihanSummary = TagihanSummary(
        jumlah = obj.optInt("jumlah", 0),
        totalSisa = obj.optLong("total_sisa", 0L)
    )

    private fun JSONObject.optNullableString(key: String): String? =
        if (!has(key) || isNull(key)) null else optString(key)

    private fun JSONObject.optNullableInt(key: String): Int? =
        if (!has(key) || isNull(key)) null else optInt(key)
}

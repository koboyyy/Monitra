package com.example.monitra.api

data class UserData(
    val id: Int,
    val name: String,
    val username: String,
    val email: String?,
    val phone: String?,
    val role: String,
    val isActive: Boolean = true,
    val mustChangePassword: Boolean = false
)

data class LoginResponseData(
    val accessToken: String,
    val refreshToken: String,
    val expiresIn: Int,
    val user: UserData
)

data class RegisterResponseData(
    val message: String,
    val user: UserData? = null
)

data class ErrorDetail(
    val field: String,
    val message: String
)

data class ApiError(
    val code: String,
    val message: String,
    val details: List<ErrorDetail> = emptyList()
)

sealed class ApiResult<out T> {
    data class Success<out T>(val data: T) : ApiResult<T>()
    data class Error(val error: ApiError) : ApiResult<Nothing>()
}

data class PaginationMeta(
    val page: Int,
    val perPage: Int,
    val total: Int
)

data class KelasData(
    val id: Int,
    val nama: String,
    val tingkat: String
)

data class AsramaData(
    val id: Int,
    val nama: String
)

data class WaliInfoData(
    val id: Int,
    val nama: String,
    val noHp: String?
)

data class SantriData(
    val id: Int,
    val nis: String,
    val nama: String,
    val jenisKelamin: String?,
    val tempatLahir: String?,
    val tglLahir: String?,
    val alamat: String?,
    val kelasId: Int?,
    val kelas: KelasData?,
    val asramaId: Int?,
    val asrama: AsramaData?,
    val waliId: Int?,
    val wali: WaliInfoData?,
    val tglMasuk: String?,
    val status: String,
    val fotoPath: String?,
    val createdAt: String?,
    val updatedAt: String?
)

data class WaliSantriListResponse(
    val data: List<SantriData>,
    val meta: PaginationMeta
)

data class SantriProfilData(
    val id: Int,
    val nis: String,
    val nama: String,
    val status: String,
    val kelas: KelasData?,
    val asrama: AsramaData?
)

data class KehadiranRingkasan(
    val hadir: Int,
    val terlambat: Int,
    val izin: Int,
    val sakit: Int,
    val alpa: Int,
    val totalSesiDicatat: Int,
    val totalMenitTerlambat: Int,
    val persenHadir: Double,
    val persentase: Double,
    val persenHadir30Hari: Double
)

data class PelanggaranRingkasan(
    val jumlah: Int,
    val jumlahPelanggaran: Int,
    val totalPoin: Int,
    val perluPembinaan: Boolean
)

data class PerizinanTerbaru(
    val status: String?
)

data class PerizinanRingkasan(
    val berjalan: Int,
    val izinAktif: Int,
    val terlambatKembali: Int,
    val terbaru: PerizinanTerbaru?
)

data class TagihanSummary(
    val jumlah: Int,
    val totalSisa: Long
)

data class KeuanganRingkasan(
    val jumlahTagihan: Int,
    val totalTagihan: Long,
    val totalTerbayar: Long,
    val sisaTagihan: Long,
    val totalTunggakan: Long,
    val jumlahTunggakan: Int,
    val saldoUangSaku: Long,
    val tagihanBelumLunas: TagihanSummary?,
    val tunggakan: TagihanSummary?
)

data class StreakRingkasan(
    val streakSekarang: Int,
    val streakTerpanjang: Int,
    val status: String,
    val tanggalMulaiStreak: String?,
    val keterangan: String?,
    val pesan: String?
)

data class StreakKalenderItem(
    val tanggal: String,
    val hari: Int,
    val status: String
)

data class LencanaItem(
    val kode: String,
    val nama: String,
    val targetHari: Int,
    val deskripsi: String,
    val terbuka: Boolean,
    val tanggalDiraih: String? = null
)

data class StreakLencanaData(
    val profil: SantriProfilData?,
    val streak: StreakRingkasan,
    val bulanLabel: String?,
    val statusKalender: String?,
    val kalender: List<StreakKalenderItem>,
    val lencana: List<LencanaItem>
)

data class NotifikasiItem(
    val id: Int,
    val tipe: String,
    val judul: String,
    val isi: String,
    val refType: String?,
    val refId: Int?,
    val isRead: Boolean,
    val readAt: String?,
    val pushStatus: String?,
    val createdAt: String?
)

data class NotifikasiListResponse(
    val data: List<NotifikasiItem>,
    val meta: PaginationMeta
)

data class TagihanItem(
    val id: Int,
    val santriId: Int,
    val jenisTagihanId: Int?,
    val jenisTagihanNama: String?,
    val periode: String?,
    val nominal: Long,
    val totalTerbayar: Long,
    val sisa: Long,
    val jatuhTempo: String?,
    val status: String,
    val keterangan: String?
)

data class TagihanListResponse(
    val data: List<TagihanItem>,
    val meta: PaginationMeta,
    val totalSisa: Long = 0L
)

data class QrisRequest(
    val id: Int,
    val reference: String,
    val tagihanId: Int,
    val santriId: Int,
    val jumlah: Long,
    val status: String,
    val mode: String,
    val qrPayload: String,
    val expiresAt: String?,
    val paidAt: String?,
    val pembayaranId: Int?
)

data class SantriRingkasanDetail(
    val kehadiran: KehadiranRingkasan,
    val pelanggaran: PelanggaranRingkasan,
    val perizinan: PerizinanRingkasan,
    val keuangan: KeuanganRingkasan,
    val streak: StreakRingkasan,
    val notifikasiTerbaru: List<NotifikasiItem>
)

data class WaliSantriRingkasanData(
    val profil: SantriProfilData,
    val ringkasan: SantriRingkasanDetail
)

data class WaliDashboardData(
    val santriList: List<SantriData>,
    val ringkasanBySantriId: Map<Int, WaliSantriRingkasanData>,
    val ringkasanErrorsBySantriId: Map<Int, ApiError> = emptyMap()
)

data class RaporMingguanItem(
    val id: Int,
    val santriId: Int,
    val santriNama: String,
    val santriNis: String,
    val kelasNama: String?,
    val asramaNama: String?,
    val periodeMulai: String?,
    val periodeSelesai: String?,
    val status: String,
    val skorKarakter: Double,
    val kategori: String?,
    val skorIbadah: Double?,
    val skorKehadiran: Double?,
    val skorTahfidz: Double?,
    val skorDisiplin: Double?,
    val catatanUstadz: String?,
    val pesanPembuka: String?,
    val terkirimAt: String?,
    val createdAt: String?
)

data class RaporPilarDetail(
    val nama: String,
    val skor: Double?,
    val bobot: Int? = null,
    val keterangan: String? = null
)

data class RaporDetailData(
    val rapor: RaporMingguanItem,
    val ibadah: RaporPilarDetail,
    val kehadiran: RaporPilarDetail,
    val tahfidz: RaporPilarDetail,
    val disiplin: RaporPilarDetail,
    val saranWali: String? = null,
    val ringkasanHadir: Int? = null,
    val ringkasanTerlambat: Int? = null,
    val ringkasanIzin: Int? = null,
    val ringkasanSakit: Int? = null,
    val ringkasanAlpa: Int? = null,
    val jumlahPelanggaran: Int? = null,
    val totalPoinPelanggaran: Int? = null
)

data class RaporListResponse(
    val data: List<RaporMingguanItem>,
    val meta: PaginationMeta
)

data class RaporActionResponse(
    val message: String,
    val rapor: RaporMingguanItem? = null
)

data class PengaturanRaporData(
    val hari: Int,
    val jam: String,
    val pesanPembuka: String,
    val siapkanJamSebelum: Int
)

data class PerizinanItem(
    val id: Int,
    val kodeIzin: String,
    val santriId: Int,
    val santriNama: String,
    val santriNis: String?,
    val kelasNama: String?,
    val asramaNama: String?,
    val jenisIzin: String,
    val waktuMulai: String,
    val waktuSelesai: String,
    val durasiLabel: String?,
    val alasan: String,
    val lampiranNama: String?,
    val lampiranUrl: String?,
    val status: String,
    val diajukanAt: String?,
    val diajukanOleh: String?,
    val diprosesOleh: String?,
    val diprosesAt: String?,
    val catatanUstadz: String?
)

data class PerizinanListResponse(
    val data: List<PerizinanItem>,
    val meta: PaginationMeta
)

data class PerizinanActionResponse(
    val message: String,
    val perizinan: PerizinanItem? = null
)

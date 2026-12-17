package com.example.monitra.api

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Authenticator
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

object ApiClient {

    private const val TAG = "ApiClient"
    // Gunakan 127.0.0.1 dengan `adb reverse tcp:8000 tcp:8000` (berlaku untuk emulator maupun HP fisik via USB)
    private const val BASE_URL = "http://127.0.0.1:8000/api/v1"
    private const val GET_CACHE_TTL_MS = 60_000L
    private const val GET_CACHE_MAX_ENTRIES = 100
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val cacheLock = Any()
    private val getResponseCache = LinkedHashMap<GetCacheKey, CachedGet>(16, 0.75f, true)
    private val inFlightGetRequests = mutableMapOf<GetCacheKey, InFlightGet>()
    private var getCacheGeneration = 0L

    private data class GetCacheKey(val url: String, val accessToken: String)
    private data class CachedGet(val value: Any, val expiresAt: Long)
    private data class InFlightGet(
        val generation: Long,
        val callbacks: MutableList<(ApiResult<Any>) -> Unit>
    )

    private val client: OkHttpClient by lazy {
        val logging = HttpLoggingInterceptor { message -> Log.d(TAG, message) }.apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        OkHttpClient.Builder()
            .addInterceptor(logging)
            .authenticator(Authenticator { _, response ->
                if (response.request.url.encodedPath.endsWith("/auth/refresh") ||
                    responseCount(response) >= 2
                ) {
                    return@Authenticator null
                }

                val failedAuthorization = response.request.header("Authorization")
                val refreshedToken = refreshAccessToken(failedAuthorization) ?: return@Authenticator null
                response.request.newBuilder()
                    .header("Authorization", "Bearer $refreshedToken")
                    .build()
            })
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private val refreshLock = Any()

    fun clearCache() {
        synchronized(cacheLock) {
            getResponseCache.clear()
            getCacheGeneration++
        }
    }

    private fun refreshAccessToken(failedAuthorization: String?): String? = synchronized(refreshLock) {
        val currentAccessToken = TokenStore.getAccessToken()
        if (!currentAccessToken.isNullOrBlank() &&
            failedAuthorization != "Bearer $currentAccessToken"
        ) {
            return@synchronized currentAccessToken
        }

        val refreshToken = TokenStore.getRefreshToken()
        if (refreshToken.isNullOrBlank()) {
            return@synchronized null
        }

        val request = Request.Builder()
            .url("$BASE_URL/auth/refresh")
            .header("Authorization", "Bearer $refreshToken")
            .header("Accept", "application/json")
            .post(ByteArray(0).toRequestBody(null))
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val responseBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    if (response.code == 401 || response.code == 403) {
                        TokenStore.clearAuthentication()
                    }
                    Log.w(TAG, "Token refresh failed with HTTP ${response.code}")
                    return@synchronized null
                }

                val jsonRoot = JSONObject(responseBody)
                val data = jsonRoot.optJSONObject("data") ?: jsonRoot
                val accessToken = data.optString("access_token", "")
                if (accessToken.isBlank()) {
                    Log.e(TAG, "Token refresh response did not contain an access token")
                    return@synchronized null
                }

                val newRefreshToken = data.optString("refresh_token", refreshToken)
                val expiresIn = data.optInt("expires_in", 900)
                TokenStore.saveTokens(accessToken, newRefreshToken, expiresIn)
                accessToken
            }
        } catch (e: IOException) {
            Log.e(TAG, "Token refresh request failed", e)
            null
        } catch (e: Exception) {
            Log.e(TAG, "Failed parsing token refresh response", e)
            null
        }
    }

    private fun responseCount(response: Response): Int {
        var count = 1
        var priorResponse = response.priorResponse
        while (priorResponse != null) {
            count++
            priorResponse = priorResponse.priorResponse
        }
        return count
    }

    fun registerDeviceToken(token: String, callback: (ApiResult<Boolean>) -> Unit) {
        val accessToken = TokenStore.getAccessToken()
        if (accessToken.isNullOrBlank()) {
            mainHandler.post {
                callback(
                    ApiResult.Error(
                        ApiError(
                            code = "UNAUTHENTICATED",
                            message = "Sesi login tidak tersedia untuk mendaftarkan perangkat."
                        )
                    )
                )
            }
            return
        }

        val body = JSONObject().apply {
            put("token", token)
            put("platform", "android")
        }.toString().toRequestBody(JSON_MEDIA_TYPE)

        enqueueAuthorizedRequest(
            method = "POST",
            url = "$BASE_URL/device-token",
            accessToken = accessToken,
            body = body,
            parser = { response ->
                JSONObject(response).getJSONObject("data").getBoolean("registered")
            },
            callback = callback
        )
    }

    fun getNotifications(
        accessToken: String,
        page: Int = 1,
        perPage: Int = 100,
        callback: (ApiResult<NotifikasiListResponse>) -> Unit
    ) {
        val url = "$BASE_URL/notifikasi?page=$page&per_page=$perPage"
        enqueueAuthorizedGet(url, accessToken, NotificationParser::parseList, callback)
    }

    fun markNotificationRead(
        accessToken: String,
        notificationId: Int,
        callback: (ApiResult<NotifikasiItem>) -> Unit
    ) {
        val url = "$BASE_URL/notifikasi/$notificationId/read"
        val body = ByteArray(0).toRequestBody(null)
        enqueueAuthorizedRequest(
            method = "PATCH",
            url = url,
            accessToken = accessToken,
            body = body,
            parser = NotificationParser::parseItem,
            callback = callback
        )
    }

    fun markAllNotificationsRead(
        accessToken: String,
        callback: (ApiResult<Int>) -> Unit
    ) {
        val body = ByteArray(0).toRequestBody(null)
        enqueueAuthorizedRequest(
            method = "POST",
            url = "$BASE_URL/notifikasi/read-all",
            accessToken = accessToken,
            body = body,
            parser = { response ->
                JSONObject(response).getJSONObject("data").getInt("updated")
            },
            callback = callback
        )
    }

    fun login(
        usernameOrEmail: String,
        pass: String,
        callback: (ApiResult<LoginResponseData>) -> Unit
    ) {
        val jsonBody = JSONObject().apply {
            put("username", usernameOrEmail)
            put("password", pass)
        }

        val request = Request.Builder()
            .url("$BASE_URL/auth/login")
            .header("Accept", "application/json")
            .post(jsonBody.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                mainHandler.post {
                    callback(ApiResult.Error(buildNetworkError(call, e)))
                }
            }

            override fun onResponse(call: Call, response: Response) {
                val responseBodyStr = response.body?.string() ?: ""
                mainHandler.post {
                    if (response.isSuccessful) {
                        try {
                            val jsonRoot = JSONObject(responseBodyStr)
                            val dataObj = jsonRoot.getJSONObject("data")
                            val userObj = dataObj.getJSONObject("user")

                            val user = UserData(
                                id = userObj.optInt("id", 0),
                                name = userObj.optString("name", ""),
                                username = userObj.optString("username", ""),
                                email = if (userObj.isNull("email")) null else userObj.optString("email"),
                                phone = if (userObj.isNull("phone")) null else userObj.optString("phone"),
                                role = userObj.optString("role", "wali"),
                                isActive = userObj.optBoolean("is_active", true),
                                mustChangePassword = userObj.optBoolean("must_change_password", false)
                            )

                            val loginData = LoginResponseData(
                                accessToken = dataObj.optString("access_token", ""),
                                refreshToken = dataObj.optString("refresh_token", ""),
                                expiresIn = dataObj.optInt("expires_in", 900),
                                user = user
                            )

                            callback(ApiResult.Success(loginData))
                        } catch (e: Exception) {
                            callback(
                                ApiResult.Error(
                                    ApiError(
                                        code = "PARSE_ERROR",
                                        message = "Format respon dari server tidak sesuai."
                                    )
                                )
                            )
                        }
                    } else {
                        val parsedError = parseErrorResponse(responseBodyStr, response.code)
                        callback(ApiResult.Error(parsedError))
                    }
                }
            }
        })
    }

    fun register(
        nama: String,
        nis: String,
        wa: String,
        email: String,
        pass: String,
        callback: (ApiResult<RegisterResponseData>) -> Unit
    ) {
        val jsonBody = JSONObject().apply {
            put("name", nama)
            put("nis", nis)
            put("phone", wa)
            put("email", email)
            put("password", pass)
            put("role", "wali")
        }

        val request = Request.Builder()
            .url("$BASE_URL/auth/register")
            .header("Accept", "application/json")
            .post(jsonBody.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                mainHandler.post {
                    callback(ApiResult.Error(buildNetworkError(call, e)))
                }
            }

            override fun onResponse(call: Call, response: Response) {
                val responseBodyStr = response.body?.string() ?: ""
                mainHandler.post {
                    if (response.isSuccessful) {
                        try {
                            val jsonRoot = JSONObject(responseBodyStr)
                            val msg = jsonRoot.optJSONObject("data")?.optString("message")
                                ?: jsonRoot.optString("message", "Pendaftaran akun berhasil.")

                            callback(
                                ApiResult.Success(
                                    RegisterResponseData(message = msg)
                                )
                            )
                        } catch (e: Exception) {
                            callback(
                                ApiResult.Success(
                                    RegisterResponseData(message = "Pendaftaran akun berhasil dikirim.")
                                )
                            )
                        }
                    } else {
                        val parsedError = parseErrorResponse(responseBodyStr, response.code)
                        callback(ApiResult.Error(parsedError))
                    }
                }
            }
        })
    }

    fun getWaliSantri(
        accessToken: String,
        page: Int = 1,
        perPage: Int = 20,
        callback: (ApiResult<WaliSantriListResponse>) -> Unit
    ) {
        val url = "$BASE_URL/wali/santri?page=$page&per_page=$perPage"
        enqueueAuthorizedGet(url, accessToken, WaliDashboardParser::parseWaliSantriList, callback)
    }

    fun getAllWaliSantri(
        accessToken: String,
        perPage: Int = 20,
        callback: (ApiResult<List<SantriData>>) -> Unit
    ) {
        val accumulated = mutableListOf<SantriData>()

        fun fetchPage(page: Int) {
            getWaliSantri(accessToken, page = page, perPage = perPage) { result ->
                when (result) {
                    is ApiResult.Error -> callback(result)
                    is ApiResult.Success -> {
                        val pageData = result.data.data
                        accumulated.addAll(pageData)
                        val total = result.data.meta.total
                        if (accumulated.size < total && pageData.isNotEmpty()) {
                            fetchPage(page + 1)
                        } else {
                            callback(ApiResult.Success(accumulated.toList()))
                        }
                    }
                }
            }
        }

        fetchPage(1)
    }

    fun getWaliSantriRingkasan(
        accessToken: String,
        santriId: Int,
        callback: (ApiResult<WaliSantriRingkasanData>) -> Unit
    ) {
        val url = "$BASE_URL/wali/santri/$santriId/ringkasan"
        enqueueAuthorizedGet(url, accessToken, WaliDashboardParser::parseWaliSantriRingkasan, callback)
    }

    fun getWaliSantriStreak(
        accessToken: String,
        santriId: Int,
        callback: (ApiResult<StreakLencanaData>) -> Unit
    ) {
        val url = "$BASE_URL/wali/santri/$santriId/streak"
        enqueueAuthorizedGet(url, accessToken, StreakLencanaParser::parseStreakLencana, callback)
    }

    fun getWaliSantriTagihan(
        accessToken: String,
        santriId: Int,
        page: Int = 1,
        perPage: Int = 100,
        callback: (ApiResult<TagihanListResponse>) -> Unit
    ) {
        val url = "$BASE_URL/wali/santri/$santriId/tagihan?page=$page&per_page=$perPage"
        enqueueAuthorizedGet(url, accessToken, TagihanParser::parseList, callback)
    }

    fun createWaliQrisRequest(
        accessToken: String,
        santriId: Int,
        tagihanId: Int,
        jumlah: Long,
        idempotencyKey: String,
        callback: (ApiResult<QrisRequest>) -> Unit
    ) {
        val body = JSONObject().put("jumlah", jumlah).toString().toRequestBody(JSON_MEDIA_TYPE)
        enqueueAuthorizedRequest(
            method = "POST",
            url = "$BASE_URL/wali/santri/$santriId/tagihan/$tagihanId/qris",
            accessToken = accessToken,
            body = body,
            parser = QrisParser::parse,
            callback = callback,
            idempotencyKey = idempotencyKey
        )
    }

    fun getWaliQrisRequest(
        accessToken: String,
        santriId: Int,
        qrisId: Int,
        callback: (ApiResult<QrisRequest>) -> Unit
    ) {
        val url = "$BASE_URL/wali/santri/$santriId/qris/$qrisId"
        enqueueAuthorizedRequest(
            method = "GET",
            url = url,
            accessToken = accessToken,
            body = null,
            parser = QrisParser::parse,
            callback = callback
        )
    }

    fun simulateWaliQrisPayment(
        accessToken: String,
        santriId: Int,
        qrisId: Int,
        idempotencyKey: String,
        callback: (ApiResult<QrisRequest>) -> Unit
    ) {
        val url = "$BASE_URL/wali/santri/$santriId/qris/$qrisId/simulasi-bayar"
        enqueueAuthorizedRequest(
            method = "POST",
            url = url,
            accessToken = accessToken,
            body = ByteArray(0).toRequestBody(null),
            parser = QrisParser::parse,
            callback = callback,
            idempotencyKey = idempotencyKey
        )
    }

    fun getStaffTagihan(
        accessToken: String,
        santriId: Int? = null,
        page: Int = 1,
        perPage: Int = 100,
        callback: (ApiResult<TagihanListResponse>) -> Unit
    ) {
        val urlBuilder = "$BASE_URL/tagihan".toHttpUrl().newBuilder()
            .addQueryParameter("page", page.toString())
            .addQueryParameter("per_page", perPage.toString())
        if (santriId != null) {
            urlBuilder.addQueryParameter("santri_id", santriId.toString())
        }
        enqueueAuthorizedGet(urlBuilder.build().toString(), accessToken, TagihanParser::parseList, callback)
    }

    fun getWaliDashboard(
        accessToken: String,
        callback: (ApiResult<WaliDashboardData>) -> Unit
    ) {
        getAllWaliSantri(accessToken) { listResult ->
            when (listResult) {
                is ApiResult.Error -> callback(listResult)
                is ApiResult.Success -> {
                    val santriList = listResult.data
                    if (santriList.isEmpty()) {
                        callback(ApiResult.Success(WaliDashboardData(emptyList(), emptyMap())))
                        return@getAllWaliSantri
                    }

                    val ringkasanMap = ConcurrentHashMap<Int, WaliSantriRingkasanData>()
                    val errorMap = ConcurrentHashMap<Int, ApiError>()
                    val remaining = AtomicInteger(santriList.size)

                    santriList.forEach { santri ->
                        getWaliSantriRingkasan(accessToken, santri.id) { ringkasanResult ->
                            when (ringkasanResult) {
                                is ApiResult.Success -> ringkasanMap[santri.id] = ringkasanResult.data
                                is ApiResult.Error -> errorMap[santri.id] = ringkasanResult.error
                            }
                            if (remaining.decrementAndGet() == 0) {
                                if (ringkasanMap.isEmpty() && errorMap.isNotEmpty()) {
                                    val firstError = errorMap.values.first()
                                    callback(ApiResult.Error(firstError))
                                } else {
                                    callback(
                                        ApiResult.Success(
                                            WaliDashboardData(
                                                santriList = santriList,
                                                ringkasanBySantriId = ringkasanMap.toMap(),
                                                ringkasanErrorsBySantriId = errorMap.toMap()
                                            )
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // ==================== Rapor Mingguan (Pengurus/Ustadz/Admin) ====================

    fun getRaporMingguanList(
        accessToken: String,
        kelasId: Int? = null,
        status: String? = null,
        periodeSelesai: String? = null,
        page: Int? = null,
        perPage: Int? = null,
        callback: (ApiResult<RaporListResponse>) -> Unit
    ) {
        val urlBuilder = "$BASE_URL/rapor-mingguan".toHttpUrl().newBuilder()
        if (kelasId != null) urlBuilder.addQueryParameter("kelas_id", kelasId.toString())
        if (!status.isNullOrBlank()) urlBuilder.addQueryParameter("status", status)
        if (!periodeSelesai.isNullOrBlank()) urlBuilder.addQueryParameter("periode_selesai", periodeSelesai)
        if (page != null) urlBuilder.addQueryParameter("page", page.toString())
        if (perPage != null) urlBuilder.addQueryParameter("per_page", perPage.toString())

        enqueueAuthorizedGet(urlBuilder.build().toString(), accessToken, RaporParser::parseRaporList, callback)
    }

    fun getRaporMingguanDetail(
        accessToken: String,
        raporId: Int,
        callback: (ApiResult<RaporDetailData>) -> Unit
    ) {
        val url = "$BASE_URL/rapor-mingguan/$raporId"
        enqueueAuthorizedGet(url, accessToken, RaporParser::parseRaporDetail, callback)
    }

    fun simpanCatatanRapor(
        accessToken: String,
        raporId: Int,
        catatanUstadz: String,
        callback: (ApiResult<RaporActionResponse>) -> Unit
    ) {
        val url = "$BASE_URL/rapor-mingguan/$raporId/catatan"
        val body = JSONObject().apply {
            put("catatan_ustadz", catatanUstadz)
        }.toString().toRequestBody(JSON_MEDIA_TYPE)
        enqueueAuthorizedRequest("PUT", url, accessToken, body, RaporParser::parseRaporAction, callback)
    }

    fun tandaiRaporSiap(
        accessToken: String,
        raporId: Int,
        callback: (ApiResult<RaporActionResponse>) -> Unit
    ) {
        val url = "$BASE_URL/rapor-mingguan/$raporId/siap"
        enqueueAuthorizedRequest(
            "POST",
            url,
            accessToken,
            "".toRequestBody(null),
            RaporParser::parseRaporAction,
            callback
        )
    }

    fun kirimRapor(
        accessToken: String,
        raporId: Int,
        callback: (ApiResult<RaporActionResponse>) -> Unit
    ) {
        val url = "$BASE_URL/rapor-mingguan/$raporId/kirim"
        enqueueAuthorizedRequest(
            "POST",
            url,
            accessToken,
            "".toRequestBody(null),
            RaporParser::parseRaporAction,
            callback
        )
    }

    fun kirimUlangRapor(
        accessToken: String,
        raporId: Int,
        callback: (ApiResult<RaporActionResponse>) -> Unit
    ) {
        val url = "$BASE_URL/rapor-mingguan/$raporId/kirim-ulang"
        enqueueAuthorizedRequest(
            "POST",
            url,
            accessToken,
            "".toRequestBody(null),
            RaporParser::parseRaporAction,
            callback
        )
    }

    fun downloadRaporPengurusPdf(
        accessToken: String,
        raporId: Int,
        destFile: File,
        callback: (ApiResult<File>) -> Unit
    ) {
        val url = "$BASE_URL/rapor-mingguan/$raporId/pdf"
        downloadAuthorizedPdf(url, accessToken, destFile, callback)
    }

    // ==================== Rapor Wali ====================

    fun getWaliSantriRaporList(
        accessToken: String,
        santriId: Int,
        callback: (ApiResult<RaporListResponse>) -> Unit
    ) {
        val url = "$BASE_URL/wali/santri/$santriId/rapor"
        enqueueAuthorizedGet(url, accessToken, RaporParser::parseRaporList, callback)
    }

    fun getWaliSantriRaporDetail(
        accessToken: String,
        santriId: Int,
        raporId: Int,
        callback: (ApiResult<RaporDetailData>) -> Unit
    ) {
        val url = "$BASE_URL/wali/santri/$santriId/rapor/$raporId"
        enqueueAuthorizedGet(url, accessToken, RaporParser::parseRaporDetail, callback)
    }

    fun downloadWaliSantriRaporPdf(
        accessToken: String,
        santriId: Int,
        raporId: Int,
        destFile: File,
        callback: (ApiResult<File>) -> Unit
    ) {
        val url = "$BASE_URL/wali/santri/$santriId/rapor/$raporId/pdf"
        downloadAuthorizedPdf(url, accessToken, destFile, callback)
    }

    // ==================== Pengaturan Rapor (Admin) ====================

    fun getPengaturanRapor(
        accessToken: String,
        callback: (ApiResult<PengaturanRaporData>) -> Unit
    ) {
        val url = "$BASE_URL/pengaturan/rapor"
        enqueueAuthorizedGet(url, accessToken, RaporParser::parsePengaturanRapor, callback)
    }

    fun updatePengaturanRapor(
        accessToken: String,
        hari: Int,
        jam: String,
        pesanPembuka: String,
        siapkanJamSebelum: Int,
        callback: (ApiResult<PengaturanRaporData>) -> Unit
    ) {
        val url = "$BASE_URL/pengaturan/rapor"
        val body = JSONObject().apply {
            put("hari", hari)
            put("jam", jam)
            put("pesan_pembuka", pesanPembuka)
            put("siapkan_jam_sebelum", siapkanJamSebelum)
        }.toString().toRequestBody(JSON_MEDIA_TYPE)
        enqueueAuthorizedRequest("PUT", url, accessToken, body, RaporParser::parsePengaturanRapor, callback)
    }

    // ==================== Perizinan (Wali - FR-05) ====================

    fun getWaliSantriPerizinanList(
        accessToken: String,
        santriId: Int,
        status: String? = null,
        page: Int = 1,
        perPage: Int = 20,
        callback: (ApiResult<PerizinanListResponse>) -> Unit
    ) {
        val urlBuilder = "$BASE_URL/wali/santri/$santriId/perizinan".toHttpUrl().newBuilder()
        if (!status.isNullOrBlank()) urlBuilder.addQueryParameter("status", status)
        urlBuilder.addQueryParameter("page", page.toString())
        urlBuilder.addQueryParameter("per_page", perPage.toString())
        enqueueAuthorizedGet(urlBuilder.build().toString(), accessToken, PerizinanParser::parsePerizinanList, callback)
    }

    fun getAllWaliPerizinan(
        accessToken: String,
        status: String? = null,
        callback: (ApiResult<List<PerizinanItem>>) -> Unit
    ) {
        getAllWaliSantri(accessToken) { santriResult ->
            when (santriResult) {
                is ApiResult.Error -> callback(santriResult)
                is ApiResult.Success -> {
                    val santriList = santriResult.data
                    if (santriList.isEmpty()) {
                        callback(ApiResult.Success(emptyList()))
                        return@getAllWaliSantri
                    }

                    val collected = ConcurrentHashMap<Int, List<PerizinanItem>>()
                    val errors = ConcurrentHashMap<Int, ApiError>()
                    val remaining = AtomicInteger(santriList.size)

                    santriList.forEach { santri ->
                        getWaliSantriPerizinanList(
                            accessToken = accessToken,
                            santriId = santri.id,
                            status = status,
                            page = 1,
                            perPage = 50
                        ) { res ->
                            when (res) {
                                is ApiResult.Success -> {
                                    val enriched = res.data.data.map { item ->
                                        item.copy(
                                            santriId = if (item.santriId > 0) item.santriId else santri.id,
                                            santriNama = if (item.santriNama == "Santri" || item.santriNama.isBlank()) santri.nama else item.santriNama,
                                            santriNis = item.santriNis ?: santri.nis,
                                            kelasNama = item.kelasNama ?: santri.kelas?.nama,
                                            asramaNama = item.asramaNama ?: santri.asrama?.nama
                                        )
                                    }
                                    collected[santri.id] = enriched
                                }
                                is ApiResult.Error -> errors[santri.id] = res.error
                            }

                            if (remaining.decrementAndGet() == 0) {
                                if (collected.isEmpty() && errors.isNotEmpty()) {
                                    callback(ApiResult.Error(errors.values.first()))
                                } else {
                                    val merged = collected.values.flatten().sortedByDescending { it.id }
                                    callback(ApiResult.Success(merged))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    fun getWaliPerizinanDetail(
        accessToken: String,
        santriId: Int,
        perizinanId: Int,
        callback: (ApiResult<PerizinanItem>) -> Unit
    ) {
        val url = "$BASE_URL/wali/santri/$santriId/perizinan/$perizinanId"
        enqueueAuthorizedGet(url, accessToken, PerizinanParser::parsePerizinanDetail, callback)
    }

    fun createWaliPerizinan(
        accessToken: String,
        santriId: Int,
        jenis: String,
        mulaiPada: String,
        selesaiPada: String,
        alasan: String,
        lampiranFile: File? = null,
        lampiranMimeType: String? = null,
        callback: (ApiResult<PerizinanActionResponse>) -> Unit
    ) {
        val url = "$BASE_URL/wali/santri/$santriId/perizinan"
        val body = buildPerizinanBody(
            jenis = jenis,
            mulaiPada = mulaiPada,
            selesaiPada = selesaiPada,
            alasan = alasan,
            lampiranFile = lampiranFile,
            lampiranMimeType = lampiranMimeType
        )
        enqueueAuthorizedRequest(
            method = "POST",
            url = url,
            accessToken = accessToken,
            body = body,
            parser = PerizinanParser::parsePerizinanAction,
            callback = callback,
            idempotencyKey = UUID.randomUUID().toString()
        )
    }

    fun updateWaliPerizinan(
        accessToken: String,
        santriId: Int,
        perizinanId: Int,
        jenis: String,
        mulaiPada: String,
        selesaiPada: String,
        alasan: String,
        lampiranFile: File? = null,
        lampiranMimeType: String? = null,
        callback: (ApiResult<PerizinanActionResponse>) -> Unit
    ) {
        val url = "$BASE_URL/wali/santri/$santriId/perizinan/$perizinanId"
        val body = buildPerizinanBody(
            jenis = jenis,
            mulaiPada = mulaiPada,
            selesaiPada = selesaiPada,
            alasan = alasan,
            lampiranFile = lampiranFile,
            lampiranMimeType = lampiranMimeType
        )
        enqueueAuthorizedRequest("PUT", url, accessToken, body, PerizinanParser::parsePerizinanAction, callback)
    }

    fun deleteWaliPerizinan(
        accessToken: String,
        santriId: Int,
        perizinanId: Int,
        callback: (ApiResult<PerizinanActionResponse>) -> Unit
    ) {
        val url = "$BASE_URL/wali/santri/$santriId/perizinan/$perizinanId"
        enqueueAuthorizedRequest(
            "DELETE",
            url,
            accessToken,
            "".toRequestBody(null),
            PerizinanParser::parsePerizinanAction,
            callback
        )
    }

    private fun buildPerizinanBody(
        jenis: String,
        mulaiPada: String,
        selesaiPada: String,
        alasan: String,
        lampiranFile: File?,
        lampiranMimeType: String?
    ): RequestBody {
        if (lampiranFile != null && lampiranFile.exists()) {
            val mediaType = (lampiranMimeType ?: "application/octet-stream").toMediaType()
            return MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("jenis", jenis)
                .addFormDataPart("mulai_pada", mulaiPada)
                .addFormDataPart("selesai_pada", selesaiPada)
                .addFormDataPart("alasan", alasan)
                .addFormDataPart("lampiran", lampiranFile.name, lampiranFile.asRequestBody(mediaType))
                .build()
        }

        return JSONObject().apply {
            put("jenis", jenis)
            put("mulai_pada", mulaiPada)
            put("selesai_pada", selesaiPada)
            put("alasan", alasan)
        }.toString().toRequestBody(JSON_MEDIA_TYPE)
    }

    private fun <T> enqueueAuthorizedGet(
        url: String,
        accessToken: String,
        parser: (String) -> T,
        callback: (ApiResult<T>) -> Unit
    ) {
        val cacheKey = GetCacheKey(url, accessToken)
        val subscriber: (ApiResult<Any>) -> Unit = { result ->
            when (result) {
                is ApiResult.Success -> {
                    @Suppress("UNCHECKED_CAST")
                    callback(ApiResult.Success(result.data as T))
                }
                is ApiResult.Error -> callback(result)
            }
        }
        var cachedValue: Any? = null
        var requestGeneration = 0L
        var shouldStartRequest = false
        var ownedRequest: InFlightGet? = null

        synchronized(cacheLock) {
            requestGeneration = getCacheGeneration
            val cached = getResponseCache[cacheKey]
            if (cached != null && cached.expiresAt > SystemClock.elapsedRealtime()) {
                cachedValue = cached.value
            } else {
                if (cached != null) getResponseCache.remove(cacheKey)
                val inFlight = inFlightGetRequests[cacheKey]
                if (inFlight != null && inFlight.generation == requestGeneration) {
                    inFlight.callbacks.add(subscriber)
                } else {
                    val newRequest = InFlightGet(requestGeneration, mutableListOf(subscriber))
                    ownedRequest = newRequest
                    inFlightGetRequests[cacheKey] = newRequest
                    shouldStartRequest = true
                }
            }
        }

        if (cachedValue != null) {
            @Suppress("UNCHECKED_CAST")
            val value = cachedValue as T
            mainHandler.post { callback(ApiResult.Success(value)) }
            return
        }
        if (!shouldStartRequest) return
        val request = checkNotNull(ownedRequest)
        enqueueAuthorizedRequest(
            method = "GET",
            url = url,
            accessToken = accessToken,
            body = null,
            parser = parser,
            callback = { result ->
                val sharedResult: ApiResult<Any> = when (result) {
                    is ApiResult.Success -> ApiResult.Success(result.data as Any)
                    is ApiResult.Error -> result
                }
                val subscribers = synchronized(cacheLock) {
                    if (sharedResult is ApiResult.Success &&
                        getCacheGeneration == requestGeneration
                    ) {
                        getResponseCache[cacheKey] = CachedGet(
                            sharedResult.data,
                            SystemClock.elapsedRealtime() + GET_CACHE_TTL_MS
                        )
                        while (getResponseCache.size > GET_CACHE_MAX_ENTRIES) {
                            val oldestKey = getResponseCache.keys.firstOrNull() ?: break
                            getResponseCache.remove(oldestKey)
                        }
                    }
                    if (inFlightGetRequests[cacheKey] === request) {
                        inFlightGetRequests.remove(cacheKey)
                    }
                    request.callbacks.toList()
                }
                subscribers.forEach { it(sharedResult) }
            }
        )
    }

    private fun <T> enqueueAuthorizedRequest(
        method: String,
        url: String,
        accessToken: String,
        body: RequestBody?,
        parser: (String) -> T,
        callback: (ApiResult<T>) -> Unit,
        idempotencyKey: String? = null
    ) {
        val builder = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("Authorization", "Bearer $accessToken")
        if (!idempotencyKey.isNullOrBlank()) {
            builder.header("Idempotency-Key", idempotencyKey)
        }
        val request = builder.method(method, body).build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                mainHandler.post {
                    callback(ApiResult.Error(buildNetworkError(call, e)))
                }
            }

            override fun onResponse(call: Call, response: Response) {
                val responseBodyStr = response.body?.string() ?: ""
                mainHandler.post {
                    if (response.isSuccessful) {
                        if (method != "GET") clearCache()
                        try {
                            val result = ApiResult.Success(parser(responseBodyStr))
                            callback(result)
                        } catch (e: Exception) {
                            Log.e(TAG, "Failed parsing response for $url", e)
                            callback(
                                ApiResult.Error(
                                    ApiError(
                                        code = "PARSE_ERROR",
                                        message = "Format respon dari server tidak sesuai."
                                    )
                                )
                            )
                        }
                    } else {
                        val parsedError = parseErrorResponse(responseBodyStr, response.code)
                        callback(ApiResult.Error(parsedError))
                    }
                }
            }
        })
    }

    private fun downloadAuthorizedPdf(
        url: String,
        accessToken: String,
        destFile: File,
        callback: (ApiResult<File>) -> Unit
    ) {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/pdf")
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                mainHandler.post {
                    callback(ApiResult.Error(buildNetworkError(call, e)))
                }
            }

            override fun onResponse(call: Call, response: Response) {
                if (response.isSuccessful) {
                    try {
                        val bytes = response.body?.bytes()
                        if (bytes == null || bytes.isEmpty()) {
                            mainHandler.post {
                                callback(
                                    ApiResult.Error(
                                        ApiError(code = "EMPTY_PDF", message = "File PDF kosong.")
                                    )
                                )
                            }
                            return
                        }
                        destFile.parentFile?.mkdirs()
                        destFile.writeBytes(bytes)
                        mainHandler.post {
                            callback(ApiResult.Success(destFile))
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed saving PDF from $url", e)
                        mainHandler.post {
                            callback(
                                ApiResult.Error(
                                    ApiError(code = "FILE_ERROR", message = "Gagal menyimpan file PDF.")
                                )
                            )
                        }
                    }
                } else {
                    val responseBodyStr = response.body?.string() ?: ""
                    val parsedError = parseErrorResponse(responseBodyStr, response.code)
                    mainHandler.post {
                        callback(ApiResult.Error(parsedError))
                    }
                }
            }
        })
    }

    private fun buildNetworkError(call: Call, e: IOException): ApiError {
        val url = call.request().url
        Log.e(TAG, "Request failed: $url", e)
        return ApiError(
            code = "NETWORK_ERROR",
            message = "Gagal terhubung ke server (${url.host}:${url.port}): ${e.javaClass.simpleName} (${e.localizedMessage ?: "periksa koneksi"})."
        )
    }

    private fun parseErrorResponse(responseBodyStr: String, httpCode: Int): ApiError {
        return try {
            val jsonRoot = JSONObject(responseBodyStr)
            if (jsonRoot.has("error")) {
                val errObj = jsonRoot.getJSONObject("error")
                val code = errObj.optString("code", "ERROR_$httpCode")
                val msg = errObj.optString("message", "Terjadi kesalahan pada server ($httpCode).")

                val detailsList = mutableListOf<ErrorDetail>()
                val detailsArray: JSONArray? = errObj.optJSONArray("details")
                if (detailsArray != null) {
                    for (i in 0 until detailsArray.length()) {
                        val item = detailsArray.getJSONObject(i)
                        detailsList.add(
                            ErrorDetail(
                                field = item.optString("field", ""),
                                message = item.optString("message", "")
                            )
                        )
                    }
                }
                ApiError(code = code, message = msg, details = detailsList)
            } else {
                val msg = jsonRoot.optString("message", "Terjadi kesalahan ($httpCode).")
                ApiError(code = "ERROR_$httpCode", message = msg)
            }
        } catch (e: Exception) {
            val defaultMsg = when (httpCode) {
                401 -> "Kredensial atau email/password yang dimasukkan salah."
                403 -> "Akses ditolak."
                404 -> "Layanan API tidak ditemukan."
                422 -> "Data yang dimasukkan tidak valid."
                429 -> "Terlalu banyak permintaan. Silakan coba beberapa saat lagi."
                else -> "Terjadi kesalahan pada server ($httpCode)."
            }
            ApiError(code = "HTTP_$httpCode", message = defaultMsg)
        }
    }
}

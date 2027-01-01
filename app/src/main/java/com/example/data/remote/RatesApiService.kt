package com.example.data.remote

import android.content.Context
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Url
import java.io.File
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class CloudflareRatesResponse(
    @param:Json(name = "base") val base: String? = "USD",
    @param:Json(name = "source") val source: String? = null,
    @param:Json(name = "updated_at") val updatedAt: String? = null,
    @param:Json(name = "updated_at_epoch_ms") val updatedAtEpochMs: Long? = null,
    @param:Json(name = "rates") val rates: Map<String, Double> = emptyMap()
)

@JsonClass(generateAdapter = true)
data class CloudflareHistoryItem(
    @param:Json(name = "d") val dateIso: String? = null,
    @param:Json(name = "v") val value: Double? = null
)

@JsonClass(generateAdapter = true)
data class CloudflareHistoryResponse(
    @param:Json(name = "updated_at_epoch_ms") val updatedAtEpochMs: Long? = null,
    @param:Json(name = "series") val series: Map<String, List<CloudflareHistoryItem>> = emptyMap()
)

@JsonClass(generateAdapter = true)
data class CloudflareConfigResponse(
    @param:Json(name = "min_version") val minVersion: String? = null,
    @param:Json(name = "recommended_source") val recommendedSource: String? = null,
    @param:Json(name = "refresh_interval_minutes") val refreshIntervalMinutes: Int? = 30
)

@JsonClass(generateAdapter = true)
data class CloudflareHealthResponse(
    @param:Json(name = "status") val status: String? = null,
    @param:Json(name = "database") val database: String? = null,
    @param:Json(name = "timestamp") val timestamp: String? = null
)

@JsonClass(generateAdapter = true)
data class DolarApiOfficialResponse(
    @param:Json(name = "fuente") val fuente: String? = null,
    @param:Json(name = "nombre") val nombre: String? = null,
    @param:Json(name = "promedio") val promedio: Double? = null,
    @param:Json(name = "fechaActualizacion") val fechaActualizacion: String? = null
)

@JsonClass(generateAdapter = true)
data class DolarApiHistoricalItem(
    @param:Json(name = "fuente") val fuente: String? = null,
    @param:Json(name = "promedio") val promedio: Double? = null,
    @param:Json(name = "fecha") val fecha: String? = null
)

@JsonClass(generateAdapter = true)
data class OpenExchangeRatesResponse(
    @param:Json(name = "result") val result: String? = null,
    @param:Json(name = "time_last_update_unix") val timeLastUpdateUnix: Long? = null,
    @param:Json(name = "rates") val rates: Map<String, Double> = emptyMap()
)

@JsonClass(generateAdapter = true)
data class CoinbaseSpotResponse(
    @param:Json(name = "data") val data: CoinbaseSpotData? = null
)

@JsonClass(generateAdapter = true)
data class CoinbaseSpotData(
    @param:Json(name = "amount") val amount: String? = null
)

interface RatesApiService {

    @GET
    suspend fun getCloudflareRates(@Url fullUrl: String): CloudflareRatesResponse

    @GET
    suspend fun getCloudflareHistory(@Url fullUrl: String): CloudflareHistoryResponse

    @GET
    suspend fun getCloudflareConfig(@Url fullUrl: String): CloudflareConfigResponse

    @GET
    suspend fun getCloudflareHealth(@Url fullUrl: String): CloudflareHealthResponse

    @GET
    suspend fun getDolarApiOfficial(
        @Url fullUrl: String = "https://ve.dolarapi.com/v1/dolares/oficial"
    ): DolarApiOfficialResponse

    @GET
    suspend fun getDolarApiParallel(
        @Url fullUrl: String = "https://ve.dolarapi.com/v1/dolares/paralelo"
    ): DolarApiOfficialResponse

    @GET
    suspend fun getDolarApiHistory(
        @Url fullUrl: String
    ): List<DolarApiHistoricalItem>

    @GET
    suspend fun getOpenExchangeRates(
        @Url fullUrl: String = "https://open.er-api.com/v6/latest/USD"
    ): OpenExchangeRatesResponse

    @GET
    suspend fun getBinanceBtcKlinesRaw(
        @Url fullUrl: String = "https://api.binance.com/api/v3/klines?symbol=BTCUSDT&interval=1d&limit=90"
    ): ResponseBody

    @GET
    suspend fun getCoinbaseBtcSpot(
        @Url fullUrl: String = "https://api.coinbase.com/v2/prices/BTC-USD/spot"
    ): CoinbaseSpotResponse

    companion object {
        fun create(context: Context? = null): RatesApiService {
            val builder = OkHttpClient.Builder()
                .connectTimeout(6, TimeUnit.SECONDS)
                .readTimeout(9, TimeUnit.SECONDS)
                .writeTimeout(6, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)

            // 5 MB HTTP disk cache honoring ETag / 304 Not Modified & Cache-Control from Edge CDN
            if (context != null) {
                val cacheDir = File(context.cacheDir, "rates_http_cache")
                builder.cache(Cache(cacheDir, 5L * 1024L * 1024L))
            }

            // All response DTOs use KSP-generated Moshi adapters (@JsonClass(generateAdapter = true)),
            // avoiding Kotlin reflection overhead and keeping R8 release builds small and predictable.
            val moshi = Moshi.Builder().build()

            return Retrofit.Builder()
                .baseUrl("https://ve.dolarapi.com/")
                .client(builder.build())
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(RatesApiService::class.java)
        }
    }
}

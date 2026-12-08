package com.example.data.network

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query
import retrofit2.http.Url
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class OverpassResponse(
    @Json(name = "elements") val elements: List<OverpassElement> = emptyList()
)

@JsonClass(generateAdapter = true)
data class OverpassElement(
    @Json(name = "id") val id: Long,
    @Json(name = "type") val type: String,
    @Json(name = "lat") val lat: Double? = null,
    @Json(name = "lon") val lon: Double? = null,
    @Json(name = "center") val center: OverpassCenter? = null,
    @Json(name = "tags") val tags: Map<String, String>? = null
)

@JsonClass(generateAdapter = true)
data class OverpassCenter(
    @Json(name = "lat") val lat: Double,
    @Json(name = "lon") val lon: Double
)

@JsonClass(generateAdapter = true)
data class PhotonResponse(
    @Json(name = "features") val features: List<PhotonFeature> = emptyList()
)

@JsonClass(generateAdapter = true)
data class PhotonFeature(
    @Json(name = "geometry") val geometry: PhotonGeometry? = null,
    @Json(name = "properties") val properties: PhotonProperties? = null
)

@JsonClass(generateAdapter = true)
data class PhotonGeometry(
    @Json(name = "coordinates") val coordinates: List<Double> = emptyList()
)

@JsonClass(generateAdapter = true)
data class PhotonProperties(
    @Json(name = "osm_id") val osmId: Long? = null,
    @Json(name = "name") val name: String? = null,
    @Json(name = "street") val street: String? = null,
    @Json(name = "district") val district: String? = null,
    @Json(name = "city") val city: String? = null
)

@JsonClass(generateAdapter = true)
data class NominatimPlace(
    @Json(name = "place_id") val placeId: Long,
    @Json(name = "lat") val lat: String,
    @Json(name = "lon") val lon: String,
    @Json(name = "name") val name: String? = null,
    @Json(name = "display_name") val displayName: String? = null
)

interface OverpassApiService {
    @FormUrlEncoded
    @POST
    suspend fun queryNearbyMosques(
        @Url url: String,
        @Field("data") query: String
    ): OverpassResponse

    @GET
    suspend fun searchPhoton(
        @Url url: String = "https://photon.komoot.io/api/",
        @Query("q") query: String,
        @Query("lat") lat: Double,
        @Query("lon") lon: Double,
        @Query("limit") limit: Int = 30
    ): PhotonResponse

    @GET
    suspend fun searchNominatim(
        @Url url: String = "https://nominatim.openstreetmap.org/search",
        @Query("format") format: String = "jsonv2",
        @Query("q") query: String = "mosque",
        @Query("viewbox") viewbox: String,
        @Query("bounded") bounded: Int = 1,
        @Query("limit") limit: Int = 30
    ): List<NominatimPlace>
}

object OverpassClient {
    val OVERPASS_MIRRORS = listOf(
        "https://overpass-api.de/api/interpreter",
        "https://overpass.private.coffee/api/interpreter",
        "https://maps.mail.ru/osm/tools/overpass/api/interpreter"
    )

    private val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    private val okHttpClient: OkHttpClient by lazy {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", "SilentSalahAndroid/1.0 (https://github.com)")
                    .header("Accept", "application/json")
                    .build()
                chain.proceed(req)
            }
            .addInterceptor(logging)
            .build()
    }

    val api: OverpassApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://overpass-api.de/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(OverpassApiService::class.java)
    }
}

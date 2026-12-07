package com.example.data.network

import com.example.domain.model.MosquePlace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

sealed class MosqueFetchResult {
    data class Success(val mosques: List<MosquePlace>) : MosqueFetchResult()
    data class Error(val messageBn: String, val messageEn: String) : MosqueFetchResult()
}

class MosqueRepository(
    private val api: OverpassApiService = OverpassClient.api
) {

    suspend fun findNearbyMosques(
        latitude: Double,
        longitude: Double,
        radiusMeters: Int,
        isBengali: Boolean
    ): MosqueFetchResult = withContext(Dispatchers.IO) {
        val query = """
            [out:json][timeout:15];
            (
              node["amenity"="place_of_worship"]["religion"="muslim"](around:$radiusMeters,$latitude,$longitude);
              way["amenity"="place_of_worship"]["religion"="muslim"](around:$radiusMeters,$latitude,$longitude);
              relation["amenity"="place_of_worship"]["religion"="muslim"](around:$radiusMeters,$latitude,$longitude);
            );
            out center tags;
        """.trimIndent()

        val response = try {
            api.queryNearbyMosques(OverpassClient.PRIMARY_URL, query)
        } catch (_: Exception) {
            try {
                api.queryNearbyMosques(OverpassClient.FALLBACK_URL, query)
            } catch (e2: Exception) {
                return@withContext MosqueFetchResult.Error(
                    messageBn = "মসজিদের তথ্য আনা যায়নি। ইন্টারনেট সংযোগ পরীক্ষা করে আবার চেষ্টা করুন।",
                    messageEn = "Could not load nearby mosques. Check your internet connection and retry."
                )
            }
        }

        val mosques = response.elements.mapNotNull { el ->
            val mLat = el.lat ?: el.center?.lat ?: return@mapNotNull null
            val mLon = el.lon ?: el.center?.lon ?: return@mapNotNull null
            val tags = el.tags.orEmpty()

            val rawName = if (isBengali) {
                tags["name:bn"] ?: tags["name"] ?: tags["name:en"]
            } else {
                tags["name:en"] ?: tags["name"] ?: tags["name:bn"]
            }
            val displayName = rawName?.takeIf { it.isNotBlank() }
                ?: if (isBengali) "স্থানীয় মসজিদ" else "Local Mosque"

            val addressParts = listOfNotNull(
                tags["addr:housename"],
                tags["addr:street"],
                tags["addr:suburb"] ?: tags["addr:neighbourhood"],
                tags["addr:city"]
            ).distinct()
            val address = addressParts.joinToString(", ").takeIf { it.isNotBlank() }

            val dist = haversineMeters(latitude, longitude, mLat, mLon)
            val bearing = initialBearingDegrees(latitude, longitude, mLat, mLon)

            MosquePlace(
                id = el.id,
                name = displayName,
                distanceMeters = dist,
                bearingDegrees = bearing,
                latitude = mLat,
                longitude = mLon,
                address = address
            )
        }.distinctBy { "${it.name}_${it.distanceMeters.toInt() / 15}" }
            .sortedBy { it.distanceMeters }

        MosqueFetchResult.Success(mosques)
    }

    companion object {
        private const val EARTH_RADIUS_M = 6_371_000.0
        private const val KAABA_LAT = 21.4225
        private const val KAABA_LON = 39.8262

        fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2) * sin(dLon / 2)
            val c = 2 * atan2(sqrt(a), sqrt(1 - a))
            return EARTH_RADIUS_M * c
        }

        fun initialBearingDegrees(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val phi1 = Math.toRadians(lat1)
            val phi2 = Math.toRadians(lat2)
            val dLambda = Math.toRadians(lon2 - lon1)
            val y = sin(dLambda) * cos(phi2)
            val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLambda)
            val deg = atan2(y, x) * 180.0 / PI
            return (deg + 360.0) % 360.0
        }

        fun qiblaBearingDegrees(lat: Double, lon: Double): Double {
            return initialBearingDegrees(lat, lon, KAABA_LAT, KAABA_LON)
        }
    }
}

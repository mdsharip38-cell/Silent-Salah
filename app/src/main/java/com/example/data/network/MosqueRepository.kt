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
        // Fast Overpass query (nodes & ways only, capped at 50 elements to prevent gateway timeouts)
        val overpassQuery = """
            [out:json][timeout:12];
            (
              node["amenity"="place_of_worship"]["religion"="muslim"](around:$radiusMeters,$latitude,$longitude);
              way["amenity"="place_of_worship"]["religion"="muslim"](around:$radiusMeters,$latitude,$longitude);
            );
            out center tags 50;
        """.trimIndent()

        // 1. Try Overpass mirrors
        for (mirrorUrl in OverpassClient.OVERPASS_MIRRORS) {
            try {
                val response = api.queryNearbyMosques(mirrorUrl, overpassQuery)
                val parsed = parseOverpassElements(response.elements, latitude, longitude, isBengali)
                if (parsed.isNotEmpty()) {
                    return@withContext MosqueFetchResult.Success(parsed)
                }
            } catch (_: Exception) {
                // Try next mirror
            }
        }

        // 2. Try Photon (Komoot OpenStreetMap search) fallback
        try {
            val photonMasjid = api.searchPhoton(query = "mosque", lat = latitude, lon = longitude, limit = 30)
            val parsedPhoton = parsePhotonFeatures(
                photonMasjid.features,
                latitude,
                longitude,
                radiusMeters,
                isBengali
            )
            if (parsedPhoton.isNotEmpty()) {
                return@withContext MosqueFetchResult.Success(parsedPhoton)
            }
        } catch (_: Exception) {
            // Try Nominatim
        }

        // 3. Try Nominatim bounding-box search fallback
        try {
            val deltaLat = radiusMeters / 111_000.0
            val cosLat = cos(Math.toRadians(latitude)).coerceAtLeast(0.2)
            val deltaLon = radiusMeters / (111_000.0 * cosLat)
            val viewbox = "${longitude - deltaLon},${latitude + deltaLat},${longitude + deltaLon},${latitude - deltaLat}"
            val nomResults = api.searchNominatim(viewbox = viewbox)
            val parsedNom = parseNominatimPlaces(nomResults, latitude, longitude, radiusMeters, isBengali)
            if (parsedNom.isNotEmpty()) {
                return@withContext MosqueFetchResult.Success(parsedNom)
            }
            // If Nominatim succeeded with 0 places (empty area), return empty Success instead of network error
            return@withContext MosqueFetchResult.Success(emptyList())
        } catch (_: Exception) {
            // All network endpoints failed
        }

        MosqueFetchResult.Error(
            messageBn = "মসজিদের তথ্য আনা যায়নি। ইন্টারনেট সংযোগ পরীক্ষা করে আবার চেষ্টা করুন অথবা নিচের বাটনে ম্যাপ অ্যাপ খুলুন।",
            messageEn = "Could not load nearby mosques. Check your internet connection and retry, or open the Maps app below."
        )
    }

    private fun parseOverpassElements(
        elements: List<OverpassElement>,
        userLat: Double,
        userLon: Double,
        isBengali: Boolean
    ): List<MosquePlace> {
        return elements.mapNotNull { el ->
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

            val dist = haversineMeters(userLat, userLon, mLat, mLon)
            val bearing = initialBearingDegrees(userLat, userLon, mLat, mLon)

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
    }

    private fun parsePhotonFeatures(
        features: List<PhotonFeature>,
        userLat: Double,
        userLon: Double,
        radiusMeters: Int,
        isBengali: Boolean
    ): List<MosquePlace> {
        return features.mapIndexedNotNull { idx, f ->
            val coords = f.geometry?.coordinates ?: return@mapIndexedNotNull null
            if (coords.size < 2) return@mapIndexedNotNull null
            val mLon = coords[0]
            val mLat = coords[1]
            val dist = haversineMeters(userLat, userLon, mLat, mLon)
            if (dist > radiusMeters * 1.25) return@mapIndexedNotNull null

            val props = f.properties
            val name = props?.name?.takeIf { it.isNotBlank() }
                ?: if (isBengali) "স্থানীয় মসজিদ" else "Local Mosque"
            val address = listOfNotNull(props?.street, props?.district, props?.city)
                .distinct()
                .joinToString(", ")
                .takeIf { it.isNotBlank() }

            MosquePlace(
                id = props?.osmId ?: (9_000_000L + idx),
                name = name,
                distanceMeters = dist,
                bearingDegrees = initialBearingDegrees(userLat, userLon, mLat, mLon),
                latitude = mLat,
                longitude = mLon,
                address = address
            )
        }.distinctBy { "${it.name}_${it.distanceMeters.toInt() / 15}" }
            .sortedBy { it.distanceMeters }
    }

    private fun parseNominatimPlaces(
        places: List<NominatimPlace>,
        userLat: Double,
        userLon: Double,
        radiusMeters: Int,
        isBengali: Boolean
    ): List<MosquePlace> {
        return places.mapNotNull { p ->
            val mLat = p.lat.toDoubleOrNull() ?: return@mapNotNull null
            val mLon = p.lon.toDoubleOrNull() ?: return@mapNotNull null
            val dist = haversineMeters(userLat, userLon, mLat, mLon)
            if (dist > radiusMeters * 1.25) return@mapNotNull null

            val name = p.name?.takeIf { it.isNotBlank() }
                ?: p.displayName?.substringBefore(",")?.trim()?.takeIf { it.isNotBlank() }
                ?: if (isBengali) "স্থানীয় মসজিদ" else "Local Mosque"
            val address = p.displayName?.substringAfter(",", "")?.trim()?.takeIf { it.isNotBlank() }

            MosquePlace(
                id = p.placeId,
                name = name,
                distanceMeters = dist,
                bearingDegrees = initialBearingDegrees(userLat, userLon, mLat, mLon),
                latitude = mLat,
                longitude = mLon,
                address = address
            )
        }.distinctBy { "${it.name}_${it.distanceMeters.toInt() / 15}" }
            .sortedBy { it.distanceMeters }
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

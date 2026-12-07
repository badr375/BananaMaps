package app.bananamaps

import app.bananamaps.perf.FrameStats
import app.bananamaps.search.PhotonSearch
import app.bananamaps.sheet.formatCoordinates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchAndStatsTest {

    private val sample = """
    {"type":"FeatureCollection","features":[
      {"type":"Feature","geometry":{"type":"Point","coordinates":[-122.3937,37.7955]},
       "properties":{"name":"Ferry Building","street":"The Embarcadero","housenumber":"1","city":"San Francisco","state":"California","country":"United States","osm_value":"marketplace"}},
      {"type":"Feature","geometry":{"type":"Point","coordinates":[-122.3937,37.7955]},
       "properties":{"name":"Ferry Building","city":"San Francisco","country":"United States"}},
      {"type":"Feature","geometry":{"type":"Point","coordinates":[-7.5898,33.5731]},
       "properties":{"street":"Boulevard Mohammed V","housenumber":"12","city":"Casablanca","country":"Morocco"}},
      {"type":"Feature","geometry":{"type":"Point","coordinates":[1.0]},"properties":{"name":"broken"}}
    ]}
    """.trimIndent()

    @Test fun parsesDeduplicatesAndBuildsSubtitles() {
        val r = PhotonSearch.parse(sample, 37.7749, -122.4194)
        assertEquals(2, r.size)
        assertEquals("Ferry Building", r[0].name)
        assertEquals("1 The Embarcadero, San Francisco, California, United States", r[0].subtitle)
        assertEquals("marketplace", r[0].category)
        assertEquals("12 Boulevard Mohammed V", r[1].name)
        assertEquals(3_220.0, r[0].distanceMeters!!, 60.0)
    }

    @Test fun haversineKnownDistance() {
        // Paris (48.8566, 2.3522) → London (51.5074, −0.1278) ≈ 343.5 km on the mean sphere.
        val d = PhotonSearch.haversineMeters(48.8566, 2.3522, 51.5074, -0.1278)
        assertEquals(343_500.0, d, 1_500.0)
        assertEquals(0.0, PhotonSearch.haversineMeters(10.0, 10.0, 10.0, 10.0), 1e-6)
    }

    @Test fun distanceFormatting() {
        assertEquals("120 m", PhotonSearch.formatDistance(123.0))
        assertEquals("2.3 km", PhotonSearch.formatDistance(2_340.0).replace(',', '.'))
        assertEquals("15 km", PhotonSearch.formatDistance(15_400.0))
    }

    @Test fun coordinatesInDms() {
        assertEquals("37° 47′ 43.8″ N, 122° 23′ 37.3″ W", formatCoordinates(37.7955, -122.3937))
    }

    @Test fun percentilesUseNearestRank() {
        val s = FrameStats(100)
        for (i in 1..100) s.record(i.toDouble())
        val snap = s.snapshot()
        assertEquals(50.0, snap.p50, 0.0)
        assertEquals(95.0, snap.p95, 0.0)
        assertEquals(99.0, snap.p99, 0.0)
        assertEquals(17, s.overBudget(83.33))
        // Ring buffer keeps only the last `capacity` samples.
        for (i in 1..100) s.record(1.0)
        assertEquals(1.0, s.snapshot().p99, 0.0)
    }
}

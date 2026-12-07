package app.bananamaps.map

import org.json.JSONArray
import org.json.JSONObject

/**
 * Banana Maps cartography.
 *
 * The style is generated from a single [MapPalette] so that the light and dark appearances stay
 * structurally identical and only differ in colour. Every colour below is an ESTIMATE matched
 * by eye to Apple Maps' "Explore" appearance; none of them are Apple's published values. Replace
 * them with measured values once BM-01 delivers calibrated captures (see docs/CARTOGRAPHY.md).
 *
 * Data: OpenMapTiles schema served by OpenFreeMap (OSM-derived, ODbL). Glyphs: Noto Sans (OFL)
 * served by OpenFreeMap. No sprite sheet is used: POI and pin images are drawn at runtime by
 * [MapImages] from original vector geometry.
 */
data class MapPalette(
    val dark: Boolean,
    val land: String,
    val urban: String,
    val park: String,
    val wood: String,
    val grass: String,
    val sand: String,
    val ice: String,
    val water: String,
    val waterLine: String,
    val hospital: String,
    val school: String,
    val airport: String,
    val pitch: String,
    val cemetery: String,
    val building: String,
    val buildingOutline: String,
    val building3d: String,
    val roadMinor: String,
    val roadMinorCasing: String,
    val roadMajor: String,
    val roadMajorCasing: String,
    val roadPrimary: String,
    val roadPrimaryCasing: String,
    val motorway: String,
    val motorwayCasing: String,
    val path: String,
    val rail: String,
    val runway: String,
    val boundaryCountry: String,
    val boundaryState: String,
    val labelRoad: String,
    val labelRoadHalo: String,
    val labelPlace: String,
    val labelPlaceMinor: String,
    val labelHalo: String,
    val labelWater: String,
    val labelPark: String,
    val labelPoiHalo: String,
) {
    companion object {
        val Light = MapPalette(
            dark = false,
            land = "#F3F1EC",
            urban = "#ECEAE5",
            park = "#C8E6B4",
            wood = "#CBE6B9",
            grass = "#D5ECC6",
            sand = "#F1E9D2",
            ice = "#F6FAFD",
            water = "#A4D3F4",
            waterLine = "#93C8EE",
            hospital = "#F6DEDF",
            school = "#F1EADB",
            airport = "#E5E3EC",
            pitch = "#C9E8BA",
            cemetery = "#D5E5CB",
            building = "#E4E1DB",
            buildingOutline = "#D8D4CD",
            building3d = "#E7E4DE",
            roadMinor = "#FFFFFF",
            roadMinorCasing = "#DAD6CF",
            roadMajor = "#FFFFFF",
            roadMajorCasing = "#D2CDC4",
            roadPrimary = "#FFF2C4",
            roadPrimaryCasing = "#E6CF8F",
            motorway = "#FFCF6E",
            motorwayCasing = "#E2A748",
            path = "#E2DED6",
            rail = "#C9C6C1",
            runway = "#D9D7E1",
            boundaryCountry = "#B9A9CC",
            boundaryState = "#CFC6DA",
            labelRoad = "#5E5E62",
            labelRoadHalo = "#FFFFFF",
            labelPlace = "#2F2F33",
            labelPlaceMinor = "#55555A",
            labelHalo = "#F7F6F2",
            labelWater = "#3F86C2",
            labelPark = "#3E7D35",
            labelPoiHalo = "#FFFFFF",
        )

        val Dark = MapPalette(
            dark = true,
            land = "#232528",
            urban = "#26292C",
            park = "#213A2A",
            wood = "#203827",
            grass = "#233B2B",
            sand = "#34322B",
            ice = "#2C3136",
            water = "#11263B",
            waterLine = "#163049",
            hospital = "#3A2A2D",
            school = "#33302A",
            airport = "#2C2B33",
            pitch = "#21402B",
            cemetery = "#243428",
            building = "#323438",
            buildingOutline = "#2A2C30",
            building3d = "#3A3C41",
            roadMinor = "#3C3F44",
            roadMinorCasing = "#2C2E32",
            roadMajor = "#4A4D53",
            roadMajorCasing = "#303236",
            roadPrimary = "#5A5446",
            roadPrimaryCasing = "#3C382F",
            motorway = "#7B6535",
            motorwayCasing = "#4E4128",
            path = "#3A3C40",
            rail = "#45484D",
            runway = "#3A3A42",
            boundaryCountry = "#6E6283",
            boundaryState = "#4F4860",
            labelRoad = "#B8BBC0",
            labelRoadHalo = "#232528",
            labelPlace = "#E6E7EA",
            labelPlaceMinor = "#B3B5BA",
            labelHalo = "#1C1D20",
            labelWater = "#6FA6D6",
            labelPark = "#78B56C",
            labelPoiHalo = "#1C1D20",
        )
    }
}

object MapStyle {
    const val SOURCE = "openmaptiles"
    const val TILEJSON_URL = "https://tiles.openfreemap.org/planet"
    const val GLYPHS_URL = "https://tiles.openfreemap.org/fonts/{fontstack}/{range}.pbf"

    const val FONT_REGULAR = "Noto Sans Regular"
    const val FONT_BOLD = "Noto Sans Bold"
    const val FONT_ITALIC = "Noto Sans Italic"

    /** Layer that runtime overlays (search pin, location puck) are inserted below/above. */
    const val LAYER_TOP_LABEL = "label-country"
    const val LAYER_POI = "poi"

    const val ATTRIBUTION = "© OpenFreeMap © OpenMapTiles © OpenStreetMap contributors"

    // ---- small JSON helpers -------------------------------------------------------------------
    private fun arr(vararg v: Any?): JSONArray = JSONArray().also { a -> v.forEach { a.put(it) } }
    private fun obj(vararg kv: Pair<String, Any?>): JSONObject = JSONObject().also { o -> kv.forEach { o.put(it.first, it.second) } }
    private fun get(k: String) = arr("get", k)
    private fun eq(k: String, v: Any) = arr("==", get(k), v)
    private fun matchClass(vararg classes: String, key: String = "class") =
        arr("match", get(key), JSONArray(classes.toList()), true, false)

    /** Exponential zoom interpolation:  value(z) between stops with base b (b = 1.5 for widths). */
    private fun zoomExp(base: Double, vararg stops: Pair<Number, Any>): JSONArray {
        val a = arr("interpolate", arr("exponential", base), arr("zoom"))
        stops.forEach { a.put(it.first); a.put(it.second) }
        return a
    }

    private fun zoomLin(vararg stops: Pair<Number, Any>): JSONArray = zoomExp(1.0, *stops)

    private val nameExpr: JSONArray
        get() = arr("coalesce", get("name:latin"), get("name_int"), get("name"))

    private fun layer(id: String, type: String, sourceLayer: String?, minzoom: Number? = null, maxzoom: Number? = null,
                      filter: JSONArray? = null, paint: JSONObject? = null, layout: JSONObject? = null): JSONObject {
        val o = obj("id" to id, "type" to type)
        if (sourceLayer != null) {
            o.put("source", SOURCE); o.put("source-layer", sourceLayer)
        }
        minzoom?.let { o.put("minzoom", it) }
        maxzoom?.let { o.put("maxzoom", it) }
        filter?.let { o.put("filter", it) }
        paint?.let { o.put("paint", it) }
        layout?.let { o.put("layout", it) }
        return o
    }

    private fun fill(id: String, sourceLayer: String, color: String, filter: JSONArray? = null, minzoom: Number? = null, opacity: Any? = null) =
        layer(id, "fill", sourceLayer, minzoom = minzoom, filter = filter,
            paint = obj("fill-color" to color, "fill-antialias" to true).also { p -> opacity?.let { p.put("fill-opacity", it) } })

    /**
     * Road widths in px follow an exponential-in-zoom law w(z) = w0 · 1.5^(z − z0) between stops,
     * which keeps on-screen widths proportional to the ground scale (2^z) dampened so that roads
     * stay legible when zoomed out. Casing width = fill width + 2 × casing thickness.
     */
    private data class RoadClass(
        val id: String,
        val classes: List<String>,
        val fill: String,
        val casing: String,
        val minzoom: Double,
        val widths: List<Pair<Number, Number>>,
        val casingExtra: Double,
    )

    fun build(p: MapPalette): String {
        val layers = JSONArray()
        fun add(l: JSONObject) { layers.put(l) }

        // ---- base ----------------------------------------------------------------------------
        add(layer("background", "background", null, paint = obj("background-color" to p.land)))

        add(fill("landuse-urban", "landuse", p.urban, matchClass("residential", "commercial", "industrial", "retail", "neighbourhood", "suburb", "quarter")))
        add(fill("landcover-wood", "landcover", p.wood, eq("class", "wood")))
        add(fill("landcover-grass", "landcover", p.grass, matchClass("grass", "farmland")))
        add(fill("landcover-sand", "landcover", p.sand, eq("class", "sand")))
        add(fill("landcover-ice", "landcover", p.ice, eq("class", "ice")))
        add(fill("landcover-wetland", "landcover", p.grass, eq("class", "wetland"), opacity = 0.6))
        add(fill("park", "park", p.park))
        add(fill("landuse-pitch", "landuse", p.pitch, matchClass("pitch", "playground", "stadium")))
        add(fill("landuse-cemetery", "landuse", p.cemetery, eq("class", "cemetery")))
        add(fill("landuse-hospital", "landuse", p.hospital, eq("class", "hospital")))
        add(fill("landuse-school", "landuse", p.school, matchClass("school", "university", "college", "kindergarten")))
        add(fill("aeroway-area", "aeroway", p.airport, arr("match", arr("geometry-type"), arr("Polygon", "MultiPolygon"), true, false), minzoom = 10))

        // ---- water -----------------------------------------------------------------------------
        add(layer("waterway", "line", "waterway", minzoom = 8,
            filter = arr("!=", get("brunnel"), "tunnel"),
            paint = obj("line-color" to p.waterLine,
                "line-width" to zoomExp(1.4, 8 to 0.5, 13 to 1.5, 18 to 8))))
        add(fill("water", "water", p.water, arr("!=", get("brunnel"), "tunnel")))

        add(layer("aeroway-runway", "line", "aeroway", minzoom = 11,
            filter = arr("all", arr("match", arr("geometry-type"), arr("LineString", "MultiLineString"), true, false), matchClass("runway", "taxiway")),
            paint = obj("line-color" to p.runway, "line-width" to zoomExp(1.5, 11 to 1, 14 to 8, 18 to 60))))

        // ---- buildings (flat below z15.5, extruded above — visible as 3D when pitched) -------
        add(layer("building", "fill", "building", minzoom = 14, maxzoom = 15.5,
            paint = obj("fill-color" to p.building, "fill-outline-color" to p.buildingOutline,
                "fill-opacity" to zoomLin(14 to 0, 14.5 to 1))))
        add(layer("building-3d", "fill-extrusion", "building", minzoom = 15.5,
            filter = arr("!", arr("has", "hide_3d")),
            paint = obj(
                "fill-extrusion-color" to p.building3d,
                "fill-extrusion-height" to arr("coalesce", get("render_height"), 6),
                "fill-extrusion-base" to arr("coalesce", get("render_min_height"), 0),
                "fill-extrusion-opacity" to 0.88,
                "fill-extrusion-vertical-gradient" to true,
            )))

        // ---- roads ---------------------------------------------------------------------------
        val roads = listOf(
            RoadClass("path", listOf("path", "track"), p.path, p.path, 14.0, listOf(14 to 0.6, 18 to 2.5), 0.0),
            RoadClass("service", listOf("service"), p.roadMinor, p.roadMinorCasing, 14.0, listOf(14 to 0.8, 18 to 7), 0.6),
            RoadClass("minor", listOf("minor", "street", "street_limited", "residential", "unclassified"), p.roadMinor, p.roadMinorCasing, 12.0,
                listOf(12 to 0.6, 14 to 2.6, 16 to 7, 18 to 20), 0.8),
            RoadClass("tertiary", listOf("tertiary", "secondary"), p.roadMajor, p.roadMajorCasing, 9.0,
                listOf(9 to 0.6, 12 to 2.2, 14 to 4.5, 16 to 10, 18 to 26), 1.0),
            RoadClass("primary", listOf("primary", "trunk"), p.roadPrimary, p.roadPrimaryCasing, 6.0,
                listOf(6 to 0.6, 10 to 2.0, 13 to 4.2, 16 to 12, 18 to 30), 1.0),
            RoadClass("motorway", listOf("motorway"), p.motorway, p.motorwayCasing, 4.0,
                listOf(4 to 0.6, 8 to 1.6, 12 to 4.0, 15 to 9, 18 to 34), 1.1),
        )
        val lineGeom = arr("match", arr("geometry-type"), arr("LineString", "MultiLineString"), true, false)

        // Tunnels: casing only, dashed, below normal roads.
        for (r in roads.filter { it.id != "path" }) {
            add(layer("tunnel-${r.id}", "line", "transportation", minzoom = r.minzoom,
                filter = arr("all", lineGeom, eq("brunnel", "tunnel"), matchClass(*r.classes.toTypedArray())),
                layout = obj("line-join" to "round"),
                paint = obj("line-color" to r.casing, "line-opacity" to 0.7, "line-dasharray" to arr(1.5, 1.0),
                    "line-width" to widthExpr(r.widths, 0.0))))
        }
        // Casings (all classes first, so intersections merge cleanly), then fills.
        for (r in roads.filter { it.casingExtra > 0 }) {
            add(layer("road-${r.id}-casing", "line", "transportation", minzoom = r.minzoom,
                filter = arr("all", lineGeom, arr("!=", get("brunnel"), "tunnel"), matchClass(*r.classes.toTypedArray())),
                layout = obj("line-join" to "round", "line-cap" to "round"),
                paint = obj("line-color" to r.casing, "line-width" to widthExpr(r.widths, r.casingExtra))))
        }
        for (r in roads) {
            val paint = obj("line-color" to r.fill, "line-width" to widthExpr(r.widths, 0.0))
            if (r.id == "path") paint.put("line-dasharray", arr(2.0, 1.2))
            add(layer("road-${r.id}", "line", "transportation", minzoom = r.minzoom,
                filter = arr("all", lineGeom, arr("!=", get("brunnel"), "tunnel"), matchClass(*r.classes.toTypedArray())),
                layout = obj("line-join" to "round", "line-cap" to "round"),
                paint = paint))
        }
        add(layer("rail", "line", "transportation", minzoom = 11,
            filter = arr("all", lineGeom, matchClass("rail", "transit")),
            paint = obj("line-color" to p.rail, "line-width" to zoomExp(1.4, 11 to 0.6, 18 to 3))))

        // ---- boundaries ------------------------------------------------------------------------
        add(layer("boundary-state", "line", "boundary", minzoom = 3,
            filter = arr("all", arr(">=", get("admin_level"), 3), arr("<=", get("admin_level"), 4), arr("!=", get("maritime"), 1)),
            paint = obj("line-color" to p.boundaryState, "line-dasharray" to arr(3, 2),
                "line-width" to zoomLin(3 to 0.5, 10 to 1.4))))
        add(layer("boundary-country", "line", "boundary",
            filter = arr("all", eq("admin_level", 2), arr("!=", get("maritime"), 1)),
            layout = obj("line-join" to "round"),
            paint = obj("line-color" to p.boundaryCountry,
                "line-width" to zoomLin(1 to 0.6, 6 to 1.6, 12 to 2.6))))

        // ---- labels ------------------------------------------------------------------------------
        add(layer("label-water-line", "symbol", "waterway", minzoom = 12,
            layout = obj("text-field" to nameExpr, "text-font" to arr(FONT_ITALIC), "symbol-placement" to "line",
                "text-size" to 12, "text-letter-spacing" to 0.05),
            paint = obj("text-color" to p.labelWater, "text-halo-color" to p.labelHalo, "text-halo-width" to 1.0)))
        add(layer("label-water", "symbol", "water_name",
            layout = obj("text-field" to nameExpr, "text-font" to arr(FONT_ITALIC), "text-max-width" to 6,
                "text-size" to zoomLin(1 to 11, 8 to 14), "text-letter-spacing" to 0.08),
            paint = obj("text-color" to p.labelWater, "text-halo-color" to p.labelHalo, "text-halo-width" to 0.8)))
        add(layer("label-park", "symbol", "park", minzoom = 12,
            filter = arr("has", "name"),
            layout = obj("text-field" to nameExpr, "text-font" to arr(FONT_REGULAR), "text-size" to 11.5, "text-max-width" to 7),
            paint = obj("text-color" to p.labelPark, "text-halo-color" to p.labelHalo, "text-halo-width" to 1.2)))
        add(layer("label-road", "symbol", "transportation_name", minzoom = 13,
            filter = matchClass("motorway", "trunk", "primary", "secondary", "tertiary", "minor", "service", "street", "residential"),
            layout = obj("text-field" to nameExpr, "text-font" to arr(FONT_REGULAR), "symbol-placement" to "line",
                "text-size" to zoomLin(13 to 10.5, 17 to 13), "text-rotation-alignment" to "map",
                "text-max-angle" to 30, "text-padding" to 2),
            paint = obj("text-color" to p.labelRoad, "text-halo-color" to p.labelRoadHalo, "text-halo-width" to 1.4)))

        // Points of interest: Apple-style coloured disc + white glyph (images registered at runtime).
        add(layer(LAYER_POI, "symbol", "poi", minzoom = 14,
            filter = arr("all", arr("match", arr("geometry-type"), arr("Point", "MultiPoint"), true, false),
                arr("<=", get("rank"), zoomStepRank())),
            layout = obj(
                "icon-image" to MapImages.poiIconExpression(),
                "icon-size" to zoomLin(14 to 0.78, 17 to 1.0),
                "text-field" to nameExpr,
                "text-font" to arr(FONT_REGULAR),
                "text-size" to 11.5,
                "text-max-width" to 8,
                "text-anchor" to "top",
                "text-offset" to arr(0, 1.15),
                "text-optional" to true,
                "symbol-sort-key" to get("rank"),
            ),
            paint = obj("text-color" to MapImages.poiTextColorExpression(p.dark), "text-halo-color" to p.labelPoiHalo, "text-halo-width" to 1.2)))

        add(layer("label-village", "symbol", "place", minzoom = 11,
            filter = matchClass("village", "hamlet", "suburb", "neighbourhood", "quarter"),
            layout = obj("text-field" to nameExpr, "text-font" to arr(FONT_REGULAR), "text-max-width" to 8,
                "text-size" to zoomLin(11 to 11, 16 to 14), "text-transform" to "none"),
            paint = obj("text-color" to p.labelPlaceMinor, "text-halo-color" to p.labelHalo, "text-halo-width" to 1.4)))
        add(layer("label-town", "symbol", "place", minzoom = 7,
            filter = eq("class", "town"),
            layout = obj("text-field" to nameExpr, "text-font" to arr(FONT_REGULAR), "text-max-width" to 8,
                "text-size" to zoomLin(7 to 11, 14 to 16)),
            paint = obj("text-color" to p.labelPlace, "text-halo-color" to p.labelHalo, "text-halo-width" to 1.4)))
        add(layer("label-city", "symbol", "place", minzoom = 3,
            filter = eq("class", "city"),
            layout = obj("text-field" to nameExpr, "text-font" to arr(FONT_BOLD), "text-max-width" to 8,
                "text-size" to zoomLin(3 to 11, 8 to 16, 14 to 21),
                "symbol-sort-key" to arr("coalesce", get("rank"), 99)),
            paint = obj("text-color" to p.labelPlace, "text-halo-color" to p.labelHalo, "text-halo-width" to 1.6)))
        add(layer("label-state", "symbol", "place", minzoom = 4, maxzoom = 8,
            filter = eq("class", "state"),
            layout = obj("text-field" to nameExpr, "text-font" to arr(FONT_REGULAR), "text-transform" to "uppercase",
                "text-letter-spacing" to 0.12, "text-size" to 10, "text-max-width" to 8),
            paint = obj("text-color" to p.labelPlaceMinor, "text-halo-color" to p.labelHalo, "text-halo-width" to 1.2)))
        add(layer(LAYER_TOP_LABEL, "symbol", "place", maxzoom = 9,
            filter = eq("class", "country"),
            layout = obj("text-field" to nameExpr, "text-font" to arr(FONT_BOLD), "text-max-width" to 7,
                "text-size" to zoomLin(1 to 11, 6 to 16), "text-letter-spacing" to 0.02),
            paint = obj("text-color" to p.labelPlace, "text-halo-color" to p.labelHalo, "text-halo-width" to 1.6)))

        val sources = obj(SOURCE to obj("type" to "vector", "url" to TILEJSON_URL))
        return obj(
            "version" to 8,
            "name" to if (p.dark) "Banana Maps Dark" else "Banana Maps Light",
            "glyphs" to GLYPHS_URL,
            "sources" to sources,
            "layers" to layers,
        ).toString()
    }

    /** POIs appear progressively: only rank ≤ 4 at z14, everything by z17. */
    private fun zoomStepRank(): JSONArray = arr("step", arr("zoom"), 4, 15, 12, 16, 30, 17, 999)

    private fun widthExpr(stops: List<Pair<Number, Number>>, extra: Double): JSONArray {
        val a = arr("interpolate", arr("exponential", 1.5), arr("zoom"))
        stops.forEach { (z, w) -> a.put(z); a.put(w.toDouble() + if (w.toDouble() > 0) extra * 2 * (if (z.toDouble() < 12) 0.5 else 1.0) else 0.0) }
        return a
    }
}

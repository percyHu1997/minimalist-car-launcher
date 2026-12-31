package com.minimalist.carlauncher.roads

import java.io.DataInputStream
import java.io.InputStream
import java.util.zip.GZIPInputStream
import kotlin.math.abs
import kotlin.math.roundToInt

/** WGS84, fixed north-up frame. Both roads and fixes use the same 1280×720 space. */
data class MapFrame(val city: Int, val overview: Boolean, val lon: Double, val lat: Double,
                    val sx: Double, val sy: Double) {
    val asset get() = "roads/${city}_${if (overview) 1 else 0}.bin"
    fun x(longitude: Double) = (640 + (longitude - lon) * sx).toFloat()
    fun y(latitude: Double) = (360 - (latitude - lat) * sy).toFloat()
    fun contains(longitude: Double, latitude: Double, margin: Int = 0) =
        abs(x(longitude) - 640) <= 640 - margin && abs(y(latitude) - 360) <= 360 - margin
}

private fun DataInputStream.name() = ByteArray(readInt()).also { readFully(it) }.toString(Charsets.UTF_8)

class Bounds(input: DataInputStream) {
    private val west = input.readDouble()
    private val south = input.readDouble()
    private val east = input.readDouble()
    private val north = input.readDouble()
    fun covers(lon: Double, lat: Double) = lon in west..east && lat in south..north
}

class City(input: DataInputStream) {
    val id = input.readInt()
    val name = input.name()
    val bounds = Bounds(input)
    private val mapped = input.readBoolean()
    private fun frame(input: DataInputStream, wide: Boolean) = if (mapped) MapFrame(
        id, wide, input.readDouble(), input.readDouble(), input.readDouble(), input.readDouble()
    ) else null
    val detail = frame(input, false)
    val overview = frame(input, true)
}

private class Polygon(input: DataInputStream) {
    private val rings = Array(input.readInt()) {
        val coords = IntArray(2 * input.readInt())
        for (i in coords.indices) {
            val previous = if (i >= 2) coords[i-2] else 0
            coords[i] = previous + input.signedVarint()
        }
        coords
    }

    fun contains(lon: Double, lat: Double): Boolean {
        val x = (lon * 100000).roundToInt()
        val y = (lat * 100000).roundToInt()
        var inside = false
        for (r in rings) {
            var j = r.size - 2
            for (i in r.indices step 2) {
                val a = r[i + 1]
                val b = r[j + 1]
                if ((a > y) != (b > y) &&
                    x < r[i] + (r[j] - r[i]).toDouble() * (y - a) / (b - a)) inside = !inside
                j = i
            }
        }
        return inside
    }
}

private class Region(input: DataInputStream) {
    val outline = Polygon(input)
    private class County(input: DataInputStream) {
        val name = input.name()
        val bounds = Bounds(input)
        val outline = Polygon(input)
    }
    private val districts = Array(input.readInt()) { County(input) }
    fun district(lon: Double, lat: Double): String? = districts.firstOrNull {
        it.bounds.covers(lon,lat) && it.outline.contains(lon,lat)
    }?.name
}

/** Session-local, used only by the map worker. The country index holds no polygons. */
class Atlas(private val open: (String) -> InputStream) {
    val cities = decode(open("roads/index.bin")) { input ->
        require(input.readInt() == 0x52444d36)
        List(input.readInt()) { City(input) }
    }
    private val regions = object : LinkedHashMap<Int, Region>(4, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, Region>?) = size > 3
    }
    private fun region(city: City) = regions.getOrPut(city.id) {
        decode(open("roads/${city.id}_area.bin")) { Region(it) }
    }
    fun contains(city: City, lon: Double, lat: Double) =
        city.bounds.covers(lon,lat) && region(city).outline.contains(lon,lat)
    fun find(lon: Double, lat: Double) = cities.firstOrNull { contains(it,lon,lat) }
    fun district(city: City, lon: Double, lat: Double) = region(city).district(lon,lat)
}

/** Keep the old name for two fixes at a boundary. A district change never reloads the map. */
class FrameSelector(private val atlas: Atlas) {
    private var city: City? = null
    private var candidate: City? = null
    private var confirmations = 0
    private var district: String? = null
    private var pendingDistrict: String? = null
    private var districtCount = 0
    private var wide = false
    var label = ""
        private set

    private fun show(area: String?) {
        district = area
        districtCount = 0
        val name = city?.name.orEmpty()
        label = if (area.isNullOrBlank() || area == name) name else "$name  ·  $area"
    }

    fun select(lon: Double, lat: Double, immediate: Boolean = false): MapFrame? {
        val next = city?.takeIf { atlas.contains(it,lon,lat) } ?: atlas.find(lon,lat)
        if (next !== candidate) confirmations = 0
        candidate = next
        if (next !== city) {
            districtCount = 0
            if (immediate || city == null || ++confirmations >= 3) {
                city = next
                confirmations = 0
                wide = false
                show(next?.let { atlas.district(it,lon,lat) })
            }
        } else if (next != null) {
            val area = atlas.district(next,lon,lat)
            if (area != pendingDistrict || area == district) districtCount = 0
            pendingDistrict = area
            if (area != district && (immediate || ++districtCount >= 3)) show(area)
        }
        val match = city ?: return null
        val detail = match.detail ?: return null
        if (match === next && !detail.contains(lon, lat, 12)) wide = true
        return if (wide) match.overview else detail
    }
}

private inline fun <T> decode(stream: InputStream, body: (DataInputStream) -> T): T =
    stream.use { DataInputStream(GZIPInputStream(it, 8192).buffered(16384)).use(body) }

private fun DataInputStream.signedVarint(): Int {
    var z = 0
    for (shift in 0..28 step 7) {
        val b = readUnsignedByte()
        z = z or ((b and 127) shl shift)
        if (b < 128) return (z ushr 1) xor -(z and 1)
    }
    error("Invalid road stream")
}

interface Strokes {
    fun point(first: Boolean, x: Float, y: Float)
    fun finish(level: Int)
}

fun readRoads(stream: InputStream, strokes: Strokes) = decode(stream) { input ->
    val counts = IntArray(5) { input.readInt() }
    for (k in counts.indices) {
        var x = 0
        var y = 0
        repeat(counts[k]) {
            if (Thread.currentThread().isInterrupted) throw InterruptedException()
            repeat(input.signedVarint()) { index ->
                x += input.signedVarint()
                y += input.signedVarint()
                strokes.point(index == 0, x * .5f, y * .5f)
            }
        }
        strokes.finish(k)
    }
    check(input.read() == -1)
}
